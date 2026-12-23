package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StopwatchTest {
    private val prefs = FakePreferences(emptyMap())
    private val stopwatch = Stopwatch(prefs)

    @Test
    fun startsStopsAndStartsAgainFromZero() {
        assertNull(stopwatch.stop(1_000, bootCount = 7))
        stopwatch.start(1_000, bootCount = 7)
        assertEquals(65_300L, stopwatch.stop(66_300, bootCount = 7))
        assertNull(stopwatch.stop(67_000, bootCount = 7))
        stopwatch.start(70_000, bootCount = 7)
        assertEquals(500L, stopwatch.stop(70_500, bootCount = 7))
    }

    @Test
    fun keepsRunningWhenTheAppsProcessRestarts() {
        stopwatch.start(1_000, bootCount = 7)
        assertEquals(3_600_000L, Stopwatch(prefs).stop(3_601_000, bootCount = 7))
    }

    @Test
    fun aRebootClearsItHoweverLongThePhoneHasBeenOnSince() {
        listOf(500L, 1_000L, 9_000_000L).forEach { now ->
            stopwatch.start(1_000, bootCount = 7)
            assertNull("$now", stopwatch.stop(now, bootCount = 8))
        }
        stopwatch.start(2_000, bootCount = 8)
        assertEquals(1_000L, stopwatch.stop(3_000, bootCount = 8))
    }

    @Test
    fun aStartLaterThanNowIsNeverShownAsATime() {
        stopwatch.start(1_000, bootCount = 7)
        assertNull(stopwatch.stop(999, bootCount = 7))
    }

    @Test
    fun timesAreRoundedDownWithTenthsBelowAnHour() {
        mapOf(
            0L to "0:00.0",
            999L to "0:00.9",
            65_399L to "1:05.3",
            3_599_999L to "59:59.9",
            3_600_000L to "1:00:00",
            93_784_999L to "26:03:04",
        ).forEach { (ms, time) -> assertEquals(time, stopwatchTime(EnglishTexts, ms)) }
    }
}
