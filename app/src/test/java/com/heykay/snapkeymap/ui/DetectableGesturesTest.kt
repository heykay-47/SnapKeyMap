package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.DeviceAction
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.KeySignature
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.withActions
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
            assertFalse(noHold.withActions(actions).hasDetectableAction())
            assertTrue(noHold.copy(holdRepeats = true).withActions(actions).hasDetectableAction())
        }
    }

    @Test fun pressAndDoublePressFinishSetupOnEveryPhone() {
        for (gesture in listOf(Gesture.SINGLE, Gesture.DOUBLE)) {
            assertTrue(noHold.withActions(mapOf(gesture to flashlight)).hasDetectableAction())
        }
    }

    @Test fun noActionDoesNotFinishSetup() {
        assertFalse(Config().withActions(mapOf(Gesture.SINGLE to SnapAction.NoAction)).hasDetectableAction())
    }

    @Test fun aTriplePressActionAloneDoesNotFinishSetup() {
        assertFalse(Config().withActions(mapOf(Gesture.TRIPLE to flashlight)).hasDetectableAction())
    }
}
