package com.fflite.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fflite.app.data.db.TaskEntity
import com.fflite.app.data.db.TaskStatus
import com.fflite.app.ui.components.StatusBadge
import com.fflite.app.ui.components.formatBytes
import com.fflite.app.ui.components.formatDuration
import com.fflite.app.ui.components.formatSpeed
import com.fflite.app.ui.components.formatTime
import com.fflite.app.ui.theme.LocalPrismScheme
import com.fflite.app.ui.theme.prism.PrismCard
import com.fflite.app.ui.theme.prism.PrismGlassSurface
import com.fflite.app.ui.theme.prism.PrismMotion
import com.fflite.app.ui.theme.prism.PrismShapes
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunningScreen(
    task: TaskEntity?,
    onBack: () -> Unit,
    onCancel: (TaskEntity) -> Unit,
    onRetry: (TaskEntity) -> Unit,
    onOpen: (TaskEntity) -> Unit,
    onShare: (TaskEntity) -> Unit
) {
    var showLog by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val prism = LocalPrismScheme.current

    val backSource = remember { MutableInteractionSource() }
    val emptyBackSource = remember { MutableInteractionSource() }
    val cancelSource = remember { MutableInteractionSource() }
    val retrySource = remember { MutableInteractionSource() }
    val openSource = remember { MutableInteractionSource() }
    val shareSource = remember { MutableInteractionSource() }
    val againSource = remember { MutableInteractionSource() }
    val logAllSource = remember { MutableInteractionSource() }
    val copySource = remember { MutableInteractionSource() }

    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(task?.id, task?.status, task?.startedAt) {
        val current = task
        if (current != null && current.status == TaskStatus.RUNNING && current.startedAt != null) {
            while (true) {
                elapsed = (System.currentTimeMillis() - current.startedAt).coerceAtLeast(0L)
                delay(1000)
            }
        } else {
            elapsed = if (current != null && current.startedAt != null && current.finishedAt != null) {
                (current.finishedAt - current.startedAt).coerceAtLeast(0L)
            } else {
                0L
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("任务详情", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        interactionSource = backSource,
                        modifier = Modifier.pressFeedback(backSource)
                    ) {
                        Icon(Icons.Outlined.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { padding ->
        if (task == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("任务不存在或已被删除", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onBack,
                    interactionSource = emptyBackSource,
                    modifier = Modifier.pressFeedback(emptyBackSource)
                ) { Text("返回") }
            }
            return@Scaffold
        }

        val isRunning = task.status == TaskStatus.RUNNING
        val isQueued = task.status == TaskStatus.QUEUED
        val isDone = task.status == TaskStatus.COMPLETED
        val isFailed = task.status == TaskStatus.FAILED
        val progress = if (isQueued) 0f else task.progress
        val percent = (progress * 100).toInt().coerceIn(0, 100)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StatusBadge(task.status)
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier.size(188.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isDone) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        null,
                        tint = prism.success,
                        modifier = Modifier.size(150.dp)
                    )
                } else if (isFailed) {
                    Icon(
                        Icons.Outlined.ErrorOutline,
                        null,
                        tint = prism.destructive,
                        modifier = Modifier.size(150.dp)
                    )
                } else {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(188.dp),
                        color = if (isQueued) MaterialTheme.colorScheme.outline
                        else MaterialTheme.colorScheme.primary,
                        strokeWidth = 10.dp,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isDone) {
                        Text("完成", style = MaterialTheme.typography.titleLarge)
                    } else if (isFailed) {
                        Text("失败", style = MaterialTheme.typography.titleLarge)
                    } else {
                        Text(
                            if (isQueued) "等待" else "$percent%",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isRunning) {
                            Spacer(Modifier.height(2.dp))
                            formatSpeed(task.speed)?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                task.outputName,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${task.outputFormat.label} · ${task.presetName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            when {
                isRunning -> Text(
                    "正在处理，可切换到其他页面或锁屏，任务会继续运行",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                isQueued -> Text(
                    "队列中前面的任务完成后会自动开始",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                isDone -> Text(
                    "已保存 · ${formatBytes(task.outputBytes)} · 用时 ${formatDuration(elapsed)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = prism.success
                )
                isFailed -> Text(
                    "处理没有完成，源文件不会被修改",
                    style = MaterialTheme.typography.bodySmall,
                    color = prism.destructive
                )
                else -> Text(
                    task.errorMessage ?: "任务已结束",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(18.dp))

            if (isRunning || isQueued) {
                StatsCard(task, elapsed, isQueued)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { onCancel(task) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .pressFeedback(cancelSource),
                    shape = PrismShapes.continuous(16.dp),
                    interactionSource = cancelSource,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = prism.destructiveContainer,
                        contentColor = prism.onDestructiveContainer
                    )
                ) { Text("取消任务") }
            }
            if (isFailed || task.status == TaskStatus.CANCELED || task.status == TaskStatus.INTERRUPTED) {
                if (task.errorMessage != null) {
                    PrismGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = PrismShapes.continuous(22.dp),
                        tint = prism.destructiveContainer,
                        alpha = 0.55f
                    ) {
                        Text(
                            task.errorMessage,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = prism.onDestructiveContainer
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
                Button(
                    onClick = { onRetry(task) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .pressFeedback(retrySource),
                    shape = PrismShapes.continuous(16.dp),
                    interactionSource = retrySource
                ) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("从头重试")
                }
            }
            if (isDone) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { onOpen(task) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .pressFeedback(openSource),
                        shape = PrismShapes.continuous(16.dp),
                        interactionSource = openSource
                    ) {
                        Text("打开")
                    }
                    OutlinedButton(
                        onClick = { onShare(task) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .pressFeedback(shareSource),
                        shape = PrismShapes.continuous(16.dp),
                        interactionSource = shareSource
                    ) {
                        Icon(Icons.Outlined.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("分享")
                    }
                }
                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = { onRetry(task) },
                    interactionSource = againSource,
                    modifier = Modifier.pressFeedback(againSource)
                ) { Text("再处理一次") }
            }

            if (task.logText.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                PrismCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PrismShapes.continuous(22.dp),
                    contentPadding = 14.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Terminal, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("FFmpeg 日志", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = { showLog = true },
                            interactionSource = logAllSource,
                            modifier = Modifier.pressFeedback(logAllSource)
                        ) { Text("查看全部") }
                    }
                    Text(
                        task.logText.lines().takeLast(6).joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            lineHeight = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showLog && task != null) {
        ModalBottomSheet(
            onDismissRequest = { showLog = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("FFmpeg 日志", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(task.logText))
                            showLog = false
                        },
                        interactionSource = copySource,
                        modifier = Modifier.pressFeedback(copySource)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, "复制日志")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    task.logText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .verticalScroll(rememberScrollState())
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun StatsCard(task: TaskEntity, elapsed: Long, queued: Boolean) {
    PrismCard(
        modifier = Modifier.fillMaxWidth(),
        shape = PrismShapes.continuous(22.dp),
        contentPadding = 16.dp
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            StatItem("进度", if (queued) "排队中" else "${(task.progress * 100).toInt()}%", Modifier.weight(1f))
            StatItem("速度", formatSpeed(task.speed) ?: "--", Modifier.weight(1f))
            StatItem("剩余", etaText(task, elapsed), Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            StatItem("帧率", task.fps?.let { "%.1f fps".format(it) } ?: "--", Modifier.weight(1f))
            StatItem("已处理帧", task.currentFrame?.toString() ?: "--", Modifier.weight(1f))
            StatItem("已用", formatDuration(elapsed), Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "开始时间 ${task.startedAt?.let { formatTime(it) } ?: "等待中"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

/**
 * Prism 按压反馈：按下时轻微缩放，松手回弹。
 *
 * 使用 [PrismMotion.press] 动画规格，通过 [MutableInteractionSource] 感知按压状态。
 */
@Composable
private fun Modifier.pressFeedback(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = PrismMotion.press,
        label = "running-press-scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

private fun etaText(task: TaskEntity, elapsed: Long): String {
    if (task.status != TaskStatus.RUNNING || task.progress <= 0.02f || elapsed <= 0L) return "--"
    val remaining = (elapsed * (1f - task.progress) / task.progress).toLong()
    return formatDuration(remaining)
}
