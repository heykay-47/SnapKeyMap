package com.heykay.snapkeymap.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutPickTest {
    @Test fun directDialShortcutIsRefused() {
        assertTrue(isDirectDial("android.intent.action.CALL"))
    }

    @Test fun otherShortcutsAreAccepted() {
        assertFalse(isDirectDial("android.intent.action.VIEW"))
        assertFalse(isDirectDial("android.intent.action.DIAL"))
        assertFalse(isDirectDial(null))
    }
}
