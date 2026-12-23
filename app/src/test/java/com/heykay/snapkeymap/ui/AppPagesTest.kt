package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.ActionPlace
import com.heykay.snapkeymap.Gesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test fun eachGestureAndPlaceHasItsOwnPage() {
        val places = listOf(
            ActionPlace.InProfile("default"), ActionPlace.InProfile("app:lock-screen"), ActionPlace.LockScreen,
            ActionPlace.ScreenOff, ActionPlace.InProfile("screen-off"),
            ActionPlace.App("com.example.camera"), ActionPlace.App("com.example.lock_screen"),
        )
        val picks = Gesture.entries.flatMap { gesture -> places.map { gesture to it } }
        val routes = picks.map { (gesture, place) -> pickRoute(gesture, place) }
        assertEquals(picks, routes.map(::pickedIn))
        assertEquals(picks.size, routes.toSet().size)
        for (route in listOf("home", "settings", "log-access")) assertNull(pickedIn(route))
        assertNull("Saved by version 1.3", pickedIn("pick:SINGLE"))
    }

    @Test fun eachAppRuleHasItsOwnPage() {
        assertEquals("com.example.camera", appRuleIn(appRuleRoute("com.example.camera")))
        for (route in listOf("home", "app-rules", "add-app-rule", "pick:SINGLE:app:com.example.camera")) {
            assertNull(route, appRuleIn(route))
        }
        assertNull(pickedIn(appRuleRoute("com.example.camera")))
    }

    @Test fun eachProfileHasItsOwnPage() {
        assertEquals("night", profileIn(profileRoute("night")))
        for (route in listOf("profiles", "profile-schedule", pickRoute(Gesture.SINGLE, ActionPlace.InProfile("night")))) {
            assertNull(route, profileIn(route))
        }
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

    @Test fun theWidgetOpensHomeOrProfilesFromAnyPage() {
        for (pages in listOf(listOf("home"), listOf("home", "settings", "profiles", "profile:night"), listOf("home", "learn"))) {
            assertEquals(listOf("home"), pages.showing(PageRequest.HOME))
            assertEquals(listOf("home", "settings", "profiles"), pages.showing(PageRequest.PROFILES))
        }
        for (request in PageRequest.entries) assertEquals(listOf("intro"), listOf("intro").showing(request))
    }

    @Test fun homeNeverCloses() {
        assertEquals(listOf("home"), listOf("home").closed("home"))
    }
}
