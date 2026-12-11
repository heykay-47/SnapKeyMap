package com.heykay.snapkeymap.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LastGestureAgeTest {
    @Test fun underTwoSecondsIsJustNow() {
        assertEquals("just now", lastGestureAge(0))
        assertEquals("just now", lastGestureAge(1_999))
    }

    @Test fun aClockStepBackIsJustNow() {
        assertEquals("just now", lastGestureAge(-5_000))
    }

    @Test fun underAMinuteCountsSeconds() {
        assertEquals("2s ago", lastGestureAge(2_000))
        assertEquals("59s ago", lastGestureAge(59_999))
    }

    @Test fun underAnHourCountsMinutes() {
        assertEquals("1 min ago", lastGestureAge(60_000))
        assertEquals("59 min ago", lastGestureAge(3_599_999))
    }

    @Test fun underADayCountsHours() {
        assertEquals("1 h ago", lastGestureAge(3_600_000))
        assertEquals("23 h ago", lastGestureAge(86_399_999))
    }

    @Test fun laterCountsDays() {
        assertEquals("1 day ago", lastGestureAge(86_400_000))
        assertEquals("3 days ago", lastGestureAge(3 * 86_400_000L))
    }
}
