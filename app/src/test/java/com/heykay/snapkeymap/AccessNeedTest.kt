package com.heykay.snapkeymap

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessNeedTest {
    @Test
    fun asksWhenUnlockedAndNotDismissed() {
        AccessNeed.entries.forEach {
            assertTrue(asksForAccess(it, locked = false, screenOn = true, notNow = emptySet(), dontAsk = emptySet()))
        }
    }

    @Test
    fun noDialogOpensWhereNobodySeesIt() {
        for ((locked, screenOn) in listOf(true to true, true to false, false to false)) assertFalse(
            asksForAccess(AccessNeed.DO_NOT_DISTURB, locked, screenOn, notNow = emptySet(), dontAsk = emptySet()),
        )
    }

    @Test
    fun notNowAndDontAskAgainHideOnlyThatNeed() {
        val other = setOf(AccessNeed.SERVICE)
        assertFalse(asksForAccess(AccessNeed.SERVICE, locked = false, screenOn = true, notNow = other, dontAsk = emptySet()))
        assertFalse(asksForAccess(AccessNeed.SERVICE, locked = false, screenOn = true, notNow = emptySet(), dontAsk = other))
        assertTrue(asksForAccess(AccessNeed.DO_NOT_DISTURB, locked = false, screenOn = true, notNow = other, dontAsk = other))
    }
}
