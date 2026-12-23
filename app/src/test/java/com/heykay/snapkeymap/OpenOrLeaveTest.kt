package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenOrLeaveTest {
    private val maps = "com.example.maps"
    private val music = "com.example.music"
    private val launcher = "com.example.launcher"
    private var now = 0L
    private val openOrLeave = OpenOrLeave()

    private fun shows(packageName: String) = openOrLeave.onWindow(SeenWindow.AppInFront(packageName))
    private fun press(packageName: String = maps, inUse: Boolean = true) = openOrLeave.next(packageName, inUse, now)

    @Test
    fun pressesTakeTurnsOpeningAndLeaving() {
        shows(launcher)
        repeat(3) {
            assertEquals(AppStep.OPEN, press())
            shows(maps)
            assertEquals(AppStep.LEAVE, press())
            shows(launcher)
        }
    }

    @Test
    fun opensWhenTheAppInFrontIsUnknownOrAnother() {
        assertEquals("service just connected", AppStep.OPEN, press())
        listOf(launcher, music, "$maps.helper", "com.heykay.snapkeymap").forEach {
            openOrLeave.reset()
            shows(maps)
            shows(it)
            assertEquals(it, AppStep.OPEN, press())
        }
        openOrLeave.reset()
        shows(maps)
        openOrLeave.onWindow(SeenWindow.UnknownApp)
        assertEquals("hidden app", AppStep.OPEN, press())
    }

    @Test
    fun forgetsTheAppWhenTheServiceStops() {
        shows(maps)
        openOrLeave.reset()
        assertEquals(AppStep.OPEN, press())
    }

    @Test
    fun leavesTheAppUnderAKeyboardDialogOrShade() {
        shows(maps)
        openOrLeave.onWindow(SeenWindow.OverApp)
        assertEquals(AppStep.LEAVE, press())
    }

    @Test
    fun opensWhileThePhoneIsLockedOrItsScreenIsOff() {
        shows(maps)
        assertEquals(AppStep.OPEN, press(inUse = false))
    }

    @Test
    fun snapKeyMapItselfCanBeLeft() {
        shows("com.heykay.snapkeymap")
        assertEquals(AppStep.LEAVE, press("com.heykay.snapkeymap"))
    }

    @Test
    fun ignoresPressesWhileTheAppIsOpening() {
        shows(launcher)
        assertEquals(AppStep.OPEN, press())
        now += 300
        assertEquals(AppStep.WAIT, press())
        shows(launcher)
        assertEquals("another window doesn't end the wait", AppStep.WAIT, press())
        now += APP_STEP_MS
        assertEquals("an app that never showed up is opened again", AppStep.OPEN, press())
    }

    @Test
    fun ignoresPressesWhileTheAppIsClosing() {
        shows(maps)
        assertEquals(AppStep.LEAVE, press())
        assertEquals(AppStep.WAIT, press())
        shows(maps)
        assertEquals("the app is still closing", AppStep.WAIT, press())
        shows(launcher)
        assertEquals(AppStep.OPEN, press())
    }

    @Test
    fun opensWhenLeavingWasNeverConfirmed() {
        shows(maps)
        assertEquals(AppStep.LEAVE, press())
        now += APP_STEP_MS
        assertEquals(AppStep.OPEN, press())
    }

    @Test
    fun aPressForAnotherAppOpensItInsteadOfLeavingIt() {
        shows(music)
        assertEquals(AppStep.OPEN, press(maps))
        assertEquals("$music is on its way out", AppStep.OPEN, press(music))
        shows(music)
        assertEquals(AppStep.LEAVE, press(music))
    }

    @Test
    fun onlyActivitiesDecideWhichAppIsInFront() {
        assertEquals(SeenWindow.AppInFront(maps), seenWindow("$maps.MainActivity", maps, packageVisible = true))
        assertEquals(SeenWindow.OverApp, seenWindow("androidx.compose.ui.window.DialogWrapper", null, packageVisible = true))
        // What Compose reports when a page of SnapKey Map or any other app gets a pane title.
        assertEquals(SeenWindow.OverApp, seenWindow("android.view.View", null, packageVisible = true))
        assertEquals(SeenWindow.OverApp, seenWindow("android.inputmethodservice.SoftInputWindow", null, packageVisible = false))
        assertEquals(SeenWindow.UnknownApp, seenWindow("com.hidden.PayActivity", null, packageVisible = false))
    }
}
