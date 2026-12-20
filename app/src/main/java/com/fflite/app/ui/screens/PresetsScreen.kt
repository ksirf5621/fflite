package com.fflite.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fflite.app.domain.AudioCodecKind
import com.fflite.app.domain.EncodeSpec
import com.fflite.app.domain.OutputKind
import com.fflite.app.domain.Preset
import com.fflite.app.domain.PresetCategory
import com.fflite.app.domain.Presets
import com.fflite.app.domain.VideoCodecKind
import com.fflite.app.ui.MainUiState
import com.fflite.app.ui.MainViewModel
import com.fflite.app.ui.components.FFLiteBottomBar
import com.fflite.app.ui.theme.LocalPrismScheme
import com.fflite.app.ui.theme.prism.PrismCard
import com.fflite.app.ui.theme.prism.PrismMotion
import com.fflite.app.ui.theme.prism.PrismShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsScreen(
    uiState: MainUiState,
    onDeleteCustom: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    var detail by remember { mutableStateOf<Preset?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val activeCount = uiState.tasks.count { it.status.isActive }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("预设", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        bottomBar = {
            FFLiteBottomBar(
                currentRoute = MainViewModel.ROUTE_PRESETS,
                activeCount = activeCount,
                onNavigate = onNavigate
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "预设决定输出格式与画质，选中后还可以继续微调。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PresetCategory.entries.forEach { category ->
                val list = Presets.builtIn.filter { it.category == category }
                if (list.isNotEmpty()) {
                    item(key = "header_${category.name}") {
                        Text(
                            category.label,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                        )
                    }
                    items(list, key = { it.id }) { preset ->
                        PresetListCard(
                            preset = preset,
                            onClick = { detail = preset }
                        )
                    }
                }
            }
            item(key = "custom_header") {
                Text(
                    "我的预设",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                )
            }
            if (uiState.customPresets.isEmpty()) {
                item {
                    Surface(
                        shape = PrismShapes.continuous(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    ) {
                        Text(
                            "还没有自定义预设。在“调整参数”页面右上角点击“存为预设”即可保存当前参数。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.customPresets, key = { it.id }) { preset ->
                    PresetListCard(
                        preset = preset,
                        onClick = { detail = preset },
                        onDelete = { deleteId = preset.id }
                    )
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    detail?.let { preset ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(preset.name) },
            text = {
                Column {
                    Text(
                        preset.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(specSummary(preset.spec), style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { detail = null }) { Text("关闭") }
            }
        )
    }
    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("删除自定义预设？") },
            text = { Text("只会删除预设，不影响已经处理好的文件。") },
            confirmButton = {
                TextButton(onClick = {
                    deleteId = null
                    onDeleteCustom(id)
                }) {
                    Text(
                        "删除",
                        color = LocalPrismScheme.current.destructive
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun PresetListCard(
    preset: Preset,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val deleteInteraction = remember { MutableInteractionSource() }
    PrismCard(
        modifier = Modifier
            .fillMaxWidth()
            .prismPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = PrismShapes.continuous(20.dp),
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Tune,
                null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(preset.name, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    preset.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    preset.spec.format.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.prismPressScale(deleteInteraction, 0.9f),
                    interactionSource = deleteInteraction
                ) {
                    Icon(
                        Icons.Outlined.Delete,
                        "删除预设",
                        tint = LocalPrismScheme.current.destructive
                    )
                }
            }
        }
    }
}

/**
 * Prism 按压反馈：按下时轻微缩小，松手后用 [PrismMotion.press] 弹回。
 *
 * 与涟漪不同，缩放反馈更贴近「液态玻璃」的观感：面板被按下去时会先塌陷一点。
 */
@Composable
private fun Modifier.prismPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f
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

fun specSummary(spec: EncodeSpec): String = buildString {
    append("格式：${spec.format.label}\n")
    when (spec.format.kind) {
        OutputKind.VIDEO -> {
            append("视频：${spec.videoCodec.label}")
            if (spec.videoCodec != VideoCodecKind.COPY) {
                append(" · 画质 ${spec.quality}%")
                append(" · 分辨率 ${spec.resolution?.let { "${it}p" } ?: "原始"}")
                append(" · 帧率 ${spec.frameRate?.let { "${it}fps" } ?: "自动"}")
                append(" · 硬件编码 ${if (spec.hardwareAccel) "开" else "关"}")
            }
            append("\n")
            append("音频：${spec.audioCodec.label}")
            if (spec.audioCodec != AudioCodecKind.COPY && spec.audioCodec != AudioCodecKind.NONE &&
                spec.audioCodec != AudioCodecKind.FLAC
            ) {
                append(" · ${spec.audioBitrateKbps}kbps")
            }
            append("\n")
        }
        OutputKind.AUDIO -> {
            append("音频：${spec.audioCodec.label}")
            if (spec.audioCodec != AudioCodecKind.FLAC) append(" · ${spec.audioBitrateKbps}kbps")
            append("\n")
        }
        OutputKind.GIF -> {
            append("GIF：${spec.gifFps} fps · ${spec.gifWidth}px 宽\n")
        }
    }
    if (spec.trimStartMs != null || spec.trimEndMs != null) {
        append("裁剪：${spec.trimStartMs?.let { "${it / 1000.0}s" } ?: "0s"} → ")
        append(spec.trimEndMs?.let { "${it / 1000.0}s" } ?: "结尾")
        append("\n")
    }
    if (spec.extraArgs.isNotEmpty()) {
        append("附加参数：${spec.extraArgs.joinToString(" ")}")
    }
}.trim()
