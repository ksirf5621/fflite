package com.fflite.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.fflite.app.data.db.TaskEntity
import com.fflite.app.service.ProcessingService
import com.fflite.app.ui.MainUiState
import com.fflite.app.ui.MainViewModel
import com.fflite.app.ui.OutputActions
import com.fflite.app.ui.UiEvent
import com.fflite.app.ui.components.LogSheet
import com.fflite.app.ui.screens.EditorScreen
import com.fflite.app.ui.screens.HomeScreen
import com.fflite.app.ui.screens.PickerScreen
import com.fflite.app.ui.screens.PresetsScreen
import com.fflite.app.ui.screens.QueueScreen
import com.fflite.app.ui.screens.RunningScreen
import com.fflite.app.ui.screens.SettingsScreen
import com.fflite.app.ui.theme.FFLiteTheme
import com.fflite.app.ui.theme.prism.PrismAurora
import com.fflite.app.ui.theme.prism.PrismMotion
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingTaskId = mutableStateOf<String?>(null)
    private val vm: MainViewModel by viewModels()
    private var queuedTasksResumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractTaskId(intent)
        setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            FFLiteTheme(
                themeMode = state.settings.themeMode,
                colorStyle = state.settings.colorStyle,
                seedColor = state.settings.seedColor,
                dynamicColor = state.settings.dynamicColor
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(Modifier.fillMaxSize()) {
                        // Prism 极光背景：给玻璃面板提供可透视的内容。
                        PrismAurora(Modifier.fillMaxSize())
                        FFLiteRoot(
                            vm = vm,
                            state = state,
                            pendingTaskId = pendingTaskId.value,
                            onTaskOpened = { pendingTaskId.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!queuedTasksResumed) {
            queuedTasksResumed = true
            vm.resumeQueuedTasks()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractTaskId(intent)
    }

    private fun extractTaskId(intent: Intent?) {
        val id = intent?.getStringExtra(ProcessingService.EXTRA_TASK_ID)
        if (!id.isNullOrBlank()) pendingTaskId.value = id
    }
}

@Composable
private fun FFLiteRoot(
    vm: MainViewModel,
    state: MainUiState,
    pendingTaskId: String?,
    onTaskOpened: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var logTaskId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is UiEvent.Navigate -> {
                    navController.navigate(event.route) {
                        launchSingleTop = true
                    }
                }
                is UiEvent.Message -> {
                    scope.launch { snackbarHostState.showSnackbar(event.text) }
                }
            }
        }
    }
    LaunchedEffect(pendingTaskId) {
        if (pendingTaskId != null) {
            vm.openTask(pendingTaskId)
            navController.navigate(MainViewModel.ROUTE_RUNNING) {
                launchSingleTop = true
            }
            onTaskOpened()
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = MainViewModel.ROUTE_HOME,
            enterTransition = { fadeIn(PrismMotion.fadeSlow) },
            exitTransition = { fadeOut(PrismMotion.fade) },
            popEnterTransition = { fadeIn(PrismMotion.fadeSlow) },
            popExitTransition = { fadeOut(PrismMotion.fade) },
        ) {
            composable(MainViewModel.ROUTE_HOME) {
                HomeScreen(
                    uiState = state,
                    onMediaPicked = vm::onMediaPicked,
                    onOpenTask = vm::openTask,
                    onCancel = vm::cancelTask,
                    onRetry = vm::retryTask,
                    onShare = { task ->
                        if (!OutputActions.share(context, task)) {
                            scope.launch { snackbarHostState.showSnackbar("无法分享：输出文件不存在") }
                        }
                    },
                    onDelete = vm::deleteTask,
                    onLog = { task -> logTaskId = task.id },
                    onNavigate = { route -> navigateBottom(navController, route) }
                )
                val logTask = state.tasks.firstOrNull { it.id == logTaskId }
                if (logTask != null) {
                    LogSheet(
                        title = logTask.inputName,
                        logText = logTask.logText,
                        onDismiss = { logTaskId = null }
                    )
                }
            }
            composable(MainViewModel.ROUTE_QUEUE) {
                QueueScreen(
                    uiState = state,
                    onOpenTask = vm::openTask,
                    onCancel = vm::cancelTask,
                    onCancelGroup = vm::cancelGroup,
                    onRetry = vm::retryTask,
                    onShare = { task ->
                        if (!OutputActions.share(context, task)) {
                            scope.launch { snackbarHostState.showSnackbar("无法分享：输出文件不存在") }
                        }
                    },
                    onDelete = vm::deleteTask,
                    onClearHistory = vm::clearHistory,
                    onNavigate = { route -> navigateBottom(navController, route) }
                )
            }
            composable(MainViewModel.ROUTE_PRESETS) {
                PresetsScreen(
                    uiState = state,
                    onDeleteCustom = vm::deleteCustomPreset,
                    onNavigate = { route -> navigateBottom(navController, route) }
                )
            }
            composable(MainViewModel.ROUTE_SETTINGS) {
                SettingsScreen(
                    uiState = state,
                    onTheme = vm::setTheme,
                    onColorStyle = vm::setColorStyle,
                    onSeedColor = vm::setSeedColor,
                    onDynamicColor = vm::setDynamicColor,
                    onFileNameTemplate = vm::setFileNameTemplate,
                    onHardwareAccel = vm::setHardwareAccel,
                    onAdvancedVisible = vm::setAdvancedVisible,
                    onOutputTree = vm::setOutputTree,
                    onClearHistory = vm::clearHistory,
                    onNavigate = { route -> navigateBottom(navController, route) }
                )
            }
            composable(MainViewModel.ROUTE_PICKER) {
                PickerScreen(
                    media = state.draft.media,
                    mediaCount = state.draft.mediaItems.size,
                    presets = state.allPresets,
                    selectedPresetId = state.draft.presetId,
                    onBack = { navController.popBackStack() },
                    onSelectPreset = vm::choosePreset,
                    onCustom = vm::chooseCustomSpec,
                    onNext = {
                        navController.navigate(MainViewModel.ROUTE_EDITOR) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(MainViewModel.ROUTE_EDITOR) {
                EditorScreen(
                    media = state.draft.media,
                    mediaCount = state.draft.mediaItems.size,
                    minDurationMs = state.draft.mediaItems
                        .map { it.durationMs }
                        .filter { it > 0 }
                        .minOrNull(),
                    presetName = state.draft.presetName,
                    spec = state.draft.spec,
                    fileNameTemplate = state.settings.fileNameTemplate,
                    outputTreeUri = state.settings.outputTreeUri,
                    settingsHardware = state.settings.hardwareAccel,
                    advancedDefault = state.settings.advancedVisible,
                    onBack = { navController.popBackStack() },
                    onChange = vm::updateSpec,
                    onStart = vm::startTask,
                    onSavePreset = vm::saveCustomPreset
                )
            }
            composable(MainViewModel.ROUTE_RUNNING) {
                val task = state.tasks.firstOrNull { it.id == state.selectedTaskId }
                RunningScreen(
                    task = task,
                    onBack = { navController.popBackStack() },
                    onCancel = vm::cancelTask,
                    onRetry = vm::retryTask,
                    onOpen = { taskItem ->
                        if (!OutputActions.open(context, taskItem)) {
                            scope.launch { snackbarHostState.showSnackbar("无法打开：输出文件不存在") }
                        }
                    },
                    onShare = { taskItem ->
                        if (!OutputActions.share(context, taskItem)) {
                            scope.launch { snackbarHostState.showSnackbar("无法分享：输出文件不存在") }
                        }
                    }
                )
            }
        }
        NotificationPermissionPrompt()
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

private fun navigateBottom(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(MainViewModel.ROUTE_HOME) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun NotificationPermissionPrompt() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("fflite_permissions", android.content.Context.MODE_PRIVATE)
    }
    var show by rememberSaveable {
        mutableStateOf(
            !prefs.getBoolean("notification_asked", false) &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { show = false }

    if (show) {
        AlertDialog(
            onDismissRequest = {
                prefs.edit().putBoolean("notification_asked", true).apply()
                show = false
            },
            title = { Text("允许处理通知？") },
            text = { Text("FFLite 在后台处理视频时需要通知来显示进度，处理完成后也会在这里提醒你。") },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit().putBoolean("notification_asked", true).apply()
                    show = false
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("允许") }
            },
            dismissButton = {
                TextButton(onClick = {
                    prefs.edit().putBoolean("notification_asked", true).apply()
                    show = false
                }) { Text("暂不") }
            }
        )
    }
}
