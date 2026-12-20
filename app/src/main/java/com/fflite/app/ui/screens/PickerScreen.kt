package com.fflite.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fflite.app.domain.MediaItem
import com.fflite.app.domain.Preset
import com.fflite.app.domain.PresetCategory
import com.fflite.app.domain.estimateOutputBytes
import com.fflite.app.ui.components.MediaSummaryCard
import com.fflite.app.ui.components.SelectChips
import com.fflite.app.ui.components.formatBytes
import com.fflite.app.ui.theme.prism.PrismCard
import com.fflite.app.ui.theme.prism.PrismGlassSurface
import com.fflite.app.ui.theme.prism.PrismMotion
import com.fflite.app.ui.theme.prism.PrismShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerScreen(
    media: MediaItem?,
    mediaCount: Int = if (media == null) 0 else 1,
    presets: List<Preset>,
    selectedPresetId: String?,
    onBack: () -> Unit,
    onSelectPreset: (Preset) -> Unit,
    onCustom: () -> Unit,
    onNext: () -> Unit
) {
    var category by rememberSaveable { mutableStateOf<PresetCategory?>(null) }
    val filtered = if (category == null) presets else presets.filter { it.category == category }

    // 按压反馈（PrismMotion.press）
    val backInteraction = remember { MutableInteractionSource() }
    val backScale = rememberPressScale(backInteraction)
    val nextInteraction = remember { MutableInteractionSource() }
    val nextScale = rememberPressScale(nextInteraction)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("选择预设", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        interactionSource = backInteraction,
                        modifier = Modifier.graphicsLayer {
                            scaleX = backScale
                            scaleY = backScale
                        }
                    ) {
                        Icon(Icons.Outlined.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        bottomBar = {
            PrismGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = PrismShapes.continuous(
                    topStart = 24.dp,
                    topEnd = 24.dp,
                    bottomEnd = 0.dp,
                    bottomStart = 0.dp
                ),
                alpha = 0.86f
            ) {
                Button(
                    onClick = onNext,
                    enabled = media != null,
                    interactionSource = nextInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(52.dp)
                        .graphicsLayer {
                            scaleX = nextScale
                            scaleY = nextScale
                        },
                    shape = PrismShapes.continuous(24.dp)
                ) {
                    Text(
                        if (mediaCount > 1) "下一步 · 调整批量参数（$mediaCount 个）" else "下一步 · 调整参数",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (media != null) {
                item { MediaSummaryCard(media) }
                if (mediaCount > 1) {
                    item {
                        Text(
                            "已选择 $mediaCount 个文件，以上为第一个文件的信息，其余将按同一预设处理。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Text(
                    "给任务选一个起点",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            item {
                val options = buildList {
                    add("全部" to (category == null))
                    PresetCategory.entries.forEach { add(it.label to (category == it)) }
                }
                SelectChips(
                    options = options,
                    onClick = { index ->
                        category = if (index == 0) null else PresetCategory.entries[index - 1]
                    }
                )
            }
            items(filtered, key = { it.id }) { preset ->
                PresetRow(
                    preset = preset,
                    media = media,
                    selected = selectedPresetId == preset.id,
                    onClick = { onSelectPreset(preset) }
                )
            }
            item {
                val interactionSource = remember { MutableInteractionSource() }
                val scale = rememberPressScale(interactionSource)
                val shape = PrismShapes.continuous(20.dp)
                PrismCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(shape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onCustom
                        ),
                    shape = shape,
                    contentPadding = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(PrismShapes.continuous(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("自定义参数", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "手动设置封装、编码、分辨率、裁剪与帧率",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(4.dp)) }
        }
    }
}

/**
 * 按压反馈的缩放系数：按下时轻微缩小，松手后按 [PrismMotion.press] 弹回。
 */
@Composable
private fun rememberPressScale(interactionSource: MutableInteractionSource): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = PrismMotion.press,
        label = "prism-press-scale"
    )
    return scale
}

@Composable
private fun PresetRow(
    preset: Preset,
    media: MediaItem?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val estimate = media?.let { estimateOutputBytes(it, preset.spec) }
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    val shape = PrismShapes.continuous(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        preset.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (preset.id.startsWith("custom_")) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                "我的",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    preset.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    buildString {
                        append(preset.spec.format.label)
                        if (estimate != null) append(" · 约 ${formatBytes(estimate)}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(8.dp))
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}
