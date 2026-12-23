package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.EnglishTexts
import org.junit.Assert.assertEquals
import org.junit.Test

class LastGestureAgeTest {
    private fun age(elapsedMs: Long) = lastGestureAge(elapsedMs, EnglishTexts)

    @Test fun underTwoSecondsIsJustNow() {
        assertEquals("just now", age(0))
        assertEquals("just now", age(1_999))
    }

    @Test fun aClockStepBackIsJustNow() {
        assertEquals("just now", age(-5_000))
    }

    @Test fun underAMinuteCountsSeconds() {
        assertEquals("2s ago", age(2_000))
        assertEquals("59s ago", age(59_999))
    }

    @Test fun underAnHourCountsMinutes() {
        assertEquals("1 min ago", age(60_000))
        assertEquals("59 min ago", age(3_599_999))
    }

    @Test fun underADayCountsHours() {
        assertEquals("1 h ago", age(3_600_000))
        assertEquals("23 h ago", age(86_399_999))
    }

    @Test fun laterCountsDays() {
        assertEquals("1 day ago", age(86_400_000))
        assertEquals("3 days ago", age(3 * 86_400_000L))
    }
}
