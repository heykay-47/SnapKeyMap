package com.heykay.snapkeymap.ui

/** How long ago the last gesture happened, for the status card. Counts up to minutes, hours and days. */
internal fun lastGestureAge(elapsedMs: Long): String {
    val seconds = elapsedMs.coerceAtLeast(0) / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24
    return when {
        seconds < 2 -> "just now"
        minutes < 1 -> "${seconds}s ago"
        hours < 1 -> "$minutes min ago"
        days < 1 -> "$hours h ago"
        days == 1L -> "1 day ago"
        else -> "$days days ago"
    }
}
