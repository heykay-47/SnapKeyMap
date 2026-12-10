package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsTest {
    private val allHaptics = listOf(Haptic.Off) + HapticPattern.entries.map(Haptic::Preset)

    @Test
    fun everyHapticRoundTripsThroughJson() {
        allHaptics.forEach { assertEquals(it, Haptic.fromJson(it.toJson())) }
    }

    @Test
    fun invalidJsonIsNotAHaptic() {
        listOf(
            null,
            "",
            "not json",
            """{"type":"custom","timings":[0,40]}""",
            """{"type":"preset","pattern":"UNKNOWN"}""",
            """{"type":"preset"}""",
            """{"pattern":"TICK"}""",
        ).forEach { assertNull("Parsed $it", Haptic.fromJson(it)) }
    }

    @Test
    fun defaultsKeepTheTickAndTheRingerPatternsSettledInIssue73() {
        assertEquals(Haptic.Preset(HapticPattern.TICK), Config().haptic(Gesture.SINGLE))
        assertEquals(
            mapOf(
                RingerMode.RING to Haptic.Preset(HapticPattern.LONG_BUZZ),
                RingerMode.VIBRATE to Haptic.Preset(HapticPattern.TRIPLE_CLICK),
                RingerMode.SILENT to Haptic.Preset(HapticPattern.HEAVY_CLICK),
            ),
            RingerMode.entries.associateWith { Config().haptic(it) },
        )
        assertEquals(Gesture.entries.toSet(), Config().gestureHaptics.keys)
        assertEquals(RingerMode.entries.toSet(), Config().ringerHaptics.keys)
    }

    @Test
    fun choicesOfferOffAndTheCommonPatternsPlusTheDefaultAndCurrentChoice() {
        val common = listOf("Off", "Tick", "Click", "Heavy click", "Double click", "Long buzz")
        assertEquals(common, hapticChoices(DEFAULT_GESTURE_HAPTIC, Haptic.Off).map { it.label })
        assertFalse(Haptic.Preset(HapticPattern.TRIPLE_CLICK) in hapticChoices(DEFAULT_GESTURE_HAPTIC, DEFAULT_GESTURE_HAPTIC))

        val vibrate = RingerMode.VIBRATE.defaultHaptic
        assertEquals(common + "Triple click", hapticChoices(vibrate, Haptic.Off).map { it.label })
        RingerMode.entries.forEach { mode ->
            assertTrue(mode.defaultHaptic in hapticChoices(mode.defaultHaptic, Haptic.Off))
        }
        assertTrue(vibrate in hapticChoices(DEFAULT_GESTURE_HAPTIC, vibrate))
    }
}
