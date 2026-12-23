package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A key without explicit edges counts as released only releaseGapMs after its last line, so a hold must last longer. */
class LogHoldTimeTest {
    private val repeating = KeySignature("OtherKey", "pressed #", "1000")
    private val oplus =
        KeySignature("KEYLOG_OplusKeyEventUtil", "should not notify undefined keys in restrict listen mode", "1000")
    private val shortHold = Config(logSignature = repeating, releaseGapMs = 450, holdMs = 300)

    /** The gesture for a press whose last line comes [lastLineMs] after its first. */
    private fun Config.gesture(lastLineMs: Long): List<Gesture> {
        val clock = TestClock()
        val gestures = mutableListOf<Gesture>()
        val detector = GestureDetector(clock::schedule, clock::cancel, { logHoldMs }, gestures::add).apply { wantsLong = true }
        detector.down()
        clock.advanceTo(lastLineMs + releaseGapMs)
        detector.up()
        clock.advanceTo(10_000)
        return gestures
    }

    private fun assertTellsPressFromHold(config: Config) {
        assertEquals(listOf(Gesture.SINGLE), config.gesture(lastLineMs = 0))
        assertEquals(listOf(Gesture.LONG), config.gesture(lastLineMs = 2000))
    }

    @Test
    fun savedSettingsTellAPressFromAHold() {
        val prefs = FakePreferences(mapOf(
            "setup_complete" to true, "log_tag" to "OtherKey", "log_message" to "pressed #", "log_uid" to "1000",
            "release_gap" to 450L, "hold_ms" to 300L,
        ))
        assertTellsPressFromHold(ConfigStore(prefs) { true }.config.value)
    }

    @Test
    fun restoredBackupTellsAPressFromAHold() {
        val backup = (parseBackup(backupToJson(shortHold)) as BackupResult.Ok).backup
        val store = ConfigStore(FakePreferences()) { true }
        store.update(backup::applyTo)
        assertTellsPressFromHold(store.config.value)
    }

    @Test
    fun newlyTaughtKeyTellsAPressFromAHoldWithTheOldHoldTime() {
        val learned = LearnResult.LogLineFound(repeating, holdRepeats = true, releaseGapMs = 450)
        val store = ConfigStore(FakePreferences()) { true }
        store.update { it.copy(holdMs = 300) }
        store.update(TeachingSession.LearnedKeyPatch(learned)::applyTo)
        assertTellsPressFromHold(store.config.value)
    }

    @Test
    fun everyHoldTimeTheSliderOffersTellsAPressFromAHold() {
        for (gap in RELEASE_GAP_RANGE_MS) {
            val config = shortHold.copy(releaseGapMs = gap)
            assertEquals(0L, config.minShownHoldMs % 25)
            for (hold in config.minShownHoldMs..1200L step 25) assertTellsPressFromHold(config.copy(holdMs = hold))
        }
    }

    @Test
    fun holdTimesThatAlreadyWorkedStayTheSame() {
        for (gap in RELEASE_GAP_RANGE_MS) for (hold in 300L..1200L step 25) {
            val config = shortHold.copy(releaseGapMs = gap, holdMs = hold)
            if (hold > gap) {
                assertEquals(hold, config.logHoldMs)
                assertEquals(hold, config.shownHoldMs)
            }
        }
    }

    @Test
    fun keysWithExplicitEdgesKeepTheShortHold() {
        for (config in listOf(shortHold.copy(logSignature = oplus), shortHold.copy(logSignature = null))) {
            assertEquals(300L, config.logHoldMs)
            assertEquals(300L, config.shownHoldMs)
            assertEquals(300L, config.minShownHoldMs)
        }
    }

    @Test
    fun preciseInputAndKeyEventsKeepTheirHoldTimeInTheTimingDialog() {
        val precise = shortHold.copy(inputKey = InputKey("BTN_TRIGGER_HAPPY32"))
        for (config in listOf(precise, shortHold.copy(keyEvent = LearnedKey(0, 735)))) {
            assertEquals(300L, config.shownHoldMs)
            assertEquals(300L, config.minShownHoldMs)
        }
        // Log detection still takes over when Shizuku stops.
        assertTellsPressFromHold(precise)
    }

    @Test
    fun timingShowsTheHoldTimeThatIsUsed() {
        assertTrue(shortHold.shownHoldMs > shortHold.holdMs)
        assertEquals(shortHold.logHoldMs, shortHold.shownHoldMs)
        assertEquals(shortHold.minShownHoldMs, shortHold.shownHoldMs)
    }
}
