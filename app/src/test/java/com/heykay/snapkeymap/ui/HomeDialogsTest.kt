package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.Config
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeDialogsTest {
    private val asked = Config(playFeeAskSeen = true, whatsNewSeenVersionCode = 10200)

    @Test fun updateShowsWhatsNew() {
        assertEquals(listOf(HomeDialog.WHATS_NEW), homeDialogs(asked, 10201, hasNotes = true))
    }

    @Test fun sameVersionShowsNothing() {
        assertEquals(emptyList<HomeDialog>(), homeDialogs(asked, 10200, hasNotes = true))
    }

    @Test fun updateWithoutNotesShowsNothing() {
        assertEquals(emptyList<HomeDialog>(), homeDialogs(asked, 10201, hasNotes = false))
    }

    @Test fun playFeeAskGoesBeforeWhatsNew() {
        assertEquals(
            listOf(HomeDialog.PLAY_FEE, HomeDialog.WHATS_NEW),
            homeDialogs(asked.copy(playFeeAskSeen = false), 10201, hasNotes = true),
        )
    }

    @Test fun playFeeAskAloneShowsWithoutAnUpdate() {
        assertEquals(listOf(HomeDialog.PLAY_FEE), homeDialogs(asked.copy(playFeeAskSeen = false), 10200, hasNotes = true))
    }

    @Test fun downgradeShowsNothing() {
        assertEquals(emptyList<HomeDialog>(), homeDialogs(asked, 10100, hasNotes = true))
    }
}
