package com.fflite.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fflite.app.domain.ColorStyle
import com.fflite.app.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ffLiteDataStore by preferencesDataStore(name = "fflite_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorStyle: ColorStyle = ColorStyle.VIVID,
    val seedColor: Int = DEFAULT_SEED_COLOR,
    val dynamicColor: Boolean = true,
    val fileNameTemplate: String = "{name}_{preset}",
    val outputTreeUri: String? = null,
    val hardwareAccel: Boolean = true,
    val advancedVisible: Boolean = false
) {
    companion object {
        /** 默认种子色：FFLite 品牌绿。 */
        const val DEFAULT_SEED_COLOR: Int = 0xFF0E9F6E.toInt()
    }
}

class SettingsStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val colorStyleKey = stringPreferencesKey("color_style")
    private val seedColorKey = intPreferencesKey("seed_color")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")
    private val templateKey = stringPreferencesKey("file_name_template")
    private val outputTreeKey = stringPreferencesKey("output_tree_uri")
    private val hardwareKey = booleanPreferencesKey("hardware_accel")
    private val advancedKey = booleanPreferencesKey("advanced_visible")

    val flow: Flow<AppSettings> = context.ffLiteDataStore.data.map { prefs ->
        AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[themeKey] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            colorStyle = runCatching {
                ColorStyle.valueOf(prefs[colorStyleKey] ?: ColorStyle.VIVID.name)
            }.getOrDefault(ColorStyle.VIVID),
            seedColor = prefs[seedColorKey] ?: AppSettings.DEFAULT_SEED_COLOR,
            dynamicColor = prefs[dynamicColorKey] ?: true,
            fileNameTemplate = prefs[templateKey] ?: "{name}_{preset}",
            outputTreeUri = prefs[outputTreeKey]?.takeIf { it.isNotBlank() },
            hardwareAccel = prefs[hardwareKey] ?: true,
            advancedVisible = prefs[advancedKey] ?: false
        )
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.ffLiteDataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setColorStyle(style: ColorStyle) {
        context.ffLiteDataStore.edit { it[colorStyleKey] = style.name }
    }

    suspend fun setSeedColor(color: Int) {
        context.ffLiteDataStore.edit { it[seedColorKey] = color }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.ffLiteDataStore.edit { it[dynamicColorKey] = enabled }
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
