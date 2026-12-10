package com.heykay.snapkeymap.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenFailureMessageTest {
    private val browser = "Couldn't open the link. Install or turn on a web browser."
    private val screen = "Couldn't open that screen on this phone"

    @Test
    fun webLinksAskForABrowser() {
        assertEquals(browser, openFailureMessage("android.intent.action.VIEW", "https"))
        assertEquals(browser, openFailureMessage("android.intent.action.VIEW", "http"))
    }

    @Test
    fun otherIntentsNameTheScreen() {
        assertEquals(screen, openFailureMessage("android.settings.SETTINGS", null))
        assertEquals(screen, openFailureMessage("android.settings.APPLICATION_DETAILS_SETTINGS", "package"))
        assertEquals(screen, openFailureMessage("android.intent.action.VIEW", "market"))
    }
}
