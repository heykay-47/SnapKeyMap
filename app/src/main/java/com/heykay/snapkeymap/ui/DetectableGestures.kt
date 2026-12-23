package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.ActionPlace
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.actionAt
import com.heykay.snapkeymap.actionsOf
import com.heykay.snapkeymap.listensFor

internal fun Config.canDetect(gesture: Gesture): Boolean = when (gesture) {
    Gesture.SINGLE, Gesture.DOUBLE -> true
    Gesture.TRIPLE -> canDetectTriple
    Gesture.LONG, Gesture.TAP_HOLD -> canDetectHold
}

private fun Config.runsSomething(gesture: Gesture): Boolean = canDetect(gesture) && action(gesture) != SnapAction.NoAction

/** Do nothing on the lock screen doesn't stop the wait there, as [listensFor] explains. */
private fun Config.waitsOnLockScreenFor(gesture: Gesture): Boolean = runsSomething(gesture) ||
    canDetect(gesture) && (actionAt(gesture, ActionPlace.LockScreen) ?: SnapAction.NoAction) != SnapAction.NoAction

/** Setup is finished only when at least one gesture the phone reports does something, if only on the lock screen. */
internal fun Config.hasDetectableAction(): Boolean =
    Gesture.entries.any { canDetect(it) && actionsOf(it).isNotEmpty() }

/** Says which Gestures wait to see if another press follows, and whether more of them wait on the lock screen. */
internal fun Config.delayHints(): List<Int> = listOfNotNull(
    when {
        runsSomething(Gesture.TRIPLE) ->
            if (waitsOnLockScreenFor(Gesture.DOUBLE)) R.string.triple_delay_hint else R.string.triple_without_double_delay_hint
        runsSomething(Gesture.DOUBLE) || runsSomething(Gesture.TAP_HOLD) -> R.string.gesture_delay_hint
        else -> null
    },
    R.string.lock_screen_delay_hint
        .takeIf { pressesWaitedFor { waitsOnLockScreenFor(it) } > pressesWaitedFor { runsSomething(it) } },
)

/** How many further presses the app may wait for after the first one. */
private fun pressesWaitedFor(runs: (Gesture) -> Boolean): Int = when {
    runs(Gesture.TRIPLE) -> 2
    runs(Gesture.DOUBLE) || runs(Gesture.TAP_HOLD) -> 1
    else -> 0
}
