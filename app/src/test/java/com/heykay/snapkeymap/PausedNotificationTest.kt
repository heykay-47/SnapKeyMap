package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PausedNotificationTest {
    private val taught = Config(logSignature = KeySignature("SomeTag", "key pressed", "1000"))

    private fun notifies(
        config: Config = taught, permission: Boolean = true, precise: Boolean = false,
        access: LogAccess = LogAccess.OFF, asking: Boolean = false,
    ) = shouldNotifyPaused(config, permission, precise, access, asking)

    @Test fun staysQuietWhileTheAppIsAskingForLogAccess() {
        LogAccess.entries.forEach { assertFalse("$it", notifies(access = it, asking = true)) }
    }

    @Test fun tellsTheUserOnceAskingEndedWithoutAccess() {
        LogAccess.entries.forEach { assertEquals("$it", it != LogAccess.FULL, notifies(access = it)) }
    }

    @Test fun staysQuietWhenDetectionWorksOrIsNotExpected() {
        assertTrue(notifies())
        assertFalse(notifies(precise = true))
        assertFalse(notifies(permission = false))
        assertFalse(notifies(config = taught.copy(enabled = false)))
        assertFalse(notifies(config = Config()))
        assertFalse(notifies(config = Config(keyEvent = LearnedKey(142, 88))))
    }
}
