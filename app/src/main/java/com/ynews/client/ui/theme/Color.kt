package com.ynews.client.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Light palette — HN-inspired warm paper.
private val LightBackground = Color(0xFFF6F6EF)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFECECE3)
private val LightPrimary = Color(0xFFD95300)
private val LightOnPrimary = Color(0xFFFFFFFF)
private val LightPrimaryContainer = Color(0xFFFFE5D4)
private val LightOnPrimaryContainer = Color(0xFF4A1800)
private val LightOnSurface = Color(0xFF1A1A1A)
private val LightOnSurfaceVariant = Color(0xFF5C5C57)
private val LightOutlineVariant = Color(0xFFDFDFD6)

// Dark palette — low-glare slate.
private val DarkBackground = Color(0xFF121316)
private val DarkSurface = Color(0xFF1B1D22)
private val DarkSurfaceVariant = Color(0xFF252830)
private val DarkPrimary = Color(0xFFFF8533)
private val DarkOnPrimary = Color(0xFF2D1100)
private val DarkPrimaryContainer = Color(0xFF4A2107)
private val DarkOnPrimaryContainer = Color(0xFFFFD6BA)
private val DarkOnSurface = Color(0xFFE8E8E6)
private val DarkOnSurfaceVariant = Color(0xFFA0A3AD)
private val DarkOutlineVariant = Color(0xFF2B2E36)

// AMOLED palette — true black OLED background.
private val AmoledBackground = Color(0xFF000000)
private val AmoledSurface = Color(0xFF0C0D10)
private val AmoledSurfaceVariant = Color(0xFF17191F)
private val AmoledOnSurface = Color(0xFFEBEBE8)
private val AmoledOnSurfaceVariant = Color(0xFF9A9DA6)
private val AmoledOutlineVariant = Color(0xFF1E2026)

val YNewsLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightPrimary,
    onSecondary = LightOnPrimary,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightBackground,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = LightOutlineVariant,
    outlineVariant = LightOutlineVariant,
)

val YNewsDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkPrimary,
    onSecondary = DarkOnPrimary,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = DarkOutlineVariant,
    outlineVariant = DarkOutlineVariant,
)

val YNewsAmoledColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkPrimary,
    onSecondary = DarkOnPrimary,
    background = AmoledBackground,
    onBackground = AmoledOnSurface,
    surface = AmoledSurface,
    onSurface = AmoledOnSurface,
    surfaceVariant = AmoledSurfaceVariant,
    onSurfaceVariant = AmoledOnSurfaceVariant,
    surfaceContainerLowest = AmoledBackground,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledSurface,
    surfaceContainerHigh = AmoledSurfaceVariant,
    surfaceContainerHighest = AmoledOutlineVariant,
    outlineVariant = AmoledOutlineVariant,
)

data class YNewsExtraColors(
    val depthRails: List<Color>,
    val codeBackground: Color,
    val opBadgeBackground: Color,
    val opBadgeText: Color,
    val quoteText: Color,
)

val LightExtraColors = YNewsExtraColors(
    depthRails = listOf(
        Color(0xFFD95300),
        Color(0xFF2B6CB0),
        Color(0xFF2F855A),
        Color(0xFF805AD5),
        Color(0xFFB7791F),
        Color(0xFFC53030),
    ),
    codeBackground = Color(0xFFEAEAE1),
    opBadgeBackground = Color(0xFFFFE5D4),
    opBadgeText = Color(0xFFB54100),
    quoteText = Color(0xFF66665F),
)

val DarkExtraColors = YNewsExtraColors(
    depthRails = listOf(
        Color(0xFFFF8533),
        Color(0xFF63B3ED),
        Color(0xFF68D391),
        Color(0xFFB794F4),
        Color(0xFFF6AD55),
        Color(0xFFFC8181),
    ),
    codeBackground = Color(0xFF272B35),
    opBadgeBackground = Color(0xFF4A2107),
    opBadgeText = Color(0xFFFFB27D),
    quoteText = Color(0xFF9EA3AE),
)

val AmoledExtraColors = DarkExtraColors.copy(
    codeBackground = Color(0xFF1B1E26),
)
