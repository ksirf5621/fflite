package com.fflite.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.List
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fflite.app.data.db.TaskEntity
import com.fflite.app.data.db.TaskStatus
import com.fflite.app.ui.MainUiState
import com.fflite.app.ui.MainViewModel
import com.fflite.app.ui.components.EmptyState
import com.fflite.app.ui.components.FFLiteBottomBar
import com.fflite.app.ui.components.LogSheet
import com.fflite.app.ui.components.TaskCard
import com.fflite.app.ui.theme.LocalPrismScheme
import com.fflite.app.ui.theme.prism.PrismCard
import com.fflite.app.ui.theme.prism.PrismMotion
import com.fflite.app.ui.theme.prism.PrismShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(
    uiState: MainUiState,
    onOpenTask: (String) -> Unit,
    onCancel: (TaskEntity) -> Unit,
    onCancelGroup: (String) -> Unit,
    onRetry: (TaskEntity) -> Unit,
    onShare: (TaskEntity) -> Unit,
    onDelete: (TaskEntity) -> Unit,
    onClearHistory: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val active = uiState.tasks.filter { it.status.isActive }
    val history = uiState.tasks.filter { !it.status.isActive }
    // 批量卡片展示整个批次（含已完成的文件），只要批次里还有进行中的任务就保留。
    val activeGroups = uiState.tasks
        .filter { it.groupId != null }
        .groupBy { it.groupId.orEmpty() }
        .filterValues { group -> group.any { it.status.isActive } }
    var logTask by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val prism = LocalPrismScheme.current
    val clearInteraction = remember { MutableInteractionSource() }
    val confirmInteraction = remember { MutableInteractionSource() }
    val dismissInteraction = remember { MutableInteractionSource() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("任务队列", fontWeight = FontWeight.Bold) },
                actions = {
                    if (history.isNotEmpty()) {
                        TextButton(
                            onClick = { confirmClear = true },
                            modifier = Modifier.then(queuePressModifier(clearInteraction)),
                            interactionSource = clearInteraction,
                            colors = ButtonDefaults.textButtonColors(contentColor = prism.destructive)
                        ) { Text("清空历史") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        bottomBar = {
            FFLiteBottomBar(
                currentRoute = MainViewModel.ROUTE_QUEUE,
                activeCount = active.size,
                onNavigate = onNavigate
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.tasks.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.List,
                        title = "队列是空的",
                        subtitle = "从首页选择视频或音频后，处理任务会出现在这里。"
                    )
                }
            }
            if (active.isNotEmpty()) {
                item {
                    Text("进行中 · ${active.size}", style = MaterialTheme.typography.titleMedium)
                }
                if (activeGroups.isNotEmpty()) {
                    item {
                        Text("批量队列", style = MaterialTheme.typography.labelLarge)
                    }
                    items(activeGroups.entries.toList(), key = { it.key }) { entry ->
                        BatchGroupCard(
                            tasks = entry.value,
                            onCancelGroup = { onCancelGroup(entry.key) }
                        )
                    }
                }
                items(active, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onOpen = { onOpenTask(task.id) },
                        onCancel = { onCancel(task) },
                        onRetry = { onRetry(task) },
                        onShare = { onShare(task) },
                        onDelete = { onDelete(task) },
                        onLog = { logTask = task.id }
                    )
                }
            }
            if (history.isNotEmpty()) {
                item {
                    Text("历史记录 · ${history.size}", style = MaterialTheme.typography.titleMedium)
                }
                items(history, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onOpen = { onOpenTask(task.id) },
                        onCancel = { onCancel(task) },
                        onRetry = { onRetry(task) },
                        onShare = { onShare(task) },
                        onDelete = { onDelete(task) },
                        onLog = { logTask = task.id }
                    )
                }
            }
        }
    }

    val viewed = uiState.tasks.firstOrNull { it.id == logTask }
    if (viewed != null) {
        LogSheet(
            title = "FFmpeg 日志 · ${viewed.presetName}",
            logText = viewed.logText,
            onDismiss = { logTask = null }
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空历史记录？") },
            text = { Text("会删除所有已完成、失败和已取消的任务记录，已输出的文件不会被删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearHistory()
                    },
                    modifier = Modifier.then(queuePressModifier(confirmInteraction)),
                    interactionSource = confirmInteraction,
                    colors = ButtonDefaults.textButtonColors(contentColor = prism.destructive)
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmClear = false },
                    interactionSource = dismissInteraction,
                    modifier = Modifier.then(queuePressModifier(dismissInteraction))
                ) { Text("取消") }
            }
        )
    }
}

@Composable
private fun BatchGroupCard(
    tasks: List<TaskEntity>,
    onCancelGroup: () -> Unit
) {
    val total = tasks.size
    val hasActive = tasks.any { it.status.isActive }
    val finished = tasks.count {
        it.status == TaskStatus.COMPLETED ||
            it.status == TaskStatus.FAILED ||
            it.status == TaskStatus.CANCELED
    }
    val activeTask = tasks.firstOrNull { it.status == TaskStatus.RUNNING }
    val progress = if (total == 0) 0f else {
        if (activeTask != null) {
            (finished + activeTask.progress.coerceIn(0f, 1f)) / total
        } else {
            finished.toFloat() / total
        }
    }
    val prism = LocalPrismScheme.current
    val cancelInteraction = remember { MutableInteractionSource() }
    PrismCard(
        modifier = Modifier.fillMaxWidth(),
        shape = PrismShapes.continuous(22.dp),
        contentPadding = 0.dp
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "批量任务 · $total 个文件",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        if (activeTask != null) {
                            "正在处理：${activeTask.inputName}"
                        } else {
                            "已完成 $finished / $total"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeTask == null && finished == total) {
                            prism.success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                if (hasActive) {
                    TextButton(
                        onClick = onCancelGroup,
                        modifier = Modifier.then(queuePressModifier(cancelInteraction)),
                        interactionSource = cancelInteraction,
                        colors = ButtonDefaults.textButtonColors(contentColor = prism.destructive)
                    ) { Text("全部取消") }
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

/**
 * Prism 按压反馈：按下时轻微缩小，松开后用 [PrismMotion.press] 弹回。
 */
@Composable
private fun queuePressModifier(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = PrismMotion.press,
        label = "queue-press-scale"
    )
    return Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
