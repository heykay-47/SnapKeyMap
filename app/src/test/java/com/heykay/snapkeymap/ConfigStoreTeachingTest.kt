package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigStoreTeachingTest {
    @Test
    fun falseAndThrowingCommitRestorePreferenceMemoryAndKeepCandidateForExplicitRetry() {
        for (failure in listOf(CommitOutcome.FALSE, CommitOutcome.THROW)) {
            val prefs = FakePreferences()
            val store = ConfigStore(prefs) { false }
            val session = readySession()
            val old = store.config.value
            val snapshot = prefs.getAll()
            val publishedDuringCommit = mutableListOf<Config>()
            val stateDuringCommit = mutableListOf<TeachingState>()
            prefs.outcomes.addAll(listOf(failure, CommitOutcome.FALSE))
            prefs.duringCommit = {
                publishedDuringCommit += store.config.value
                stateDuringCommit += session.state
            }
            assertFalse(session.save { store.updateConfirmed(it::applyTo) })
            assertTrue(session.state is TeachingState.SaveFailed)
            assertEquals(old, store.config.value)
            assertEquals(snapshot, prefs.getAll())
            assertEquals(old, ConfigStore(prefs) { false }.config.value)
            assertEquals(listOf(old, old), publishedDuringCommit)
            assertTrue(stateDuringCommit.all { it is TeachingState.Ready })
            assertEquals(0, prefs.applies)
            assertEquals(2, prefs.commits)

            prefs.duringCommit = null
            store.update { it.copy(theme = ThemeMode.DARK, appRules = mapOf("current.app" to AppRule.Pause), holdMs = 900) }
            val current = store.config.value
            prefs.duringCommit = {
                publishedDuringCommit += store.config.value
                stateDuringCommit += session.state
            }
            assertTrue(session.save { store.updateConfirmed(it::applyTo) })
            assertEquals(TeachingState.Closed, session.state)
            assertEquals(current.copy(keyEvent = LearnedKey(142, 88)), store.config.value)
            assertEquals(store.config.value, ConfigStore(prefs) { false }.config.value)
            assertEquals(prefs.getAll(), prefs.disk)
            assertEquals(listOf(old, old, current), publishedDuringCommit)
            assertTrue(stateDuringCommit.last() is TeachingState.SaveFailed)
            assertFalse(session.save { store.updateConfirmed(it::applyTo) })
            assertEquals(3, prefs.commits)
            assertEquals(1, prefs.applies)
        }
    }

    @Test
    fun cancelAfterFailedProductionSaveKeepsOldConfigAndCannotRetry() {
        val prefs = FakePreferences()
        val store = ConfigStore(prefs) { false }
        val old = store.config.value
        val snapshot = prefs.getAll()
        val session = readySession()
        prefs.outcomes += CommitOutcome.FALSE
        assertFalse(session.save { store.updateConfirmed(it::applyTo) })
        session.cancel()
        assertFalse(session.save { store.updateConfirmed(it::applyTo) })
        assertEquals(TeachingState.Closed, session.state)
        assertEquals(old, store.config.value)
        assertEquals(snapshot, prefs.getAll())
        assertEquals(2, prefs.commits)
    }

    @Test
    fun failedProductionSaveKeepsMatchingAndRequiredAccessChecksActive() {
        for (collision in listOf(false, true)) {
            val prefs = FakePreferences()
            val store = ConfigStore(prefs) { false }
            val old = store.config.value
            val session = readySession()
            prefs.outcomes += CommitOutcome.THROW
            assertFalse(session.save { store.updateConfirmed(it::applyTo) })
            if (collision) session.observe(KeySample.Accessibility(142, 88, false), 30000)
            else session.accessChanged(TeachingAccess(false, true, true))
            if (collision) assertTrue((session.state as TeachingState.Candidate).seenAgain)
            else assertEquals(TeachingState.Failed(TeachingFailure.ACCESS_LOST), session.state)
            assertFalse(session.save { store.updateConfirmed(it::applyTo) })
            assertEquals(old, store.config.value)
            assertEquals(2, prefs.commits)
        }
    }

    @Test
    fun ordinaryUpdateStillPublishesAndUsesApplyWithoutAConfirmedCommit() {
        val prefs = FakePreferences()
        val store = ConfigStore(prefs) { false }
        store.update { it.copy(theme = ThemeMode.DARK, holdMs = 5000) }
        assertEquals(ThemeMode.DARK, store.config.value.theme)
        assertEquals(1200L, store.config.value.holdMs)
        assertEquals("DARK", prefs.getString("theme", null))
        assertEquals(1, prefs.applies)
        assertEquals(0, prefs.commits)
    }

    private fun readySession() = TeachingSession(TeachingAccess(true, false, false)).apply {
        listOf(7000L, 11000L, 15000L, 18200L).forEach {
            observe(KeySample.Accessibility(142, 88, true), it)
        }
        capture(0L..5000L, listOf(6000L..9000L, 10000L..13000L, 14000L..17000L), 18000L..21500L)
        beginCheck(23000)
        observe(KeySample.Accessibility(25, 114, true), 24000)
        observe(KeySample.Accessibility(25, 114, false), 24100)
        finishCheck(23000 + TeachingSession.CHECK_MS + TeachingSession.SETTLE_MS)
        assertTrue(state is TeachingState.Ready)
    }
}
