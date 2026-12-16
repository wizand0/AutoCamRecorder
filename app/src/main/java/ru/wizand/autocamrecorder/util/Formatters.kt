package ru.wizand.autocamrecorder.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val dateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    fun dateTime(epochMs: Long): String = dateTimeFormat.format(Date(epochMs))

    /** Localized, user-facing date (e.g. "16 дек. 2026 г."). */
    fun date(epochMs: Long): String =
        java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(Date(epochMs))

    /** Localized, user-facing time of day. */
    fun time(epochMs: Long): String =
        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(Date(epochMs))

    /** Localized date and time in one string. */
    fun dateTimeShort(epochMs: Long): String = "${date(epochMs)}, ${time(epochMs)}"

    fun duration(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun bytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }
}
