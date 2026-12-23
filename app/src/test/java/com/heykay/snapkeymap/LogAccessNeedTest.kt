package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Test

class LogAccessNeedTest {
    private val methods = GrantMethod.entries + null

    private fun need(permission: Boolean, running: Boolean, allowed: Boolean, method: GrantMethod?) =
        logAccessNeed(permission, ShizukuAccess(running, allowed), method)

    @Test fun thePermissionIsEnoughWhateverShizukuDoes() {
        for (running in listOf(false, true)) for (allowed in listOf(false, true)) for (method in methods) {
            assertEquals("$running $allowed $method", LogAccessNeed.NONE, need(true, running, allowed, method))
        }
    }

    @Test fun aRunningAndAllowedShizukuIsEnoughWithoutThePermission() {
        for (method in methods) assertEquals("$method", LogAccessNeed.NONE, need(false, true, true, method))
    }

    @Test fun someoneWhoSetUpWithShizukuIsToldWhatShizukuNeeds() {
        assertEquals(LogAccessNeed.ALLOW_SHIZUKU, need(false, true, false, GrantMethod.SHIZUKU))
        assertEquals(LogAccessNeed.START_SHIZUKU, need(false, false, false, GrantMethod.SHIZUKU))
        assertEquals(LogAccessNeed.START_SHIZUKU, need(false, false, true, GrantMethod.SHIZUKU))
    }

    @Test fun everyoneElseIsAskedForThePermissionNotForShizuku() {
        for (method in listOf(GrantMethod.ADB, null)) {
            assertEquals(LogAccessNeed.GRANT, need(false, true, false, method))
            assertEquals(LogAccessNeed.GRANT, need(false, false, false, method))
            assertEquals(LogAccessNeed.GRANT, need(false, false, true, method))
        }
    }

    @Test fun withThePermissionALocalReaderTakesOverWhenShizukuFails() {
        assertEquals(LogSource.SHIZUKU, nextLogSource(true, shizukuUsable = true, localTurn = false))
        assertEquals(LogSource.LOCAL, nextLogSource(true, shizukuUsable = true, localTurn = true))
        assertEquals(LogSource.LOCAL, nextLogSource(true, shizukuUsable = false, localTurn = false))
        assertEquals(LogSource.LOCAL, nextLogSource(true, shizukuUsable = false, localTurn = true))
    }

    @Test fun withoutThePermissionOnlyShizukuIsEverRead() {
        for (localTurn in listOf(false, true)) {
            assertEquals(LogSource.SHIZUKU, nextLogSource(false, shizukuUsable = true, localTurn))
            assertEquals(null, nextLogSource(false, shizukuUsable = false, localTurn))
        }
    }
}
