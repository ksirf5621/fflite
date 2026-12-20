package com.fflite.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fflite.app.data.AppJson
import com.fflite.app.data.AppSettings
import com.fflite.app.data.db.TaskEntity
import com.fflite.app.data.db.TaskStatus
import com.fflite.app.domain.CommandBuilder
import com.fflite.app.domain.EncodeSpec
import com.fflite.app.domain.EncoderCapabilities
import com.fflite.app.domain.MediaItem
import com.fflite.app.domain.Preset
import com.fflite.app.domain.Presets
import com.fflite.app.domain.buildOutputFileName
import com.fflite.app.service.ProcessingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.util.UUID

data class DraftState(
    val mediaItems: List<MediaItem> = emptyList(),
    val presetId: String? = null,
    val presetName: String = "自定义",
    val spec: EncodeSpec = EncodeSpec(),
    val loadingMedia: Boolean = false
) {
    val media: MediaItem? get() = mediaItems.firstOrNull()
    val isBatch: Boolean get() = mediaItems.size > 1
}

data class MainUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val customPresets: List<Preset> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val draft: DraftState = DraftState(),
    val selectedTaskId: String? = null,
    val allPresets: List<Preset> = Presets.builtIn
)

sealed interface UiEvent {
    data class Navigate(val route: String) : UiEvent
    data class Message(val text: String) : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as com.fflite.app.FFLiteApp).container
    private val taskRepository = container.taskRepository
    private val presetRepository = container.presetRepository
    private val settingsStore = container.settingsStore

    private val draft = MutableStateFlow(DraftState())
    private val selectedTaskId = MutableStateFlow<String?>(null)
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        taskRepository.observeAll(),
        presetRepository.observeCustom(),
        settingsStore.flow,
        draft,
        selectedTaskId
    ) { tasks, custom, settings, draftState, selected ->
        MainUiState(
            tasks = tasks,
            customPresets = custom,
            settings = settings,
            draft = draftState,
            selectedTaskId = selected,
            allPresets = Presets.builtIn + custom
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainUiState())

    /** 进程被系统回收后，用户再次回到前台时继续处理尚未开始的任务。 */
    fun resumeQueuedTasks() {
        viewModelScope.launch {
            taskRepository.nextQueued().forEach { startProcessing(it.id) }
        }
    }

    fun onMediaPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val context = getApplication<Application>()
        viewModelScope.launch {
            draft.update { it.copy(loadingMedia = true) }
            val items = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        // 让任务在进程重启后仍可访问用户选择的媒体。
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    runCatching { readMedia(context, uri) }.getOrNull()
                }
            }
            if (items.isEmpty()) {
                draft.update { it.copy(loadingMedia = false) }
                _events.emit(UiEvent.Message("无法读取这个媒体文件，请重新选择"))
                return@launch
            }
            val skipped = uris.size - items.size
            val hardware = settingsStore.flow.first().hardwareAccel
            val preset = Presets.default
            draft.value = DraftState(
                mediaItems = items,
                presetId = preset.id,
                presetName = preset.name,
                spec = preset.spec.copy(hardwareAccel = hardware)
            )
            if (skipped > 0) {
                _events.emit(UiEvent.Message("已跳过 $skipped 个无法读取的文件"))
            }
            _events.emit(UiEvent.Navigate(ROUTE_PICKER))
        }
    }

    fun choosePreset(preset: Preset) {
        viewModelScope.launch {
            val hardware = settingsStore.flow.first().hardwareAccel
            draft.update {
                it.copy(
                    presetId = preset.id,
                    presetName = preset.name,
                    spec = preset.spec.copy(hardwareAccel = hardware && preset.spec.hardwareAccel)
                )
            }
        }
    }

    fun chooseCustomSpec() {
        draft.update {
            it.copy(
                presetId = null,
                presetName = "自定义",
                spec = EncodeSpec()
            )
        }
    }

    fun updateSpec(spec: EncodeSpec) {
        draft.update { it.copy(spec = spec) }
    }

    fun startTask() {
        val state = uiState.value
        val mediaItems = state.draft.mediaItems
        if (mediaItems.isEmpty()) return
        val spec = state.draft.spec.copy(
            hardwareAccel = state.draft.spec.hardwareAccel && state.settings.hardwareAccel
        )
        val presetName = state.draft.presetName
        val presetId = state.draft.presetId ?: "custom"
        val args = CommandBuilder.buildArgs(
            inputPath = "input.tmp",
            outputPath = "output.tmp",
            spec = spec,
            capabilities = EncoderCapabilities.FullLgpl
        )
        val specJson = AppJson.json.encodeToString(EncodeSpec.serializer(), spec)
        val argsJson = AppJson.json.encodeToString(ListSerializer(String.serializer()), args)
        val groupId = if (mediaItems.size > 1) UUID.randomUUID().toString() else null
        val tasks = mediaItems.map { media ->
            TaskEntity(
                id = UUID.randomUUID().toString(),
                inputUri = media.uri,
                inputName = media.name,
                sourceDurationMs = media.durationMs,
                sourceSizeBytes = media.sizeBytes,
                outputName = buildOutputFileName(
                    state.settings.fileNameTemplate,
                    media.name,
                    presetName,
                    spec.format.ext
                ),
                outputFormat = spec.format,
                presetId = presetId,
                presetName = presetName,
                specJson = specJson,
                commandArgsJson = argsJson,
                status = TaskStatus.QUEUED,
                groupId = groupId
            )
        }
        viewModelScope.launch {
            try {
                tasks.forEach { taskRepository.upsert(it) }
                selectedTaskId.value = tasks.first().id
                tasks.forEach { startProcessing(it.id) }
                _events.emit(UiEvent.Navigate(if (tasks.size > 1) ROUTE_QUEUE else ROUTE_RUNNING))
            } catch (e: Exception) {
                _events.emit(UiEvent.Message("创建任务失败：${e.message ?: "未知错误"}"))
            }
        }
    }

    fun openTask(id: String) {
        selectedTaskId.value = id
        _events.tryEmit(UiEvent.Navigate(ROUTE_RUNNING))
    }

    fun cancelTask(task: TaskEntity) {
        viewModelScope.launch {
            if (task.status == TaskStatus.QUEUED) {
                taskRepository.update(
                    task.copy(
                        status = TaskStatus.CANCELED,
                        finishedAt = System.currentTimeMillis()
                    )
                )
                _events.emit(UiEvent.Message("已取消排队任务"))
            } else {
                val context = getApplication<Application>()
                context.startService(
                    Intent(context, ProcessingService::class.java).apply {
                        action = ProcessingService.ACTION_CANCEL
                        putExtra(ProcessingService.EXTRA_TASK_ID, task.id)
                    }
                )
            }
        }
    }

    fun cancelGroup(groupId: String) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            uiState.value.tasks
                .filter {
                    it.groupId == groupId &&
                        (it.status == TaskStatus.QUEUED || it.status == TaskStatus.RUNNING)
                }
                .forEach { task ->
                    if (task.status == TaskStatus.QUEUED) {
                        taskRepository.update(
                            task.copy(
                                status = TaskStatus.CANCELED,
                                finishedAt = System.currentTimeMillis()
                            )
                        )
                    } else {
                        context.startService(
                            Intent(context, ProcessingService::class.java).apply {
                                action = ProcessingService.ACTION_CANCEL
                                putExtra(ProcessingService.EXTRA_TASK_ID, task.id)
                            }
                        )
                    }
                }
            _events.emit(UiEvent.Message("已取消批量任务"))
        }
    }

    fun retryTask(task: TaskEntity) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val spec = taskRepository.specOf(task).copy(
                hardwareAccel = taskRepository.specOf(task).hardwareAccel &&
                    settingsStore.flow.first().hardwareAccel
            )
            val args = CommandBuilder.buildArgs(
                inputPath = "input.tmp",
                outputPath = "output.tmp",
                spec = spec,
                capabilities = EncoderCapabilities.FullLgpl
            )
            val newTask = task.copy(
                id = UUID.randomUUID().toString(),
                specJson = AppJson.json.encodeToString(EncodeSpec.serializer(), spec),
                commandArgsJson = AppJson.json.encodeToString(ListSerializer(String.serializer()), args),
                status = TaskStatus.QUEUED,
                progress = 0f,
                speed = null,
                fps = null,
                currentFrame = null,
                outputBytes = null,
                outputPath = null,
                outputUri = null,
                errorMessage = null,
                createdAt = System.currentTimeMillis(),
                startedAt = null,
                finishedAt = null,
                logText = ""
            )
            taskRepository.upsert(newTask)
            selectedTaskId.value = newTask.id
            startProcessing(newTask.id)
            _events.emit(UiEvent.Navigate(ROUTE_RUNNING))
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            taskRepository.delete(task)
            if (task.status == TaskStatus.COMPLETED && task.outputPath != null) {
                runCatching { File(task.outputPath).delete() }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            taskRepository.observeAll().first()
                .filter { !it.status.isActive }
                .forEach { taskRepository.delete(it) }
            _events.emit(UiEvent.Message("已清空历史任务"))
        }
    }

    fun saveCustomPreset(name: String) {
        val d = uiState.value.draft
        viewModelScope.launch {
            val saved = presetRepository.save(name, com.fflite.app.domain.PresetCategory.TRANSCODE, d.spec)
            draft.update { it.copy(presetId = saved.id, presetName = saved.name) }
            _events.emit(UiEvent.Message("已保存预设「${saved.name}」"))
        }
    }

    fun deleteCustomPreset(id: String) {
        viewModelScope.launch {
            presetRepository.delete(id)
            if (draft.value.presetId == id) {
                draft.update { it.copy(presetId = null, presetName = "自定义") }
            }
        }
    }

    fun setTheme(mode: com.fflite.app.domain.ThemeMode) {
        viewModelScope.launch { settingsStore.setTheme(mode) }
    }

    fun setColorStyle(style: com.fflite.app.domain.ColorStyle) {
        viewModelScope.launch { settingsStore.setColorStyle(style) }
    }

    fun setSeedColor(color: Int) {
        viewModelScope.launch { settingsStore.setSeedColor(color) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDynamicColor(enabled) }
    }

    fun setFileNameTemplate(template: String) {
        viewModelScope.launch { settingsStore.setFileNameTemplate(template) }
    }

    fun setHardwareAccel(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHardwareAccel(enabled) }
    }

    fun setAdvancedVisible(visible: Boolean) {
        viewModelScope.launch { settingsStore.setAdvancedVisible(visible) }
    }

    fun setOutputTree(uri: Uri?) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
            }
            settingsStore.setOutputTree(uri?.toString())
        }
    }

    private fun startProcessing(taskId: String) {
        val context = getApplication<Application>()
        ContextCompat.startForegroundService(
            context,
            Intent(context, ProcessingService::class.java).apply {
                action = ProcessingService.ACTION_START
                putExtra(ProcessingService.EXTRA_TASK_ID, taskId)
            }
        )
    }

    private fun readMedia(context: Context, uri: Uri): MediaItem? {
        val resolver = context.contentResolver
        var name = "未命名媒体"
        var size: Long? = null
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
        val mime = resolver.getType(uri)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
            var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                val temp = width
                width = height
                height = temp
            }
            return MediaItem(
                uri = uri.toString(),
                name = name,
                mime = mime,
                durationMs = duration.coerceAtLeast(0L),
                sizeBytes = size,
                width = width,
                height = height
            )
        } finally {
            retriever.release()
        }
    }

    companion object {
        const val ROUTE_HOME = "home"
        const val ROUTE_QUEUE = "queue"
        const val ROUTE_PRESETS = "presets"
        const val ROUTE_SETTINGS = "settings"
        const val ROUTE_PICKER = "picker"
        const val ROUTE_EDITOR = "editor"
        const val ROUTE_RUNNING = "running"
    }
}
