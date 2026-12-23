package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.ActionPlace
import com.heykay.snapkeymap.AppRule
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.DeviceAction
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.InputKey
import com.heykay.snapkeymap.KeySignature
import com.heykay.snapkeymap.LearnedKey
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.withAction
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

    @Test fun aGestureWithOnlyALockScreenActionFinishesSetup() {
        val nothing = noHold.withActions(emptyMap())
        fun locked(gesture: Gesture, action: SnapAction) =
            nothing.withAction(gesture, action, ActionPlace.LockScreen).hasDetectableAction()

        assertTrue(locked(Gesture.SINGLE, flashlight))
        assertFalse(locked(Gesture.SINGLE, SnapAction.NoAction))
        assertFalse("The phone can't report it", locked(Gesture.LONG, flashlight))
    }

    @Test fun theDelayHintSaysWhenALockScreenActionMakesAPressWaitOnlyThere() {
        fun hints(normal: Set<Gesture>, locked: Map<Gesture, SnapAction>, config: Config = Config()) =
            config.copy(lockScreenActions = locked)
                .withActions((normal + Gesture.SINGLE).associateWith { flashlight }).delayHints()
        val lockScreen = R.string.lock_screen_delay_hint

        for (gesture in listOf(Gesture.DOUBLE, Gesture.TRIPLE, Gesture.TAP_HOLD)) {
            assertEquals(listOf(lockScreen), hints(emptySet(), mapOf(gesture to flashlight)))
            assertEquals(emptyList<Int>(), hints(emptySet(), mapOf(gesture to SnapAction.NoAction)))
        }
        assertEquals(emptyList<Int>(), hints(emptySet(), mapOf(Gesture.LONG to flashlight)))
        assertEquals(
            listOf(R.string.gesture_delay_hint, lockScreen), hints(setOf(Gesture.DOUBLE), mapOf(Gesture.TRIPLE to flashlight)),
        )
        // Double press has an action after all, so the hint can't say that it has none.
        assertEquals(listOf(R.string.triple_delay_hint), hints(setOf(Gesture.TRIPLE), mapOf(Gesture.DOUBLE to flashlight)))
        // The wait is already as long everywhere.
        assertEquals(listOf(R.string.gesture_delay_hint), hints(setOf(Gesture.DOUBLE), mapOf(Gesture.TAP_HOLD to flashlight)))
        assertEquals(listOf(R.string.gesture_delay_hint), hints(setOf(Gesture.DOUBLE), mapOf(Gesture.DOUBLE to SnapAction.NoAction)))
        assertEquals(emptyList<Int>(), hints(emptySet(), mapOf(Gesture.TRIPLE to flashlight), noHold))
    }

    @Test fun aGestureWithAnActionInOnlyOneAppFinishesSetup() {
        val nothing = noHold.withActions(emptyMap())
        val app = ActionPlace.App("com.example.camera")
        assertTrue(nothing.withAction(Gesture.SINGLE, flashlight, app).hasDetectableAction())
        assertFalse(nothing.withAction(Gesture.SINGLE, SnapAction.NoAction, app).hasDetectableAction())
        assertFalse("The phone can't report it", nothing.withAction(Gesture.LONG, flashlight, app).hasDetectableAction())
    }

    @Test fun theDelayHintSaysWhenAnAppRuleMakesAPressWaitOnlyThere() {
        fun hints(normal: Set<Gesture>, inApp: Map<Gesture, SnapAction>, locked: Map<Gesture, SnapAction> = emptyMap()) =
            Config(
                lockScreenActions = locked,
                appRules = mapOf("com.example.camera" to AppRule.Use(inApp), "com.example.game" to AppRule.Pause),
            ).withActions((normal + Gesture.SINGLE).associateWith { flashlight }).delayHints()
        val double = mapOf<Gesture, SnapAction>(Gesture.DOUBLE to flashlight)

        assertEquals(listOf(R.string.apps_delay_hint), hints(emptySet(), double))
        assertEquals(listOf(R.string.lock_screen_and_apps_delay_hint), hints(emptySet(), double, locked = double))
        assertEquals(listOf(R.string.lock_screen_delay_hint), hints(emptySet(), emptyMap(), locked = double))
        assertEquals(emptyList<Int>(), hints(emptySet(), mapOf(Gesture.DOUBLE to SnapAction.NoAction, Gesture.LONG to flashlight)))
        assertEquals(listOf(R.string.gesture_delay_hint), hints(setOf(Gesture.DOUBLE), double))
        // Double press has an action in that app, so the hint can't say that it has none.
        assertEquals(listOf(R.string.triple_delay_hint), hints(setOf(Gesture.TRIPLE), double))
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
            config.withActions((gestures.toList() + Gesture.SINGLE).associateWith { flashlight }).delayHints().also { assertTrue(it.size <= 1) }.firstOrNull()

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
