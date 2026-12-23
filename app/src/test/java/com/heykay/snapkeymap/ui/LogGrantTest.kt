package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.GrantMethod
import com.heykay.snapkeymap.ShizukuAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogGrantTest {
    private val stopped = ShizukuAccess(running = false, allowed = false)
    private val notAllowed = ShizukuAccess(running = true, allowed = false)
    private val allowed = ShizukuAccess(running = true, allowed = true)

    @Test fun pollsForLogAccessWithEitherMethod() {
        assertTrue(LogGrant(logs = false, stopped).needsPoll(GrantMethod.ADB))
        assertTrue(LogGrant(logs = false, allowed).needsPoll(GrantMethod.SHIZUKU))
        assertTrue(LogGrant(logs = false, stopped).needsPoll(null))
    }

    @Test fun theComputerMethodIsDoneWithoutShizuku() {
        val grant = LogGrant(logs = true, notAllowed)
        assertTrue(grant.isDone(GrantMethod.ADB))
        assertFalse(grant.needsPoll(GrantMethod.ADB))
    }

    @Test fun theShizukuMethodPollsUntilShizukuAllowsTheApp() {
        val waiting = LogGrant(logs = true, notAllowed)
        assertFalse(waiting.isDone(GrantMethod.SHIZUKU))
        assertTrue(waiting.needsPoll(GrantMethod.SHIZUKU))

        val done = LogGrant(logs = true, allowed)
        assertTrue(done.isDone(GrantMethod.SHIZUKU))
        assertFalse(done.needsPoll(GrantMethod.SHIZUKU))
    }

    @Test fun aUsableShizukuIsEnoughWithoutThePermission() {
        for (method in GrantMethod.entries + null) {
            assertTrue("$method", LogGrant(logs = false, allowed).isDone(method))
            assertFalse("$method", LogGrant(logs = false, notAllowed).isDone(method))
            assertFalse("$method", LogGrant(logs = false, stopped).isDone(method))
        }
        assertTrue(LogGrant(logs = false, allowed).onlyShizuku)
        assertFalse(LogGrant(logs = true, allowed).onlyShizuku)
    }

    @Test fun doesNotPollForShizukuToStart() {
        val grant = LogGrant(logs = true, stopped)
        assertFalse(grant.isDone(GrantMethod.SHIZUKU))
        assertFalse(grant.needsPoll(GrantMethod.SHIZUKU))
    }

    @Test fun setupFollowsShizukuUntilTheUserPicksAMethod() {
        assertEquals(GrantMethod.ADB, setupMethod(picked = null, saved = null, shizukuRunning = false))
        assertEquals(GrantMethod.SHIZUKU, setupMethod(picked = null, saved = null, shizukuRunning = true))
        for (running in listOf(true, false)) for (method in GrantMethod.entries) {
            assertEquals(method, setupMethod(picked = null, saved = method, running))
            for (saved in GrantMethod.entries + null) assertEquals(method, setupMethod(picked = method, saved, running))
        }
    }
}
