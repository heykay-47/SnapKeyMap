package com.heykay.snapkeymap

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessNeedTest {
    @Test
    fun asksWhenUnlockedAndNotDismissed() {
        AccessNeed.entries.forEach {
            assertTrue(asksForAccess(it, locked = false, notNow = emptySet(), dontAsk = emptySet()))
        }
    }

    @Test
    fun lockedPhoneGetsTheToast() {
        assertFalse(asksForAccess(AccessNeed.DO_NOT_DISTURB, locked = true, notNow = emptySet(), dontAsk = emptySet()))
    }

    @Test
    fun notNowAndDontAskAgainHideOnlyThatNeed() {
        val other = setOf(AccessNeed.SERVICE)
        assertFalse(asksForAccess(AccessNeed.SERVICE, locked = false, notNow = other, dontAsk = emptySet()))
        assertFalse(asksForAccess(AccessNeed.SERVICE, locked = false, notNow = emptySet(), dontAsk = other))
        assertTrue(asksForAccess(AccessNeed.DO_NOT_DISTURB, locked = false, notNow = other, dontAsk = other))
    }
}
