package com.heykay.snapkeymap

internal const val MIN_HOLD_MS = 300L
internal const val MAX_HOLD_MS = 1200L
internal const val TIMING_STEP_MS = 25L

/**
 * The shortest hold that log detection can tell from a press, on the Timing slider's steps. Without explicit edges, the
 * key counts as released only [Config.releaseGapMs] after its last log line, so a shorter hold would claim every press.
 */
private val Config.minLogHoldMs: Long
    get() = if (logSignature == null || logSignature.hasExplicitKeyEdges) MIN_HOLD_MS
    else maxOf(MIN_HOLD_MS, (releaseGapMs / TIMING_STEP_MS + 1) * TIMING_STEP_MS)

/** The hold time that log detection uses. [Config.holdMs] stays as saved, because other detection can use it as it is. */
internal val Config.logHoldMs: Long get() = maxOf(holdMs, minLogHoldMs)

/** The shortest hold the Timing slider offers. The log is only a fallback for a key event or Precise input. */
internal val Config.minShownHoldMs: Long get() = if (keyEvent != null || inputKey != null) MIN_HOLD_MS else minLogHoldMs

/** The hold time to show the user. */
internal val Config.shownHoldMs: Long get() = maxOf(holdMs, minShownHoldMs)
