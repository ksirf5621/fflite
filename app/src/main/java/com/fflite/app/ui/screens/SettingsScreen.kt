package com.fflite.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.fflite.app.BuildConfig
import com.fflite.app.domain.ColorStyle
import com.fflite.app.domain.ThemeMode
import com.fflite.app.domain.buildOutputFileName
import com.fflite.app.ui.MainUiState
import com.fflite.app.ui.MainViewModel
import com.fflite.app.ui.components.FFLiteBottomBar
import com.fflite.app.ui.components.SelectChips
import com.fflite.app.ui.theme.LocalPrismScheme
import com.fflite.app.ui.theme.prism.PrismCard
import com.fflite.app.ui.theme.prism.PrismMotion
import com.fflite.app.ui.theme.prism.PrismShapes
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onTheme: (ThemeMode) -> Unit,
    onColorStyle: (ColorStyle) -> Unit,
    onSeedColor: (Int) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onFileNameTemplate: (String) -> Unit,
    onHardwareAccel: (Boolean) -> Unit,
    onAdvancedVisible: (Boolean) -> Unit,
    onOutputTree: (Uri?) -> Unit,
    onClearHistory: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val settings = uiState.settings
    val activeCount = uiState.tasks.count { it.status.isActive }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var template by remember { mutableStateOf(settings.fileNameTemplate) }
    val treePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            // 在 ViewModel 中保存并持久化读写授权
            onOutputTree(uri)
        }
    }
    val notificationGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    var notifGranted by remember { mutableStateOf(notificationGranted) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }
    val powerManager = context.getSystemService(PowerManager::class.java)
    var ignoringBattery by remember {
        mutableStateOf(runCatching { powerManager.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false))
    }
    LifecycleResumeEffect(Unit) {
        ignoringBattery = runCatching {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
        onPauseOrDispose { }
    }
    val batteryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        ignoringBattery = runCatching {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
    }
    val ffmpegVersion = remember {
        runCatching { FFmpegKitConfig.getFFmpegVersion() }.getOrElse { "未知" }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("设置", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        bottomBar = {
            FFLiteBottomBar(
                currentRoute = MainViewModel.ROUTE_SETTINGS,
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SettingSection("外观") {
                    val modes = ThemeMode.entries
                    SelectChips(
                        options = modes.map { it.label to (it == settings.themeMode) },
                        onClick = { index -> onTheme(modes[index]) }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "配色风格决定色板的性格，种子色决定色相；关闭动态取色后即可完全自定义。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                SettingSection("配色") {
                    Text("风格", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    val styles = ColorStyle.entries
                    SelectChips(
                        options = styles.map { it.label to (it == settings.colorStyle) },
                        onClick = { index -> onColorStyle(styles[index]) }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        settings.colorStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("种子色", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    SeedColorRow(current = settings.seedColor, onSelect = onSeedColor)
                    Spacer(Modifier.height(12.dp))
                    Text("自定义色值", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    var hexInput by remember(settings.seedColor) {
                        mutableStateOf(
                            String.format(Locale.US, "#%06X", settings.seedColor and 0xFFFFFF)
                        )
                    }
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { text -> hexInput = text },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("十六进制色值，例如 0E9F6E") },
                        singleLine = true,
                        shape = PrismShapes.continuous(12.dp),
                        trailingIcon = {
                            TextButton(onClick = {
                                parseHexColor(hexInput)?.let(onSeedColor)
                            }) { Text("应用") }
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                    SwitchRow(
                        title = "Material You 动态取色",
                        subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                            "跟随系统壁纸取色；关闭后使用上面的风格与种子色"
                        else "当前系统版本不支持动态取色，将始终使用 FFLite 配色",
                        checked = settings.dynamicColor &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                        onCheckedChange = onDynamicColor
                    )
                }
            }
            item {
                SettingSection("输出") {
                    OutlinedTextField(
                        value = template,
                        onValueChange = { text ->
                            template = text
                            onFileNameTemplate(text)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("文件名模板") },
                        supportingText = {
                            Text("可用占位符：{name} 源文件名，{preset} 预设名")
                        },
                        singleLine = true,
                        shape = PrismShapes.continuous(12.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "示例：${buildOutputFileName(template, "旅行视频.mp4", "社交分享", "mp4")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("输出目录", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (settings.outputTreeUri.isNullOrBlank())
                            "应用专属目录 · Android/data/${context.packageName}/files/Movies/FFLite（无需额外权限）"
                        else "已选择自定义目录 · 任务输出将写入该目录",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val dirInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = {
                                treePicker.launch(settings.outputTreeUri?.let { Uri.parse(it) })
                            },
                            modifier = Modifier.prismPressScale(dirInteraction, 0.96f),
                            interactionSource = dirInteraction,
                            shape = MaterialTheme.shapes.medium
                        ) { Text("选择输出目录") }
                        if (!settings.outputTreeUri.isNullOrBlank()) {
                            TextButton(onClick = { onOutputTree(null) }) { Text("恢复默认") }
                        }
                    }
                }
            }
            item {
                SettingSection("处理") {
                    SwitchRow(
                        title = "硬件编码",
                        subtitle = "H.264 / H.265 使用 MediaCodec 硬件编码，失败时可在参数页切回软件编码",
                        checked = settings.hardwareAccel,
                        onCheckedChange = onHardwareAccel
                    )
                    Spacer(Modifier.height(10.dp))
                    SwitchRow(
                        title = "默认展开 FFmpeg 附加参数",
                        subtitle = "在参数页显示“高级”附加参数开关",
                        checked = settings.advancedVisible,
                        onCheckedChange = onAdvancedVisible
                    )
                }
            }
            item {
                SettingSection("通知与后台") {
                    Text("通知权限", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (notifGranted) "已允许，处理进度和完成结果会显示在通知栏。"
                        else "未允许，可能看不到处理进度通知。",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (notifGranted) MaterialTheme.colorScheme.onSurfaceVariant
                        else LocalPrismScheme.current.warning
                    )
                    if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(Modifier.height(8.dp))
                        val notifInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.prismPressScale(notifInteraction, 0.96f),
                            interactionSource = notifInteraction,
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LocalPrismScheme.current.warning,
                                contentColor = LocalPrismScheme.current.onWarning
                            )
                        ) { Text("允许通知") }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("后台运行", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (ignoringBattery) "已忽略电池优化，长任务更不容易被系统回收。"
                        else "系统可能回收长时间后台任务，建议允许忽略电池优化。",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ignoringBattery) MaterialTheme.colorScheme.onSurfaceVariant
                        else LocalPrismScheme.current.warning
                    )
                    Spacer(Modifier.height(8.dp))
                    if (!ignoringBattery) {
                        val batteryInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = {
                                val request = Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                val result = runCatching { batteryLauncher.launch(request) }
                                if (result.isFailure) {
                                    runCatching {
                                        batteryLauncher.launch(
                                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.prismPressScale(batteryInteraction, 0.96f),
                            interactionSource = batteryInteraction,
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = LocalPrismScheme.current.warning
                            ),
                            border = BorderStroke(1.dp, LocalPrismScheme.current.warning)
                        ) { Text("允许后台运行") }
                    }
                }
            }
            item {
                SettingSection("历史") {
                    Text(
                        "已完成、失败、取消和中断的任务记录可以在这里清空，输出文件不会被删除。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    val clearInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.prismPressScale(clearInteraction, 0.96f),
                        interactionSource = clearInteraction,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = LocalPrismScheme.current.destructive
                        ),
                        border = BorderStroke(1.dp, LocalPrismScheme.current.destructive)
                    ) { Text("清空历史记录") }
                }
            }
            item {
                SettingSection("关于") {
                    Text("FFLite ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "轻量、本地、设备优先的 FFmpeg 图形界面。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "FFmpegKit 8.1.9 · FFmpeg $ffmpegVersion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "内置 LGPL 组件构建（不含 x264/x265 等 GPL 组件）；处理全部在本机完成，不上传文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空历史记录？") },
            text = { Text("会删除所有已结束任务的记录，已输出的文件不会被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearHistory()
                }) {
                    Text(
                        "清空",
                        color = LocalPrismScheme.current.destructive
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SettingSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        PrismCard(
            modifier = Modifier.fillMaxWidth(),
            shape = PrismShapes.continuous(20.dp),
            contentPadding = 16.dp
        ) {
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** 预设种子色板：挑一个色相，其余由 HCT 算法生成完整色板。 */
private val SeedPresets = listOf(
    0xFF0E9F6E.toInt() to "品牌绿",
    0xFF2F6FED.toInt() to "晴空蓝",
    0xFF7C4DFF.toInt() to "暮光紫",
    0xFFE5484D.toInt() to "赤霞红",
    0xFFFF8A3D.toInt() to "琥珀橙",
    0xFF12A594.toInt() to "松石青",
    0xFFE93D82.toInt() to "桃夭粉",
    0xFF5B6B7C.toInt() to "石墨灰"
)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SeedColorRow(current: Int, onSelect: (Int) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SeedPresets.forEach { (argb, name) ->
            val selected = argb == current
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .prismPressScale(interactionSource)
                    .clip(PrismShapes.continuous(14.dp))
                    .background(Color(argb))
                    .then(
                        if (selected) {
                            Modifier.border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Modifier.border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(argb) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = name,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Prism 按压反馈：按下时轻微缩小，松手后用 [PrismMotion.press] 弹回。
 *
 * 与涟漪不同，缩放反馈更贴近「液态玻璃」的观感：色块被按下去时会先塌陷一点。
 */
@Composable
private fun Modifier.prismPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f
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

/** 解析 `#RRGGBB` / `RRGGBB` 形式的色值为不透明 ARGB。 */
private fun parseHexColor(text: String): Int? {
    val cleaned = text.trim().removePrefix("#")
    if (cleaned.length != 6) return null
    val value = cleaned.toLongOrNull(16) ?: return null
    return (0xFF000000L or value).toInt()
}
