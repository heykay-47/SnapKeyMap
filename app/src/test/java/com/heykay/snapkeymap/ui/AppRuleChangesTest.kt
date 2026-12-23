package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.AppRule
import com.heykay.snapkeymap.DeviceAction
import com.heykay.snapkeymap.EnglishTexts
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.RingerMode
import com.heykay.snapkeymap.SnapAction
import org.junit.Assert.assertEquals
import org.junit.Test

class AppRuleChangesTest {
    @Test fun aPausedAppSaysSo() {
        assertEquals(listOf("Paused"), AppRule.Pause.changes(EnglishTexts))
    }

    @Test fun onlyTheGesturesThatDifferAreNamedInTheOrderHomeListsThem() {
        val rule = AppRule.Use(mapOf(
            Gesture.LONG to SnapAction.NoAction,
            Gesture.DOUBLE to SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE)),
            Gesture.SINGLE to SnapAction.Device(DeviceAction.FLASHLIGHT),
        ))
        assertEquals(
            listOf("Press: Flashlight on / off", "Double press: Ring → Vibrate", "Press & hold: Do nothing"),
            rule.changes(EnglishTexts),
        )
        assertEquals("Double press: Ring, then Vibrate", rule.changes(EnglishTexts, spoken = true)[1])
    }
}
