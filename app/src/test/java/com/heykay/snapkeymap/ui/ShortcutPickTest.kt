package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.opensOwnPackage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutPickTest {
    @Test fun directDialShortcutIsRefused() {
        assertTrue(isDirectDial("android.intent.action.CALL"))
    }

    @Test fun shortcutsIntoSnapKeyMapAreRefusedInEveryBuild() {
        listOf(
            "intent:#Intent;action=on_off;component=com.heykay.snapkeymap/.ui.ShortcutActivity;end",
            "intent:#Intent;action=on_off;component=com.heykay.snapkeymap.debug/com.heykay.snapkeymap.ui.ShortcutActivity;end",
            "intent:#Intent;package=com.heykay.snapkeymap;end",
        ).forEach { assertTrue(it, opensOwnPackage(it)) }
        assertFalse(opensOwnPackage("intent:#Intent;component=com.example.tasker/.RunTask;end"))
    }

    @Test fun otherShortcutsAreAccepted() {
        assertFalse(isDirectDial("android.intent.action.VIEW"))
        assertFalse(isDirectDial("android.intent.action.DIAL"))
        assertFalse(isDirectDial(null))
    }
}
