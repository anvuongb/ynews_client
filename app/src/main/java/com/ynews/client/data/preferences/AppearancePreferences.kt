package com.ynews.client.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import kotlin.math.roundToInt

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontScale: Float = DEFAULT_FONT_SCALE,
) {
    companion object {
        const val MIN_FONT_SCALE = 0.80f
        const val MAX_FONT_SCALE = 1.60f
        const val DEFAULT_FONT_SCALE = 1.00f
        const val FONT_SCALE_STEP = 0.05f

        fun normalizeFontScale(scale: Float): Float {
            val clamped = scale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)
            return (clamped * 20f).roundToInt() / 20f
        }
    }
}

val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ynews_appearance",
)

class AppearancePreferences(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SCALE = floatPreferencesKey("font_scale")
    }

    val settings: Flow<AppearanceSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val modeName = prefs[Keys.THEME_MODE]
            val themeMode = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.SYSTEM
            val rawScale = prefs[Keys.FONT_SCALE] ?: AppearanceSettings.DEFAULT_FONT_SCALE
            AppearanceSettings(
                themeMode = themeMode,
                fontScale = AppearanceSettings.normalizeFontScale(rawScale),
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setFontScale(scale: Float) {
        val normalized = AppearanceSettings.normalizeFontScale(scale)
        dataStore.edit { prefs ->
            prefs[Keys.FONT_SCALE] = normalized
        }
    }

    suspend fun resetDefaults() {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = ThemeMode.SYSTEM.name
            prefs[Keys.FONT_SCALE] = AppearanceSettings.DEFAULT_FONT_SCALE
        }
    }
}
