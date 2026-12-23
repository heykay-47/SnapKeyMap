package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.AppRule
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.actionsOf
import com.heykay.snapkeymap.listensFor

internal fun Config.canDetect(gesture: Gesture): Boolean = when (gesture) {
    Gesture.SINGLE, Gesture.DOUBLE -> true
    Gesture.TRIPLE -> canDetectTriple
    Gesture.LONG, Gesture.TAP_HOLD -> canDetectHold
}

private fun Config.runsSomething(gesture: Gesture): Boolean = canDetect(gesture) && action(gesture) != SnapAction.NoAction

/**
 * Whether a press waits for [gesture] where [actions] come before the normal ones. Do nothing there doesn't stop the
 * wait, as [listensFor] explains.
 */
private fun Config.waitsFor(gesture: Gesture, actions: Map<Gesture, SnapAction>): Boolean = runsSomething(gesture) ||
    canDetect(gesture) && (actions[gesture] ?: SnapAction.NoAction) != SnapAction.NoAction

/** Setup is finished only when at least one gesture the phone reports does something, if only in one place. */
internal fun Config.hasDetectableAction(): Boolean =
    Gesture.entries.any { canDetect(it) && actionsOf(it).isNotEmpty() }

/** Says which Gestures wait to see if another press follows, and where else more of them wait. */
internal fun Config.delayHints(): List<Int> {
    val appActions = appRules.values.filterIsInstance<AppRule.Use>().map { it.actions }
    val normalWait = pressesWaitedFor { runsSomething(it) }
    fun waitsLonger(actions: Map<Gesture, SnapAction>) = pressesWaitedFor { waitsFor(it, actions) } > normalWait
    val onLockScreen = waitsLonger(lockScreenActions)
    val inApps = appActions.any(::waitsLonger)
    return listOfNotNull(
        when {
            runsSomething(Gesture.TRIPLE) ->
                if ((appActions + lockScreenActions).any { waitsFor(Gesture.DOUBLE, it) }) R.string.triple_delay_hint
                else R.string.triple_without_double_delay_hint
            runsSomething(Gesture.DOUBLE) || runsSomething(Gesture.TAP_HOLD) -> R.string.gesture_delay_hint
            else -> null
        },
        when {
            onLockScreen && inApps -> R.string.lock_screen_and_apps_delay_hint
            onLockScreen -> R.string.lock_screen_delay_hint
            inApps -> R.string.apps_delay_hint
            else -> null
        },
    )
}

/** How many further presses the app may wait for after the first one. */
private fun pressesWaitedFor(runs: (Gesture) -> Boolean): Int = when {
    runs(Gesture.TRIPLE) -> 2
    runs(Gesture.DOUBLE) || runs(Gesture.TAP_HOLD) -> 1
    else -> 0
}
