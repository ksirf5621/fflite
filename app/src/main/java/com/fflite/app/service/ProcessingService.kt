package com.fflite.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.ReturnCode
import com.fflite.app.AppContainer
import com.fflite.app.FFLiteApp
import com.fflite.app.MainActivity
import com.fflite.app.R
import com.fflite.app.data.AppJson
import com.fflite.app.data.TaskRepository
import com.fflite.app.data.db.TaskEntity
import com.fflite.app.data.db.TaskStatus
import com.fflite.app.domain.CommandBuilder
import com.fflite.app.domain.EncoderCapabilities
import com.fflite.app.domain.EncodeSpec
import com.fflite.app.domain.OutputKind
import com.fflite.app.domain.uniqueFileName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class ProcessingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<String>(Channel.UNLIMITED)
    private val logBuffer = StringBuilder()
    private val logLock = Any()
    private val lastProgressUpdate = AtomicLong(0L)
    private val lastLogFlush = AtomicLong(0L)
    private val cancelRequested = AtomicBoolean(false)
    private val activeSessionId = AtomicLong(0L)
    @Volatile
    private var activeTaskId: String? = null
    private val workerLock = Any()
    private var workerJob: Job? = null
    @Volatile
    private var latestStartId: Int? = null

    private val container: AppContainer
        get() = (application as FFLiteApp).container
    private val repository: TaskRepository
        get() = container.taskRepository

    override fun onCreate() {
        super.onCreate()
        createChannels()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (taskId != null) cancelTask(taskId)
                enqueueAndStart(null, startId)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (taskId == null) {
                    synchronized(workerLock) { latestStartId = startId }
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                startForegroundCompat(
                    buildProgressNotification(
                        title = null,
                        text = "准备处理",
                        progress = 0f,
                        speed = null,
                        taskId = taskId
                    )
                )
                enqueueAndStart(taskId, startId)
            }
            else -> {
                startForegroundCompat(
                    buildProgressNotification(
                        title = null,
                        text = "准备处理",
                        progress = 0f,
                        speed = null,
                        taskId = null
                    )
                )
                enqueueAndStart(null, startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun enqueueAndStart(taskId: String?, startId: Int) {
        synchronized(workerLock) {
            latestStartId = startId
            if (taskId != null) queue.trySend(taskId)
            if (workerJob?.isActive != true) {
                workerJob = scope.launch { workerLoop() }
            }
        }
    }

    private suspend fun workerLoop() {
        try {
            while (true) {
                val taskId = synchronized(workerLock) { queue.tryReceive().getOrNull() }
                if (taskId == null) {
                    // 从数据库恢复尚未开始的任务，避免进程重启后队列卡死。
                    val pending = repository.nextQueued()
                    if (pending.isNotEmpty()) {
                        synchronized(workerLock) { pending.forEach { queue.trySend(it.id) } }
                        continue
                    }
                    val stopId: Int? = synchronized(workerLock) {
                        val raceTask = queue.tryReceive().getOrNull()
                        if (raceTask != null) {
                            queue.trySend(raceTask)
                            null
                        } else {
                            workerJob = null
                            latestStartId
                        }
                    }
                    if (stopId != null) {
                        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelfResult(stopId)
                    }
                    // 无任务时退出；若 stopSelfResult 因新请求返回 false，
                    // 新请求已经安排了新的 worker 或任务。
                    return
                }
                val task = repository.getById(taskId) ?: continue
                if (task.status != TaskStatus.QUEUED) continue
                try {
                    processTask(task)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val message = readableError(e.message ?: "处理失败")
                    val latest = repository.getById(taskId)
                    if (latest != null && latest.status != TaskStatus.CANCELED) {
                        repository.update(
                            latest.copy(
                                status = TaskStatus.FAILED,
                                errorMessage = message,
                                finishedAt = System.currentTimeMillis(),
                                logText = currentLog()
                            )
                        )
                        notifyResult(taskId, latest.outputName, message, false)
                    }
                } finally {
                    activeTaskId = null
                    activeSessionId.set(0L)
                    cancelRequested.set(false)
                }
            }
        } catch (e: CancellationException) {
            synchronized(workerLock) {
                if (workerJob?.isActive != true) workerJob = null
            }
            throw e
        } catch (e: Throwable) {
            synchronized(workerLock) { workerJob = null }
            throw e
        }
    }

    private suspend fun processTask(task: TaskEntity) {
        val spec = repository.specOf(task)
        val settings = container.settingsStore.flow.first()
        val totalDurationMs = spec.effectiveDurationMs(task.sourceDurationMs).coerceAtLeast(1L)
        val inputFile = File(cacheDir, "input_${task.id}.${extensionFor(task)}")
        val outputFile = File(cacheDir, "output_${task.id}.${task.outputFormat.ext}")
        inputFile.parentFile?.mkdirs()
        logBuffer.setLength(0)
        cancelRequested.set(false)
        activeTaskId = task.id
        activeSessionId.set(0L)
        lastProgressUpdate.set(0L)
        lastLogFlush.set(0L)

        repository.update(
            task.copy(
                status = TaskStatus.RUNNING,
                progress = 0f,
                errorMessage = null,
                startedAt = System.currentTimeMillis(),
                finishedAt = null,
                logText = ""
            )
        )
        updateProgressNotification(task, "准备源文件", 0f, null)

        try {
            copyInput(task.inputUri, inputFile)
        } catch (e: Exception) {
            throw IllegalStateException("无法读取源文件，可能已被移动或删除", e)
        }

        val args = try {
            CommandBuilder.buildArgs(
                inputPath = inputFile.absolutePath,
                outputPath = outputFile.absolutePath,
                spec = spec,
                capabilities = EncoderCapabilities.FullLgpl
            )
        } catch (e: Exception) {
            throw IllegalStateException(e.message ?: "命令参数无效", e)
        }
        repository.update(
            repository.getById(task.id)!!.copy(
                commandArgsJson = AppJson.json.encodeToString(
                    ListSerializer(String.serializer()),
                    args
                )
            )
        )

        val deferred = CompletableDeferred<FFmpegSession>()
        val session = FFmpegKit.executeWithArgumentsAsync(
            args.toTypedArray(),
            { completed -> deferred.complete(completed) },
            { log ->
                val message = log.message ?: ""
                synchronized(logLock) {
                    logBuffer.append(message).append('\n')
                    if (logBuffer.length > 64_000) {
                        logBuffer.delete(0, logBuffer.length - 48_000)
                    }
                }
            },
            { stats ->
                val progress = (stats.time / totalDurationMs).toFloat().coerceIn(0f, 1f)
                val now = System.currentTimeMillis()
                val last = lastProgressUpdate.get()
                if (now - last >= 350L || progress >= 0.999f) {
                    if (lastProgressUpdate.compareAndSet(last, now)) {
                        val shouldFlushLog = now - lastLogFlush.get() >= 1500L
                        if (shouldFlushLog) lastLogFlush.set(now)
                        val logText = if (shouldFlushLog) currentLog() else null
                        scope.launch {
                            repository.updateProgress(
                                id = task.id,
                                progress = progress,
                                speed = stats.speed.takeIf { it > 0.0 },
                                fps = stats.videoFps.takeIf { it > 0f },
                                frame = stats.videoFrameNumber,
                                logText = logText
                            )
                            updateProgressNotification(
                                task,
                                "${(progress * 100).toInt()}% · ${spec.format.label}",
                                progress,
                                stats.speed.takeIf { it > 0.0 }
                            )
                        }
                    }
                }
            }
        )
        activeSessionId.set(session.sessionId)
        if (cancelRequested.get()) {
            FFmpegKit.cancel(session.sessionId)
        }
        val completed = deferred.await()
        val returnCode = completed.returnCode
        val canceled = ReturnCode.isCancel(returnCode) || cancelRequested.get()

        if (canceled) {
            repository.update(
                repository.getById(task.id)!!.copy(
                    status = TaskStatus.CANCELED,
                    errorMessage = null,
                    finishedAt = System.currentTimeMillis(),
                    logText = currentLog()
                )
            )
            outputFile.delete()
            inputFile.delete()
            activeTaskId = null
            activeSessionId.set(0L)
            return
        }
        if (!ReturnCode.isSuccess(returnCode)) {
            val error = readableError(currentLog())
            repository.update(
                repository.getById(task.id)!!.copy(
                    status = TaskStatus.FAILED,
                    errorMessage = error,
                    finishedAt = System.currentTimeMillis(),
                    logText = currentLog()
                )
            )
            outputFile.delete()
            inputFile.delete()
            activeTaskId = null
            activeSessionId.set(0L)
            notifyResult(task.id, task.outputName, error, false)
            return
        }
        if (!outputFile.exists() || outputFile.length() <= 0L) {
            val error = "输出文件为空，可能是源文件没有可用音视频流"
            repository.update(
                repository.getById(task.id)!!.copy(
                    status = TaskStatus.FAILED,
                    errorMessage = error,
                    finishedAt = System.currentTimeMillis(),
                    logText = currentLog()
                )
            )
            outputFile.delete()
            inputFile.delete()
            activeTaskId = null
            activeSessionId.set(0L)
            notifyResult(task.id, task.outputName, error, false)
            return
        }

        val saved = try {
            saveOutput(outputFile, task, settings.outputTreeUri)
        } catch (e: Exception) {
            outputFile.delete()
            inputFile.delete()
            throw IllegalStateException(readableError(e.message ?: "无法写入输出目录"), e)
        }
        repository.update(
            repository.getById(task.id)!!.copy(
                status = TaskStatus.COMPLETED,
                progress = 1f,
                outputPath = saved.path,
                outputUri = saved.uri,
                outputBytes = saved.bytes,
                errorMessage = null,
                finishedAt = System.currentTimeMillis(),
                logText = currentLog()
            )
        )
        outputFile.delete()
        inputFile.delete()
        activeTaskId = null
        activeSessionId.set(0L)
        notifyResult(task.id, saved.name, null, true)
    }

    private data class SavedOutput(val name: String, val path: String?, val uri: String, val bytes: Long)

    private suspend fun saveOutput(
        outputFile: File,
        task: TaskEntity,
        treeUri: String?
    ): SavedOutput {
        val ext = task.outputFormat.ext
        if (!treeUri.isNullOrBlank()) {
            val tree = DocumentFile.fromTreeUri(this, Uri.parse(treeUri))
                ?: throw IllegalStateException("输出目录权限已失效，请在设置中重新选择输出目录")
            if (!tree.exists() || !tree.canWrite()) {
                throw IllegalStateException("输出目录不可写，请在设置中重新选择输出目录")
            }
            val existing = tree.listFiles().map { it.name ?: "" }.toSet()
            val name = uniqueFileName(task.outputName, ext) { it in existing }
            val document = tree.createFile(task.outputFormat.mime, name)
                ?: throw IllegalStateException("无法在所选输出目录创建文件")
            contentResolver.openOutputStream(document.uri, "w")?.use { out ->
                outputFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("无法写入输出目录")
            return SavedOutput(name, null, document.uri.toString(), outputFile.length())
        }

        val baseDir = getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.resolve("FFLite")
            ?: filesDir.resolve("outputs")
        if (!baseDir.exists() && !baseDir.mkdirs()) {
            throw IllegalStateException("无法创建输出目录")
        }
        val existing = baseDir.list()?.toSet().orEmpty()
        val name = uniqueFileName(task.outputName, ext) { it in existing }
        val target = File(baseDir, name)
        outputFile.inputStream().use { input ->
            FileOutputStream(target).use { out -> input.copyTo(out) }
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", target)
        return SavedOutput(name, target.absolutePath, uri.toString(), target.length())
    }

    private fun copyInput(uriString: String, target: File) {
        val uri = Uri.parse(uriString)
        contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { out -> input.copyTo(out) }
        } ?: throw IllegalStateException("无法打开源文件")
    }

    private fun extensionFor(task: TaskEntity): String {
        val fromName = task.inputName.substringAfterLast('.', "").lowercase()
        if (fromName.matches(Regex("[a-z0-9]{1,5}"))) return fromName
        val mime = contentResolver.getType(Uri.parse(task.inputUri))
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
    }

    private fun currentLog(): String = synchronized(logLock) {
        logBuffer.toString().takeLast(24_000)
    }

    private fun cancelTask(taskId: String) {
        scope.launch {
            val task = repository.getById(taskId) ?: return@launch
            if (task.status == TaskStatus.QUEUED) {
                repository.update(
                    task.copy(
                        status = TaskStatus.CANCELED,
                        finishedAt = System.currentTimeMillis()
                    )
                )
                return@launch
            }
            if (task.status == TaskStatus.RUNNING && activeTaskId == taskId) {
                cancelRequested.set(true)
                val id = activeSessionId.get()
                if (id > 0L) FFmpegKit.cancel(id)
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // DATA_SYNC 在 Android 14+ 与各 OEM 上兼容性最稳；
            // manifest 同时声明 mediaProcessing 与 dataSync，后续可按系统版本细分。
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, PROGRESS_NOTIFICATION_ID, notification, type)
    }

    private fun updateProgressNotification(task: TaskEntity, text: String, progress: Float, speed: Double?) {
        if (activeTaskId != task.id) return
        val notification = buildProgressNotification(
            title = task.outputName,
            text = text,
            progress = progress,
            speed = speed,
            taskId = task.id
        )
        val manager = getSystemService(NotificationManager::class.java)
        if (canNotify()) manager.notify(PROGRESS_NOTIFICATION_ID, notification)
    }

    private fun buildProgressNotification(
        title: String?,
        text: String,
        progress: Float,
        speed: Double?,
        taskId: String?
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (taskId != null) putExtra(EXTRA_TASK_ID, taskId)
        }
        val openPending = PendingIntent.getActivity(
            this, 100, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelPending = if (taskId != null) {
            PendingIntent.getService(
                this, 200,
                Intent(this, ProcessingService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_TASK_ID, taskId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else null
        val builder = NotificationCompat.Builder(this, CHANNEL_PROCESSING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title ?: "FFLite")
            .setContentText(text + (speed?.let { " · ${"%.1f".format(it)}x" } ?: ""))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, (progress * 100).toInt().coerceIn(0, 100), false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (cancelPending != null) {
            builder.addAction(0, "取消", cancelPending)
        }
        return builder.build()
    }

    private fun notifyResult(taskId: String, outputName: String, error: String?, success: Boolean) {
        if (!canNotify()) return
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TASK_ID, taskId)
        }
        val pending = PendingIntent.getActivity(
            this, 101, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_RESULTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (success) "处理完成" else "处理失败")
            .setContentText(if (success) outputName else (error ?: outputName))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(RESULT_NOTIFICATION_ID, notification)
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROCESSING,
                getString(R.string.channel_processing),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setSound(null, null)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RESULTS,
                getString(R.string.channel_results),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    override fun onTimeout(startId: Int) {
        handleTimeout()
        super.onTimeout(startId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        handleTimeout()
        super.onTimeout(startId, fgsType)
    }

    private fun handleTimeout() {
        cancelRequested.set(true)
        val id = activeSessionId.get()
        if (id > 0L) FFmpegKit.cancel(id)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        val taskId = activeTaskId
        val id = activeSessionId.get()
        if (id > 0L) FFmpegKit.cancel(id)
        if (taskId != null) {
            val snapshot = currentLog()
            // 用应用级 scope，避免服务自己马上销毁时协程被一并取消。
            (application as FFLiteApp).appScope.launch {
                repository.getById(taskId)?.let { task ->
                    if (task.status == TaskStatus.RUNNING) {
                        repository.update(
                            task.copy(
                                status = TaskStatus.INTERRUPTED,
                                errorMessage = "处理服务被系统停止，可从头重试",
                                finishedAt = System.currentTimeMillis(),
                                logText = snapshot
                            )
                        )
                    }
                }
            }
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun readableError(raw: String): String {
        val text = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("frame=") && !it.startsWith("size=") }
            .lastOrNull { it.contains("Error", true) || it.contains("Invalid", true) || it.contains("No space", true) || it.contains("Permission", true) || it.contains("Unknown encoder", true) }
            ?: raw.lineSequence().lastOrNull { it.isNotBlank() }
            ?: "处理失败"
        return when {
            text.contains("No space left", true) -> "存储空间不足，请清理空间或更换输出目录"
            text.contains("Permission denied", true) -> "没有访问权限，请重新选择文件或输出目录"
            text.contains("Invalid data found", true) -> "源文件无法解析，可能不是有效的媒体文件"
            text.contains("Unknown encoder", true) -> "所选编码器不可用，请更换预设或编码器"
            text.contains("No such file", true) -> "找不到源文件，可能已被移动或删除"
            text.contains("Error opening input", true) -> "无法打开源文件，请重新选择文件"
            else -> text.take(180)
        }
    }

    companion object {
        const val ACTION_START = "com.fflite.app.action.START"
        const val ACTION_CANCEL = "com.fflite.app.action.CANCEL"
        const val EXTRA_TASK_ID = "task_id"
        private const val CHANNEL_PROCESSING = "processing"
        private const val CHANNEL_RESULTS = "results"
        private const val PROGRESS_NOTIFICATION_ID = 1001
        private const val RESULT_NOTIFICATION_ID = 1002
    }
}
