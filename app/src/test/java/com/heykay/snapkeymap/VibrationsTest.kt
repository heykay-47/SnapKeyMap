package com.heykay.snapkeymap

import com.heykay.snapkeymap.ui.vibrationSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationsTest {
    private val allVibrations = listOf(VibrationChoice.Off) + VibrationPattern.entries.map(VibrationChoice::Preset)

    @Test
    fun everyVibrationChoiceRoundTripsThroughJson() {
        allVibrations.forEach { assertEquals(it, VibrationChoice.fromJson(it.toJson())) }
    }

    @Test
    fun invalidJsonIsNotAVibrationChoice() {
        listOf(
            null,
            "",
            "not json",
            """{"type":"custom","timings":[0,40]}""",
            """{"type":"preset","pattern":"UNKNOWN"}""",
            """{"type":"preset"}""",
            """{"pattern":"TICK"}""",
        ).forEach { assertNull("Parsed $it", VibrationChoice.fromJson(it)) }
    }

    @Test
    fun defaultsKeepTheTickAndTheRingerPatternsSettledInIssue73() {
        assertEquals(VibrationChoice.Preset(VibrationPattern.TICK), Config().vibration(Gesture.SINGLE))
        assertEquals(
            mapOf(
                RingerMode.RING to VibrationChoice.Preset(VibrationPattern.LONG_BUZZ),
                RingerMode.VIBRATE to VibrationChoice.Preset(VibrationPattern.TRIPLE_CLICK),
                RingerMode.SILENT to VibrationChoice.Preset(VibrationPattern.HEAVY_CLICK),
            ),
            RingerMode.entries.associateWith { Config().vibration(it) },
        )
        assertEquals(Gesture.entries.toSet(), Config().gestureVibrations.keys)
        assertEquals(RingerMode.entries.toSet(), Config().ringerVibrations.keys)
    }

    @Test
    fun choicesOfferOffAndTheCommonPatternsPlusTheDefaultAndCurrentChoice() {
        val common = listOf("Off", "Tick", "Click", "Heavy click", "Double click", "Long buzz")
        assertEquals(common, vibrationChoices(DEFAULT_GESTURE_VIBRATION, VibrationChoice.Off).map { EnglishTexts.get(it.label) })
        assertFalse(VibrationChoice.Preset(VibrationPattern.TRIPLE_CLICK) in vibrationChoices(DEFAULT_GESTURE_VIBRATION, DEFAULT_GESTURE_VIBRATION))

        val vibrate = RingerMode.VIBRATE.defaultVibrationChoice
        assertEquals(common + "Triple click", vibrationChoices(vibrate, VibrationChoice.Off).map { EnglishTexts.get(it.label) })
        RingerMode.entries.forEach { mode ->
            assertTrue(mode.defaultVibrationChoice in vibrationChoices(mode.defaultVibrationChoice, VibrationChoice.Off))
        }
        assertTrue(vibrate in vibrationChoices(DEFAULT_GESTURE_VIBRATION, vibrate))
    }

    @Test
    fun theSummaryCoversTheNormalAndTheLockScreenActionOnce() {
        val flashlight = SnapAction.Device(DeviceAction.FLASHLIGHT)
        val ringer = SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE))
        fun summary(normal: SnapAction, locked: SnapAction?) = vibrationSummary(
            Config(gestureVibrations = mapOf(Gesture.SINGLE to VibrationChoice.Preset(VibrationPattern.TICK)))
                .withAction(Gesture.SINGLE, normal).withAction(Gesture.SINGLE, locked, ActionPlace.LockScreen),
            Gesture.SINGLE, EnglishTexts,
        )

        assertEquals("Tick", summary(flashlight, null))
        assertEquals("Tick", summary(flashlight, SnapAction.Timer(60)))
        assertEquals("Tick", summary(SnapAction.NoAction, flashlight))
        assertEquals("Ring: Long buzz · Vibrate: Triple click", summary(ringer, SnapAction.NoAction))
        assertEquals("Tick · Ring: Long buzz · Vibrate: Triple click", summary(flashlight, ringer))
    }

    @Test
    fun theSummaryCoversTheScreenOffAction() {
        val ringer = SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE))
        assertEquals("Ring: Long buzz · Vibrate: Triple click", vibrationSummary(
            Config().withActions(emptyMap()).withAction(Gesture.SINGLE, ringer, ActionPlace.ScreenOff),
            Gesture.SINGLE, EnglishTexts,
        ))
    }

    @Test
    fun theSummaryCoversEveryProfile() {
        val config = Config().withNewProfile("night", "Night")
            .withAction(Gesture.SINGLE, SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE)), ActionPlace.InProfile("night"))
        assertEquals("Heavy click · Ring: Long buzz · Vibrate: Triple click", vibrationSummary(
            config.copy(gestureVibrations = mapOf(Gesture.SINGLE to VibrationChoice.Preset(VibrationPattern.HEAVY_CLICK))),
            Gesture.SINGLE, EnglishTexts,
        ))
    }

    @Test
    fun theSummaryCoversAppRules() {
        val ringer = SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE))
        val nothing = Config().withActions(emptyMap())
        fun summary(config: Config) = vibrationSummary(
            config.withAction(Gesture.SINGLE, ringer, ActionPlace.App("com.example.camera")), Gesture.SINGLE, EnglishTexts,
        )
        assertEquals("Ring: Long buzz · Vibrate: Triple click", summary(nothing))
        assertEquals(
            "Tick · Ring: Long buzz · Vibrate: Triple click",
            summary(nothing.withAction(Gesture.SINGLE, SnapAction.Device(DeviceAction.FLASHLIGHT))),
        )
        assertTrue(nothing.withPaused("com.example.camera", true).actionsOf(Gesture.SINGLE).isEmpty())
    }
}
