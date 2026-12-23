package com.heykay.snapkeymap.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PressClockTimeTest {
    private val hour = 3_600_000L
    private val pressedAtClock = 1_800_000_000_000L
    private val pressedAtBoot = 5 * hour

    /** The time shown for the press [elapsedMs] later, if the clock was moved by [clockChangeMs] in between. */
    private fun shown(elapsedMs: Long, clockChangeMs: Long = 0) = pressClockTime(
        pressedAtBoot,
        clockNowMs = pressedAtClock + elapsedMs + clockChangeMs,
        sinceBootNowMs = pressedAtBoot + elapsedMs,
    )

    // #113: the time since boot was shown as if it were a clock time.
    @Test fun aPressShowsTheClockTimeAndNotTheTimeSinceBoot() {
        assertEquals(pressedAtClock, shown(elapsedMs = 0))
    }

    @Test fun theTimeStaysTheSameWhileThePressGetsOlder() {
        assertEquals(pressedAtClock, shown(elapsedMs = 30 * hour))
    }

    @Test fun aClockChangeAfterThePressMovesItsTime() {
        assertEquals(pressedAtClock + hour, shown(elapsedMs = 60_000, clockChangeMs = hour))
        assertEquals(pressedAtClock - hour, shown(elapsedMs = 60_000, clockChangeMs = -hour))
    }
}
