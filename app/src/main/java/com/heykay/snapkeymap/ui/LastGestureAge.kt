package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.Texts

/** How long ago the last gesture happened, for the status card. Counts up to minutes, hours and days. */
internal fun lastGestureAge(elapsedMs: Long, texts: Texts): String {
    val seconds = elapsedMs.coerceAtLeast(0) / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24
    return when {
        seconds < 2 -> texts.get(R.string.age_just_now)
        minutes < 1 -> texts.get(R.string.age_seconds, seconds)
        hours < 1 -> texts.get(R.string.age_minutes, minutes)
        days < 1 -> texts.get(R.string.age_hours, hours)
        days == 1L -> texts.get(R.string.age_one_day)
        else -> texts.get(R.string.age_days, days)
    }
}
