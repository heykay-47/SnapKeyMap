package com.heykay.snapkeymap

internal const val MIN_HOLD_MS = 300L

/** The hold time that log detection uses. */
internal val Config.logHoldMs: Long get() = holdMs

/** The shortest hold the Timing slider offers. */
internal val Config.minShownHoldMs: Long get() = MIN_HOLD_MS

/** The hold time to show the user. */
internal val Config.shownHoldMs: Long get() = holdMs
