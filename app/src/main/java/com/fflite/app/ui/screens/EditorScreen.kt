package com.fflite.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fflite.app.domain.AudioCodecKind
import com.fflite.app.domain.CommandBuilder
import com.fflite.app.domain.EncodeSpec
import com.fflite.app.domain.MediaItem
import com.fflite.app.domain.OutputFormat
import com.fflite.app.domain.OutputKind
import com.fflite.app.domain.VideoCodecKind
import com.fflite.app.domain.buildOutputFileName
import com.fflite.app.domain.estimateOutputBytes
import com.fflite.app.domain.normalized
import com.fflite.app.ui.components.MediaSummaryCard
import com.fflite.app.ui.components.SelectChips
import com.fflite.app.ui.components.formatBytes
import com.fflite.app.ui.components.formatDuration
import com.fflite.app.ui.theme.LocalPrismScheme
import com.fflite.app.ui.theme.prism.PrismCard
import com.fflite.app.ui.theme.prism.PrismGlassSurface
import com.fflite.app.ui.theme.prism.PrismMotion
import com.fflite.app.ui.theme.prism.PrismShapes
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    media: MediaItem?,
    mediaCount: Int = if (media == null) 0 else 1,
    minDurationMs: Long? = media?.durationMs,
    presetName: String,
    spec: EncodeSpec,
    fileNameTemplate: String,
    outputTreeUri: String?,
    settingsHardware: Boolean,
    advancedDefault: Boolean = false,
    onBack: () -> Unit,
    onChange: (EncodeSpec) -> Unit,
    onStart: () -> Unit,
    onSavePreset: (String) -> Unit
) {
    var showCommand by rememberSaveable { mutableStateOf(false) }
    var showSave by rememberSaveable { mutableStateOf(false) }
    var saveName by remember { mutableStateOf(presetName) }
    var advanced by rememberSaveable { mutableStateOf(advancedDefault) }
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val prism = LocalPrismScheme.current
    val effectiveSpec = spec.copy(hardwareAccel = spec.hardwareAccel && settingsHardware).normalized()
    val command = runCatching {
        CommandBuilder.display(CommandBuilder.previewArgs(effectiveSpec))
    }.getOrElse { "无法生成命令：${it.message}" }
    val outputName = media?.let {
        buildOutputFileName(fileNameTemplate, it.name, presetName, spec.format.ext)
    } ?: "output.${spec.format.ext}"
    val estimate = media?.let { estimateOutputBytes(it, spec) }
    val startMs = spec.trimStartMs ?: 0L
    val endMs = spec.trimEndMs
    val trimValid = endMs == null || (endMs > startMs && (minDurationMs == null || minDurationMs <= 0 || endMs <= minDurationMs))
    val isBatch = mediaCount > 1

    // 按压反馈（PrismMotion.press）
    val backInteraction = remember { MutableInteractionSource() }
    val backScale = rememberPressScale(backInteraction)
    val savePresetInteraction = remember { MutableInteractionSource() }
    val savePresetScale = rememberPressScale(savePresetInteraction)
    val startInteraction = remember { MutableInteractionSource() }
    val startScale = rememberPressScale(startInteraction)
    val commandInteraction = remember { MutableInteractionSource() }
    val commandScale = rememberPressScale(commandInteraction)
    val copyInteraction = remember { MutableInteractionSource() }
    val copyScale = rememberPressScale(copyInteraction)
    val closeSheetInteraction = remember { MutableInteractionSource() }
    val closeSheetScale = rememberPressScale(closeSheetInteraction)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(if (isBatch) "批量调整参数" else "调整参数", fontWeight = FontWeight.Bold) },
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
                actions = {
                    TextButton(
                        onClick = {
                            saveName = presetName
                            showSave = true
                        },
                        interactionSource = savePresetInteraction,
                        modifier = Modifier.graphicsLayer {
                            scaleX = savePresetScale
                            scaleY = savePresetScale
                        }
                    ) { Text("存为预设") }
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
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isBatch) {
                                "预计总输出约 ${estimate?.let { formatBytes(it * mediaCount) } ?: "未知大小"} · $mediaCount 个文件"
                            } else {
                                "预计输出 ${estimate?.let { formatBytes(it) } ?: "未知大小"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (outputTreeUri.isNullOrBlank()) "应用专属目录" else "已选输出目录",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (outputTreeUri.isNullOrBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                prism.success
                            }
                        )
                    }
                    if (!trimValid) {
                        Text(
                            "裁剪结束时间需要大于开始时间，且不超过源时长",
                            style = MaterialTheme.typography.labelSmall,
                            color = prism.destructive
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onStart,
                        enabled = media != null && mediaCount > 0 && trimValid,
                        interactionSource = startInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .graphicsLayer {
                                scaleX = startScale
                                scaleY = startScale
                            },
                        shape = PrismShapes.continuous(20.dp)
                    ) {
                        Text(
                            if (isBatch) "加入队列（$mediaCount 个）" else "开始处理",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (media != null) {
                item { MediaSummaryCard(media) }
            }
            item {
                SettingsCard(title = "输出格式") {
                    val formats = OutputFormat.entries
                    SelectChips(
                        options = formats.map { it.label to (it == spec.format) },
                        onClick = { index ->
                            onChange(spec.copy(format = formats[index]).normalized())
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "文件名：$outputName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (spec.format.kind == OutputKind.VIDEO) {
                item {
                    SettingsCard(title = "视频编码") {
                        if (spec.format == OutputFormat.WEBM) {
                            Text(
                                "WebM 固定使用 VP9 视频编码 + Opus 音频编码。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val codecs = listOf(
                                VideoCodecKind.H264,
                                VideoCodecKind.HEVC,
                                VideoCodecKind.VP9,
                                VideoCodecKind.COPY
                            )
                            SelectChips(
                                options = codecs.map { it.label to (it == spec.videoCodec) },
                                onClick = { index ->
                                    onChange(spec.copy(videoCodec = codecs[index]).normalized())
                                }
                            )
                        }
                        if (spec.videoCodec != VideoCodecKind.COPY) {
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("画质", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "数值越高，画面越清晰，文件越大",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${spec.quality}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = spec.quality.toFloat(),
                                onValueChange = { onChange(spec.copy(quality = it.toInt().coerceIn(0, 100))) },
                                valueRange = 0f..100f,
                                steps = 19
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("分辨率", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(8.dp))
                            SelectChips(
                                options = listOf(
                                    "原始" to (spec.resolution == null),
                                    "2160p" to (spec.resolution == 2160),
                                    "1440p" to (spec.resolution == 1440),
                                    "1080p" to (spec.resolution == 1080),
                                    "720p" to (spec.resolution == 720),
                                    "480p" to (spec.resolution == 480)
                                ),
                                onClick = { index ->
                                    val value = listOf<Int?>(null, 2160, 1440, 1080, 720, 480)[index]
                                    onChange(spec.copy(resolution = value))
                                }
                            )
                            Spacer(Modifier.height(14.dp))
                            Text("帧率", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(8.dp))
                            SelectChips(
                                options = listOf(
                                    "自动" to (spec.frameRate == null),
                                    "60 fps" to (spec.frameRate == 60),
                                    "30 fps" to (spec.frameRate == 30),
                                    "24 fps" to (spec.frameRate == 24)
                                ),
                                onClick = { index ->
                                    val value = listOf<Int?>(null, 60, 30, 24)[index]
                                    onChange(spec.copy(frameRate = value))
                                }
                            )
                            if (spec.videoCodec == VideoCodecKind.H264 || spec.videoCodec == VideoCodecKind.HEVC) {
                                Spacer(Modifier.height(14.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("硬件编码", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            if (settingsHardware) "使用 MediaCodec，速度更快，兼容性因设备而异"
                                            else "设置中已关闭硬件加速，将使用软件编码",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = spec.hardwareAccel && settingsHardware,
                                        enabled = settingsHardware,
                                        onCheckedChange = { onChange(spec.copy(hardwareAccel = it)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (spec.format.kind == OutputKind.GIF) {
                item {
                    SettingsCard(title = "GIF 动图") {
                        Text("帧率", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        val fpsOptions = listOf(10, 12, 15, 20, 25)
                        SelectChips(
                            options = fpsOptions.map { "$it fps" to (spec.gifFps == it) },
                            onClick = { index ->
                                onChange(spec.copy(gifFps = fpsOptions[index]))
                            }
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("宽度", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        val widthOptions = listOf(480, 720, 1080)
                        SelectChips(
                            options = widthOptions.map { "${it}px" to (spec.gifWidth == it) },
                            onClick = { index ->
                                onChange(spec.copy(gifWidth = widthOptions[index]))
                            }
                        )
                    }
                }
            }
            if (spec.format.kind == OutputKind.VIDEO || spec.format.kind == OutputKind.AUDIO) {
                item {
                    SettingsCard(title = "音频") {
                        if (spec.format.kind == OutputKind.VIDEO && spec.format != OutputFormat.WEBM) {
                            val audioOptions = when (spec.format) {
                                OutputFormat.MP4 -> listOf(
                                    AudioCodecKind.AAC, AudioCodecKind.MP3, AudioCodecKind.COPY, AudioCodecKind.NONE
                                )
                                OutputFormat.MKV -> listOf(
                                    AudioCodecKind.AAC, AudioCodecKind.MP3, AudioCodecKind.OPUS,
                                    AudioCodecKind.FLAC, AudioCodecKind.COPY, AudioCodecKind.NONE
                                )
                                else -> listOf(AudioCodecKind.AAC, AudioCodecKind.NONE)
                            }
                            SelectChips(
                                options = audioOptions.map { it.label to (it == spec.audioCodec) },
                                onClick = { index ->
                                    onChange(spec.copy(audioCodec = audioOptions[index]).normalized())
                                }
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                        if (spec.format.kind == OutputKind.VIDEO && spec.format == OutputFormat.WEBM) {
                            Text(
                                "音频固定为 Opus",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                        if (spec.audioCodec != AudioCodecKind.NONE && spec.audioCodec != AudioCodecKind.COPY &&
                            spec.audioCodec != AudioCodecKind.FLAC
                        ) {
                            Text("音频码率", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(8.dp))
                            val bitrates = listOf(64, 96, 128, 192, 256, 320)
                            SelectChips(
                                options = bitrates.map { "${it}k" to (spec.audioBitrateKbps == it) },
                                onClick = { index ->
                                    onChange(spec.copy(audioBitrateKbps = bitrates[index]))
                                }
                            )
                        }
                        if (spec.audioCodec == AudioCodecKind.COPY) {
                            Text(
                                "音频将直接复制，不重新编码。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                SettingsCard(title = "裁剪时间（可选）") {
                    val durationText = media?.let { formatDuration(it.durationMs) } ?: "--:--"
                    TrimFields(
                        key = presetName,
                        startMs = spec.trimStartMs,
                        endMs = spec.trimEndMs,
                        durationMs = media?.durationMs ?: 0L,
                        onChange = { start, end ->
                            onChange(
                                spec.copy(
                                    trimStartMs = start,
                                    trimEndMs = end
                                )
                            )
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "源时长 $durationText · 留空表示从头 / 到尾",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                SettingsCard(title = "FFmpeg 命令预览") {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Outlined.Terminal,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            command,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            ),
                            maxLines = 3,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { showCommand = true },
                        interactionSource = commandInteraction,
                        modifier = Modifier.graphicsLayer {
                            scaleX = commandScale
                            scaleY = commandScale
                        }
                    ) {
                        Text("查看完整命令")
                    }
                }
            }
            item {
                SettingsCard(title = "高级") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("附加 FFmpeg 参数", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "按空格分隔，直接追加到命令末尾",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = advanced,
                            onCheckedChange = { advanced = it }
                        )
                    }
                    if (advanced) {
                        var extraText by remember(advanced, spec.format) {
                            mutableStateOf(spec.extraArgs.joinToString(" "))
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = extraText,
                            onValueChange = { text ->
                                extraText = text
                                onChange(
                                    spec.copy(
                                        extraArgs = text.trim()
                                            .split(Regex("\\s+"))
                                            .filter { it.isNotBlank() }
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("例如 -metadata title=FFLite") },
                            singleLine = true,
                            shape = PrismShapes.continuous(12.dp)
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    if (showCommand) {
        ModalBottomSheet(
            onDismissRequest = { showCommand = false },
            sheetState = sheetState
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("FFmpeg 命令", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(command))
                            showCommand = false
                        },
                        interactionSource = copyInteraction,
                        modifier = Modifier.graphicsLayer {
                            scaleX = copyScale
                            scaleY = copyScale
                        }
                    ) {
                        Icon(Icons.Outlined.ContentCopy, "复制命令")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = PrismShapes.continuous(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        command,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { showCommand = false },
                    interactionSource = closeSheetInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = closeSheetScale
                            scaleY = closeSheetScale
                        },
                    shape = PrismShapes.continuous(18.dp)
                ) { Text("关闭") }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showSave) {
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text("保存为预设") },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    label = { Text("预设名称") },
                    singleLine = true,
                    shape = PrismShapes.continuous(12.dp)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSavePreset(saveName)
                        showSave = false
                    },
                    enabled = saveName.isNotBlank()
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSave = false }) { Text("取消") }
            }
        )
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
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        PrismCard(
            modifier = Modifier.fillMaxWidth(),
            shape = PrismShapes.continuous(22.dp),
            contentPadding = 16.dp
        ) {
            content()
        }
    }
}

@Composable
private fun TrimFields(
    key: String,
    startMs: Long?,
    endMs: Long?,
    durationMs: Long,
    onChange: (Long?, Long?) -> Unit
) {
    var startText by remember(key) { mutableStateOf(startMs?.let { formatSeconds(it) } ?: "") }
    var endText by remember(key) { mutableStateOf(endMs?.let { formatSeconds(it) } ?: "") }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = startText,
            onValueChange = { text ->
                startText = text
                val parsed = parseSeconds(text)
                onChange(parsed?.let { (it * 1000).toLong() }, endMs)
            },
            label = { Text("开始（秒）") },
            placeholder = { Text("0") },
            modifier = Modifier.weight(1f),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = PrismShapes.continuous(12.dp)
        )
        OutlinedTextField(
            value = endText,
            onValueChange = { text ->
                endText = text
                val parsed = parseSeconds(text)
                onChange(startMs, parsed?.let { (it * 1000).toLong() })
            },
            label = { Text("结束（秒）") },
            placeholder = { if (durationMs > 0) Text(formatSeconds(durationMs)) else Text("结尾") },
            modifier = Modifier.weight(1f),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = PrismShapes.continuous(12.dp)
        )
    }
}

private fun formatSeconds(ms: Long): String =
    String.format(Locale.US, "%.2f", ms / 1000.0)

private fun parseSeconds(text: String): Double? =
    text.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it >= 0 }
