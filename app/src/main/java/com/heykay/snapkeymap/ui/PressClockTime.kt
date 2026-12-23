package com.heykay.snapkeymap.ui

/**
 * The clock time of a press. [atMs] and [sinceBootNowMs] count from boot, [clockNowMs] is the phone's clock now. If the
 * clock was changed after the press, this is the time the changed clock would have shown.
 */
internal fun pressClockTime(atMs: Long, clockNowMs: Long, sinceBootNowMs: Long): Long =
    clockNowMs - sinceBootNowMs + atMs
