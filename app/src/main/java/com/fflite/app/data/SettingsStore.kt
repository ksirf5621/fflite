package com.fflite.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fflite.app.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ffLiteDataStore by preferencesDataStore(name = "fflite_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fileNameTemplate: String = "{name}_{preset}",
    val outputTreeUri: String? = null,
    val hardwareAccel: Boolean = true,
    val advancedVisible: Boolean = false
)

class SettingsStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val templateKey = stringPreferencesKey("file_name_template")
    private val outputTreeKey = stringPreferencesKey("output_tree_uri")
    private val hardwareKey = booleanPreferencesKey("hardware_accel")
    private val advancedKey = booleanPreferencesKey("advanced_visible")

    val flow: Flow<AppSettings> = context.ffLiteDataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[themeKey] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            fileNameTemplate = prefs[templateKey] ?: "{name}_{preset}",
            outputTreeUri = prefs[outputTreeKey]?.takeIf { it.isNotBlank() },
            hardwareAccel = prefs[hardwareKey] ?: true,
            advancedVisible = prefs[advancedKey] ?: false
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.ffLiteDataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setFileNameTemplate(template: String) {
        context.ffLiteDataStore.edit {
            it[templateKey] = template.trim().ifBlank { "{name}_{preset}" }
        }
    }

    suspend fun setOutputTree(uri: String?) {
        context.ffLiteDataStore.edit {
            if (uri.isNullOrBlank()) it.remove(outputTreeKey) else it[outputTreeKey] = uri
        }
    }

    suspend fun setHardwareAccel(enabled: Boolean) {
        context.ffLiteDataStore.edit { it[hardwareKey] = enabled }
    }

    suspend fun setAdvancedVisible(visible: Boolean) {
        context.ffLiteDataStore.edit { it[advancedKey] = visible }
    }
}
