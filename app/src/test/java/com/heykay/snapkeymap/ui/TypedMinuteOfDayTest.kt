package com.heykay.snapkeymap.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypedMinuteOfDayTest {
    @Test fun a24HourClockGoesFromMidnightTo2359() {
        assertEquals(0, typedMinuteOfDay("00", "00", null))
        assertEquals(12 * 60, typedMinuteOfDay("12", "00", null))
        assertEquals(23 * 60 + 59, typedMinuteOfDay("23", "59", null))
        assertNull(typedMinuteOfDay("24", "00", null))
    }

    @Test fun a12HourClockStartsEachHalfAtTwelve() {
        assertEquals(30, typedMinuteOfDay("12", "30", false))
        assertEquals(12 * 60 + 30, typedMinuteOfDay("12", "30", true))
        assertEquals(11 * 60 + 59, typedMinuteOfDay("11", "59", false))
        assertEquals(13 * 60, typedMinuteOfDay("01", "00", true))
        listOf(false, true).forEach { pm ->
            assertNull(typedMinuteOfDay("0", "00", pm))
            assertNull(typedMinuteOfDay("13", "00", pm))
        }
    }

    @Test fun singleDigitsCount() {
        assertEquals(7 * 60 + 5, typedMinuteOfDay("7", "5", null))
        assertEquals(19 * 60 + 5, typedMinuteOfDay("7", "5", true))
    }

    @Test fun anEmptyFieldOrMinute60IsNoTime() {
        listOf(null, false, true).forEach { pm ->
            assertNull(typedMinuteOfDay("", "30", pm))
            assertNull(typedMinuteOfDay("7", "", pm))
            assertNull(typedMinuteOfDay("7", "60", pm))
        }
    }
}
