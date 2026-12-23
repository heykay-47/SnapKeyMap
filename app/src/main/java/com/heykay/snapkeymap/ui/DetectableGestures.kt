package com.heykay.snapkeymap.ui

import androidx.annotation.StringRes
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAction

internal fun Config.canDetect(gesture: Gesture): Boolean = when (gesture) {
    Gesture.SINGLE, Gesture.DOUBLE -> true
    Gesture.TRIPLE -> canDetectTriple
    Gesture.LONG, Gesture.TAP_HOLD -> canDetectHold
}

private fun Config.runsSomething(gesture: Gesture): Boolean = canDetect(gesture) && action(gesture) != SnapAction.NoAction

/** Setup is finished only when at least one gesture the phone reports does something. */
internal fun Config.hasDetectableAction(): Boolean =
    Gesture.entries.any { runsSomething(it) }

/** Says which Gestures wait to see if another press follows, or null if none do. */
@StringRes
internal fun Config.delayHint(): Int? = when {
    runsSomething(Gesture.TRIPLE) ->
        if (runsSomething(Gesture.DOUBLE)) R.string.triple_delay_hint else R.string.triple_without_double_delay_hint
    runsSomething(Gesture.DOUBLE) || runsSomething(Gesture.TAP_HOLD) -> R.string.gesture_delay_hint
    else -> null
}
