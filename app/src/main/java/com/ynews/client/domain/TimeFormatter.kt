package com.ynews.client.domain

import java.net.URI
import java.util.Locale

object TimeFormatter {

    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_HOUR = 3_600L
    private const val SECONDS_PER_DAY = 86_400L
    private const val SECONDS_PER_MONTH = 2_592_000L // 30 days
    private const val SECONDS_PER_YEAR = 31_536_000L // 365 days

    fun formatRelativeTime(
        epochSeconds: Long,
        nowSeconds: Long = System.currentTimeMillis() / 1_000L,
    ): String {
        if (epochSeconds <= 0L) return ""
        val diff = (nowSeconds - epochSeconds).coerceAtLeast(0L)
        return when {
            diff < SECONDS_PER_MINUTE -> "just now"
            diff < SECONDS_PER_HOUR -> "${diff / SECONDS_PER_MINUTE}m"
            diff < SECONDS_PER_DAY -> "${diff / SECONDS_PER_HOUR}h"
            diff < SECONDS_PER_MONTH -> "${diff / SECONDS_PER_DAY}d"
            diff < SECONDS_PER_YEAR -> "${diff / SECONDS_PER_MONTH}mo"
            else -> "${diff / SECONDS_PER_YEAR}y"
        }
    }

    fun extractDomain(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val host = runCatching { URI(url.trim()).host }.getOrNull() ?: return null
        val cleaned = host
            .lowercase(Locale.ROOT)
            .removePrefix("www.")
            .trim()
        return cleaned.ifEmpty { null }
    }
}
