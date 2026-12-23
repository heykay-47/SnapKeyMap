package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.DeviceAction
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.KeySignature
import com.heykay.snapkeymap.SnapAction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectableGesturesTest {
    private val flashlight = SnapAction.Device(DeviceAction.FLASHLIGHT)
    private val noHold = Config(logSignature = KeySignature("SomeTag", "key pressed", "1000"), holdRepeats = false)

    @Test fun holdActionsAloneDoNotFinishSetupWhenThePhoneCannotReportAHold() {
        for (gesture in listOf(Gesture.LONG, Gesture.TAP_HOLD)) {
            val actions = mapOf(Gesture.SINGLE to SnapAction.NoAction, gesture to flashlight)
            assertFalse(noHold.canDetect(gesture))
            assertFalse(noHold.copy(actions = actions).hasDetectableAction())
            assertTrue(noHold.copy(actions = actions, holdRepeats = true).hasDetectableAction())
        }
    }

    @Test fun pressAndDoublePressFinishSetupOnEveryPhone() {
        for (gesture in listOf(Gesture.SINGLE, Gesture.DOUBLE)) {
            assertTrue(noHold.copy(actions = mapOf(gesture to flashlight)).hasDetectableAction())
        }
    }

    @Test fun noActionDoesNotFinishSetup() {
        assertFalse(Config(actions = mapOf(Gesture.SINGLE to SnapAction.NoAction)).hasDetectableAction())
    }
}
