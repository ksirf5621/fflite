package com.fflite.app

import android.app.Application
import com.fflite.app.data.PresetRepository
import com.fflite.app.data.SettingsStore
import com.fflite.app.data.TaskRepository
import com.fflite.app.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val database = AppDatabase.get(application)
    val taskRepository = TaskRepository(database.taskDao())
    val presetRepository = PresetRepository(database.presetDao())
    val settingsStore = SettingsStore(application)
}

class FFLiteApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch { container.taskRepository.markInterrupted() }
    }
}
