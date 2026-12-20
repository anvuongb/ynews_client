package com.ynews.client.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.ynews.client.data.preferences.AppearanceSettings
import com.ynews.client.data.preferences.ThemeMode

val LocalContentTypography = staticCompositionLocalOf {
    createContentTypography(AppearanceSettings.DEFAULT_FONT_SCALE)
}

val LocalYNewsExtraColors = staticCompositionLocalOf {
    LightExtraColors
}

fun resolveIsDark(themeMode: ThemeMode, systemDark: Boolean): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.AMOLED -> true
}

@Composable
fun YNewsTheme(
    settings: AppearanceSettings,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) YNewsDarkColorScheme else YNewsLightColorScheme
        ThemeMode.LIGHT -> YNewsLightColorScheme
        ThemeMode.DARK -> YNewsDarkColorScheme
        ThemeMode.AMOLED -> YNewsAmoledColorScheme
    }
    val extraColors = when (settings.themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) DarkExtraColors else LightExtraColors
        ThemeMode.LIGHT -> LightExtraColors
        ThemeMode.DARK -> DarkExtraColors
        ThemeMode.AMOLED -> AmoledExtraColors
    }
    val contentTypography = remember(settings.fontScale) {
        createContentTypography(settings.fontScale)
    }

    CompositionLocalProvider(
        LocalContentTypography provides contentTypography,
        LocalYNewsExtraColors provides extraColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
