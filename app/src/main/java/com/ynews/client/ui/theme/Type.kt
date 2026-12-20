package com.ynews.client.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ynews.client.data.preferences.AppearanceSettings

@Immutable
data class YNewsContentTypography(
    val storyTitle: TextStyle,
    val storyMeta: TextStyle,
    val storyDomain: TextStyle,
    val commentAuthor: TextStyle,
    val commentMeta: TextStyle,
    val commentBody: TextStyle,
    val commentCode: TextStyle,
)

fun createContentTypography(fontScale: Float): YNewsContentTypography {
    val scale = fontScale.coerceIn(
        AppearanceSettings.MIN_FONT_SCALE,
        AppearanceSettings.MAX_FONT_SCALE,
    )
    return YNewsContentTypography(
        storyTitle = TextStyle(
            fontSize = (16f * scale).sp,
            lineHeight = (22f * scale).sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
        ),
        storyMeta = TextStyle(
            fontSize = (12f * scale).sp,
            lineHeight = (16f * scale).sp,
            fontWeight = FontWeight.Normal,
        ),
        storyDomain = TextStyle(
            fontSize = (12f * scale).sp,
            lineHeight = (16f * scale).sp,
            fontWeight = FontWeight.Medium,
        ),
        commentAuthor = TextStyle(
            fontSize = (13f * scale).sp,
            lineHeight = (18f * scale).sp,
            fontWeight = FontWeight.SemiBold,
        ),
        commentMeta = TextStyle(
            fontSize = (12f * scale).sp,
            lineHeight = (16f * scale).sp,
            fontWeight = FontWeight.Normal,
        ),
        commentBody = TextStyle(
            fontSize = (14.5f * scale).sp,
            lineHeight = (21f * scale).sp,
            fontWeight = FontWeight.Normal,
        ),
        commentCode = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = (13f * scale).sp,
            lineHeight = (19f * scale).sp,
            fontWeight = FontWeight.Normal,
        ),
    )
}
