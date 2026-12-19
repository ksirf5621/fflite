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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.fflite.app.BuildConfig
import com.fflite.app.domain.ThemeMode
import com.fflite.app.domain.buildOutputFileName
import com.fflite.app.ui.MainUiState
import com.fflite.app.ui.MainViewModel
import com.fflite.app.ui.components.FFLiteBottomBar
import com.fflite.app.ui.components.SelectChips

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onTheme: (ThemeMode) -> Unit,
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("设置", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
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
                        "Android 12 及以上自动使用 Material You 动态取色，低版本使用 FFLite 自有配色。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        shape = RoundedCornerShape(12.dp)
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
                        OutlinedButton(
                            onClick = {
                                treePicker.launch(settings.outputTreeUri?.let { Uri.parse(it) })
                            },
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            shape = MaterialTheme.shapes.medium
                        ) { Text("允许通知") }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("后台运行", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (ignoringBattery) "已忽略电池优化，长任务更不容易被系统回收。"
                        else "系统可能回收长时间后台任务，建议允许忽略电池优化。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    if (!ignoringBattery) {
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
                            shape = MaterialTheme.shapes.medium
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
                    OutlinedButton(
                        onClick = { confirmClear = true },
                        shape = MaterialTheme.shapes.medium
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
                }) { Text("清空") }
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
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(Modifier.padding(16.dp)) { content() }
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
