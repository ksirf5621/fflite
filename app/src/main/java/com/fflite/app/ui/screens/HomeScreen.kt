package com.fflite.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fflite.app.data.db.TaskEntity
import com.fflite.app.ui.MainUiState
import com.fflite.app.ui.MainViewModel
import com.fflite.app.ui.components.EmptyState
import com.fflite.app.ui.components.FFLiteBottomBar
import com.fflite.app.ui.components.TaskCard
import com.fflite.app.ui.theme.prism.PrismCard
import com.fflite.app.ui.theme.prism.PrismMotion
import com.fflite.app.ui.theme.prism.PrismShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: MainUiState,
    onMediaPicked: (List<Uri>) -> Unit,
    onOpenTask: (String) -> Unit,
    onCancel: (TaskEntity) -> Unit,
    onRetry: (TaskEntity) -> Unit,
    onShare: (TaskEntity) -> Unit,
    onDelete: (TaskEntity) -> Unit,
    onLog: (TaskEntity) -> Unit,
    onNavigate: (String) -> Unit
) {
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onMediaPicked(uris)
        }
    }
    val active = uiState.tasks.filter { it.status.isActive }
    val recent = uiState.tasks.filter { !it.status.isActive }.take(4)
    val activeCount = active.size

    // 每个可点击元素一个交互源，用来驱动 Prism 的按压缩放反馈。
    val mediaInteraction = remember { MutableInteractionSource() }
    val settingsInteraction = remember { MutableInteractionSource() }
    val queueInteraction = remember { MutableInteractionSource() }
    val allInteraction = remember { MutableInteractionSource() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(PrismShapes.continuous(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.FolderOpen,
                                null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        Text("FFLite", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onNavigate(MainViewModel.ROUTE_SETTINGS) },
                        modifier = Modifier.pressScale(settingsInteraction, 0.9f),
                        interactionSource = settingsInteraction
                    ) {
                        Icon(Icons.Outlined.Settings, "设置")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        bottomBar = {
            FFLiteBottomBar(
                currentRoute = MainViewModel.ROUTE_HOME,
                activeCount = activeCount,
                onNavigate = onNavigate
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        "把视频变成\n你需要的格式",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "本地 FFmpeg · 文件不上传 · 后台运行",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                // 强调块：仍然是 Surface，但换成连续圆角并加上按压反馈。
                Surface(
                    onClick = { picker.launch(arrayOf("video/*", "audio/*")) },
                    enabled = !uiState.draft.loadingMedia,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(mediaInteraction, 0.97f),
                    shape = PrismShapes.continuous(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                    interactionSource = mediaInteraction
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.draft.loadingMedia) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Icon(
                                    Icons.Outlined.Add,
                                    null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (uiState.draft.loadingMedia) "正在读取媒体信息…" else "选择视频或音频（可多选）",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "从相册或文件中选择，支持批量加入队列",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                            )
                        }
                    }
                }
            }
            if (active.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("正在处理", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = { onNavigate(MainViewModel.ROUTE_QUEUE) },
                            modifier = Modifier.pressScale(queueInteraction, 0.95f),
                            interactionSource = queueInteraction
                        ) {
                            Text("队列")
                        }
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
                        onLog = { onLog(task) }
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("最近任务", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    if (uiState.tasks.isNotEmpty()) {
                        TextButton(
                            onClick = { onNavigate(MainViewModel.ROUTE_QUEUE) },
                            modifier = Modifier.pressScale(allInteraction, 0.95f),
                            interactionSource = allInteraction
                        ) {
                            Text("查看全部")
                        }
                    }
                }
            }
            if (uiState.tasks.isEmpty()) {
                item {
                    PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 0.dp
                    ) {
                        EmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = "还没有处理任务",
                            subtitle = "选择一个视频或音频，挑个预设，几秒就能开始。"
                        )
                    }
                }
            } else if (recent.isEmpty()) {
                item {
                    Text(
                        "任务完成后会显示在这里",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(recent, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onOpen = { onOpenTask(task.id) },
                        onCancel = { onCancel(task) },
                        onRetry = { onRetry(task) },
                        onShare = { onShare(task) },
                        onDelete = { onDelete(task) },
                        onLog = { onLog(task) }
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

/**
 * Prism 按压反馈：按下时轻微缩小，松开时用 [PrismMotion.press] 弹回原位。
 *
 * 交互源需要交给真正处理点击的组件（Surface / IconButton / TextButton），
 * 这里只负责把按下状态翻译成缩放动画。
 */
@Composable
private fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = PrismMotion.press,
        label = "prism-press-scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
