package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PausedNotificationTest {
    private val taught = Config(logSignature = KeySignature("SomeTag", "key pressed", "1000"))

    private fun notifies(
        config: Config = taught, need: LogAccessNeed = LogAccessNeed.NONE, precise: Boolean = false,
        access: LogAccess = LogAccess.OFF, asking: Boolean = false,
    ) = shouldNotifyPaused(config, need, precise, access, asking)

    @Test fun staysQuietWhileTheAppIsAskingForLogAccess() {
        LogAccess.entries.forEach { assertFalse("$it", notifies(access = it, asking = true)) }
    }

    @Test fun tellsTheUserOnceAskingEndedWithoutAccess() {
        LogAccess.entries.forEach { assertEquals("$it", it != LogAccess.FULL, notifies(access = it)) }
    }

    @Test fun tellsSomeoneWhoReliesOnShizukuThatItStopped() {
        assertTrue(notifies(need = LogAccessNeed.START_SHIZUKU))
        assertTrue(notifies(need = LogAccessNeed.ALLOW_SHIZUKU))
    }

    @Test fun staysQuietWhenDetectionWorksOrIsNotExpected() {
        assertTrue(notifies())
        assertFalse(notifies(precise = true))
        assertFalse(notifies(need = LogAccessNeed.GRANT))
        assertFalse(notifies(config = taught.copy(enabled = false)))
        assertFalse(notifies(config = Config()))
        assertFalse(notifies(config = Config(keyEvent = LearnedKey(142, 88))))
    }
}
