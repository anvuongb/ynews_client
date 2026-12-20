package com.ynews.client

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ynews.client.data.preferences.AppearanceSettings
import com.ynews.client.ui.components.AppearanceSheet
import com.ynews.client.ui.navigation.YNewsNavGraph
import com.ynews.client.ui.theme.YNewsTheme
import com.ynews.client.ui.theme.resolveIsDark
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as YNewsApplication).container

        setContent {
            val settings by container.appearancePreferences.settings
                .collectAsStateWithLifecycle(initialValue = AppearanceSettings())
            val systemDark = isSystemInDarkTheme()
            val isDark = resolveIsDark(settings.themeMode, systemDark)
            val scope = rememberCoroutineScope()
            var showAppearanceSheet by rememberSaveable { mutableStateOf(false) }

            DisposableEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                onDispose {}
            }

            YNewsTheme(settings = settings) {
                YNewsNavGraph(
                    container = container,
                    isDarkTheme = isDark,
                    onOpenAppearance = { showAppearanceSheet = true },
                )

                if (showAppearanceSheet) {
                    AppearanceSheet(
                        settings = settings,
                        onThemeModeSelected = { mode ->
                            scope.launch { container.appearancePreferences.setThemeMode(mode) }
                        },
                        onFontScaleChanged = { scale ->
                            scope.launch { container.appearancePreferences.setFontScale(scale) }
                        },
                        onReset = {
                            scope.launch { container.appearancePreferences.resetDefaults() }
                        },
                        onDismiss = { showAppearanceSheet = false },
                    )
                }
            }
        }
    }
}
