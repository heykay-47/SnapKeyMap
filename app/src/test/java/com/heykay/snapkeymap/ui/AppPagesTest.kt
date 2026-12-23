package com.heykay.snapkeymap.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppPagesTest {
    @Test fun firstPresentationStartsAtIntro() {
        assertEquals("intro", initialAppRoute(introSeen = false))
    }

    @Test fun reopeningAfterPresentationStartsAtHome() {
        assertEquals("home", initialAppRoute(introSeen = true))
    }

    @Test fun backReturnsToThePageThatOpenedIt() {
        val fromSettings = listOf("home").opened("home", "settings").opened("settings", "learn")
        assertEquals(listOf("home", "settings"), fromSettings.closed("learn"))

        val fromStatusCard = listOf("home").opened("home", "learn")
        assertEquals(listOf("home"), fromStatusCard.closed("learn"))
    }

    @Test fun aSecondTapOnTheSameRowOpensOnePage() {
        val pages = listOf("home").opened("home", "settings")
        assertEquals(pages, pages.opened("home", "settings"))
        assertEquals(pages, pages.opened("home", "help"))
    }

    @Test fun aSecondTapOnBackClosesOnePage() {
        val pages = listOf("home", "settings", "themes").closed("themes")
        assertEquals(listOf("home", "settings"), pages)
        assertEquals(pages, pages.closed("themes"))
    }

    @Test fun teachingOpensOverThePageOnScreenAndBackReturnsToIt() {
        // Setup shows in place of Home, so it is the first of these too.
        val open = listOf(
            listOf("home"), listOf("intro"), listOf("home", "settings", "themes"), listOf("home", "pick:SINGLE"),
        )
        for (pages in open) {
            assertEquals("learn", pages.teaching().last())
            assertEquals(pages, pages.teaching().closed("learn"))
        }
    }

    @Test fun teachingThatIsAlreadyOpenStays() {
        val pages = listOf("home", "settings", "learn")
        assertEquals(pages, pages.teaching())
    }

    @Test fun homeNeverCloses() {
        assertEquals(listOf("home"), listOf("home").closed("home"))
    }
}
