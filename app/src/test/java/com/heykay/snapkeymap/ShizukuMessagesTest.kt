package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuMessagesTest {
    // pm's output on ColorOS 17.0.1 without Disable permission monitoring (issue #78).
    private val colorOs17Denial = """
        Exception occurred while executing 'grant':
        java.lang.SecurityException: grantRuntimePermission: Neither user 2000 nor current process has android.permission.GRANT_RUNTIME_PERMISSIONS.
        	at android.app.ContextImpl.enforce(ContextImpl.java:2420)
        	at com.android.server.pm.permission.PermissionManagerServiceImpl.grantRuntimePermissionInternal(PermissionManagerServiceImpl.java:1500)
    """.trimIndent()

    @Test
    fun shellReasonPrefersTheExceptionLineOverPmPreamble() {
        assertEquals(
            "java.lang.SecurityException: grantRuntimePermission: Neither user 2000 nor current process has " +
                "android.permission.GRANT_RUNTIME_PERMISSIONS.",
            shellReason(colorOs17Denial),
        )
    }

    @Test
    fun shellReasonFallsBackToFirstNonBlankLineTrimmed() {
        assertEquals("Unknown package: x", shellReason("\n   Unknown package: x  \nsecond line\n"))
        assertNull(shellReason(" \n\t\n"))
    }

    @Test
    fun shellReasonIsShortEvenForHugeOutput() {
        assertEquals(200, shellReason("x".repeat(16_384))!!.length)
    }

    @Test
    fun confirmedGrantSaysGranted() {
        val message = logGrantMessage(ShizukuGrantResult(0, ""), granted = true)
        assertTrue(message.startsWith("Log access granted."))
    }

    @Test
    fun reportedSuccessWithoutPermissionDoesNotClaimGranted() {
        val message = logGrantMessage(ShizukuGrantResult(0, ""), granted = false)
        assertFalse(message.contains("Log access granted"))
        assertTrue(message.contains("still reports no log access"))
    }

    @Test
    fun failedPmShowsItsReasonAndTheColorOsHint() {
        val message = logGrantMessage(ShizukuGrantResult(255, colorOs17Denial), granted = false)
        assertTrue(message.startsWith("Couldn't grant log access."))
        assertTrue(message.contains("SecurityException: grantRuntimePermission"))
        assertTrue(message.contains("Disable permission monitoring"))
        assertFalse(message.contains("ContextImpl"))
    }

    @Test
    fun failedPmWithoutOutputShowsTheExitCode() {
        val message = logGrantMessage(ShizukuGrantResult(1, ""), granted = false)
        assertTrue(message.contains("exit 1"))
    }

    @Test
    fun grantThatNeverRanShowsWhyWithoutTheColorOsHint() {
        val message = logGrantMessage(ShizukuGrantResult(-1, "The grant command timed out."), granted = false)
        assertTrue(message.contains("The grant command timed out."))
        assertFalse(message.contains("Disable permission monitoring"))
    }

    @Test
    fun onlyAGrantThatRanAndFailedIsARefusal() {
        assertEquals(shellReason(colorOs17Denial), grantRefusal(ShizukuGrantResult(255, colorOs17Denial)))
        assertEquals("pm grant failed (exit 1).", grantRefusal(ShizukuGrantResult(1, "")))
        assertNull(grantRefusal(ShizukuGrantResult(0, "")))
        assertNull(grantRefusal(ShizukuGrantResult(-1, "The grant command timed out.")))
    }

    @Test
    fun dndErrorIsFixedTextPlusOneOutputLine() {
        val message = dndGrantError(ShizukuGrantResult(255, colorOs17Denial))
        assertEquals(
            listOf(
                "Shizuku couldn't allow Do Not Disturb access. Try Open settings.",
                shellReason(colorOs17Denial),
            ),
            message.lines(),
        )
        assertEquals(
            "Shizuku couldn't allow Do Not Disturb access. Try Open settings.",
            dndGrantError(ShizukuGrantResult(-1, "")),
        )
    }
}
