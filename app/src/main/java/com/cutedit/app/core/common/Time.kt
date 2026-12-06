package com.cutedit.app.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Formats milliseconds as m:ss, or h:mm:ss for long videos. */
fun formatTimecode(millis: Long): String {
    val safe = millis.coerceAtLeast(0L)
    val totalSeconds = safe / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

/** Formats milliseconds as mm:ss.f, useful for precise trim readouts. */
fun formatPreciseTime(millis: Long): String {
    val safe = millis.coerceAtLeast(0L)
    val minutes = safe / 60_000
    val seconds = (safe % 60_000) / 1000
    val tenths = (safe % 1000) / 100
    return String.format(Locale.US, "%d:%02d.%d", minutes, seconds, tenths)
}

/** Formats milliseconds as a short duration such as "12s" or "1m 24s". */
fun formatDurationShort(millis: Long): String {
    val totalSeconds = millis.coerceAtLeast(0L) / 1000
    return when {
        totalSeconds < 60 -> "${totalSeconds}s"
        else -> {
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            if (seconds == 0L) "${minutes}m" else "${minutes}m ${seconds}s"
        }
    }
}

fun formatProjectDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val formatter = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
    return formatter.format(Date(epochMillis))
}

fun formatRelativeDate(epochMillis: Long, now: Long = System.currentTimeMillis()): String {
    if (epochMillis <= 0L) return ""
    val diff = (now - epochMillis).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        diff < 172_800_000L -> "Yesterday"
        diff < 604_800_000L -> "${diff / 86_400_000L}d ago"
        else -> formatProjectDate(epochMillis)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}

fun formatResolution(width: Int, height: Int): String {
    if (width <= 0 || height <= 0) return ""
    val short = minOf(width, height)
    val label = when {
        short >= 2160 -> "4K"
        short >= 1440 -> "2K"
        short >= 1080 -> "1080p"
        short >= 720 -> "720p"
        short >= 480 -> "480p"
        else -> "${short}p"
    }
    return if (width >= height) "$label · ${width}×${height}" else "$label · ${width}×${height}"
}
