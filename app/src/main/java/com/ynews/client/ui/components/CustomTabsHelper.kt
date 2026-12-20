package com.ynews.client.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

object CustomTabsHelper {

    fun openUrl(
        context: Context,
        url: String,
        isDarkTheme: Boolean,
        toolbarColorArgb: Int,
    ) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return

        val colorParams = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(toolbarColorArgb)
            .setNavigationBarColor(toolbarColorArgb)
            .build()

        val colorScheme = if (isDarkTheme) {
            CustomTabsIntent.COLOR_SCHEME_DARK
        } else {
            CustomTabsIntent.COLOR_SCHEME_LIGHT
        }

        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setColorScheme(colorScheme)
            .setDefaultColorSchemeParams(colorParams)
            .setShareState(CustomTabsIntent.SHARE_STATE_ON)
            .build()

        try {
            customTabsIntent.launchUrl(context, uri)
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun shareUrl(
        context: Context,
        title: String,
        url: String,
    ) {
        val shareText = if (title.isNotBlank()) "$title\n$url" else url
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(intent, "Share link")
        runCatching { context.startActivity(chooser) }
    }
}
