package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.SnapAction

internal fun Config.canDetect(gesture: Gesture): Boolean =
    canDetectHold || (gesture != Gesture.LONG && gesture != Gesture.TAP_HOLD)

/** Setup is finished only when at least one gesture the phone reports does something. */
internal fun Config.hasDetectableAction(): Boolean =
    Gesture.DETECTED.any { canDetect(it) && action(it) != SnapAction.NoAction }
