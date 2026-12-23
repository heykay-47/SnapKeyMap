package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.DeviceAction
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.InputKey
import com.heykay.snapkeymap.KeySignature
import com.heykay.snapkeymap.LearnedKey
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.withActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test fun aTriplePressNeedsAKeyThatReportsItsRelease() {
        val triple = mapOf<Gesture, SnapAction>(Gesture.TRIPLE to flashlight)
        val oplus = KeySignature(
            "KEYLOG_OplusKeyEventUtil", "should not notify undefined keys in restrict listen mode", "1000",
        )
        for (config in listOf(noHold, noHold.copy(holdRepeats = true))) {
            assertFalse(config.canDetect(Gesture.TRIPLE))
            assertFalse(config.withActions(triple).hasDetectableAction())
        }
        for (config in listOf(
            Config(), Config(logSignature = oplus), Config(keyEvent = LearnedKey(0, 735)),
            noHold.copy(inputKey = InputKey("BTN_TRIGGER_HAPPY32")),
        )) {
            assertTrue(config.canDetect(Gesture.TRIPLE))
            assertTrue(config.withActions(triple).hasDetectableAction())
        }
    }

    @Test fun theDelayHintNamesOnlyTheGesturesThatWait() {
        fun hint(vararg gestures: Gesture, config: Config = Config()) =
            config.withActions((gestures.toList() + Gesture.SINGLE).associateWith { flashlight }).delayHint()

        assertNull(hint())
        assertNull(hint(Gesture.LONG))
        assertEquals(R.string.gesture_delay_hint, hint(Gesture.DOUBLE))
        assertEquals(R.string.gesture_delay_hint, hint(Gesture.TAP_HOLD))
        assertEquals(R.string.gesture_delay_hint, hint(Gesture.DOUBLE, Gesture.TAP_HOLD))
        assertEquals(R.string.triple_without_double_delay_hint, hint(Gesture.TRIPLE))
        assertEquals(R.string.triple_without_double_delay_hint, hint(Gesture.TRIPLE, Gesture.TAP_HOLD))
        assertEquals(R.string.triple_delay_hint, hint(Gesture.DOUBLE, Gesture.TRIPLE))
        // A Gesture the phone can't report never makes the others wait.
        assertNull(hint(Gesture.TRIPLE, Gesture.TAP_HOLD, config = noHold))
        assertEquals(R.string.gesture_delay_hint, hint(Gesture.DOUBLE, Gesture.TRIPLE, config = noHold))
    }
}
