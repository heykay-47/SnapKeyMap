package com.heykay.snapkeymap

import com.heykay.snapkeymap.ui.HomeDialog
import com.heykay.snapkeymap.ui.homeDialogs
import com.heykay.snapkeymap.ui.whatsNewText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigStoreTest {
    @Test
    fun releaseGapIsClampedOnSaveAndLoad() {
        val prefs = FakePreferences(mapOf("setup_complete" to true, "release_gap" to 60_000L))
        val store = ConfigStore(prefs) { false }
        assertEquals(450L, store.config.value.releaseGapMs)
        store.update { it.copy(releaseGapMs = 1L) }
        assertEquals(150L, store.config.value.releaseGapMs)
        assertEquals(150L, ConfigStore(prefs) { false }.config.value.releaseGapMs)
    }

    @Test
    fun themeAndAccessPromptChoicesSurviveAReload() {
        val prefs = FakePreferences()
        ConfigStore(prefs) { false }.update {
            it.copy(
                theme = ThemeMode.DARK,
                themeColors = ThemeColors.AMBER,
                pureBlack = true,
                playFeeAskSeen = true,
                dontAskAccess = setOf(AccessNeed.SERVICE),
            )
        }

        val reloaded = ConfigStore(prefs) { false }.config.value

        assertEquals(ThemeMode.DARK, reloaded.theme)
        assertEquals(ThemeColors.AMBER, reloaded.themeColors)
        assertTrue(reloaded.pureBlack)
        assertTrue(reloaded.playFeeAskSeen)
        assertEquals(setOf(AccessNeed.SERVICE), reloaded.dontAskAccess)
    }

    @Test
    fun turningThemeAndAccessPromptChoicesOffAlsoSurvivesAReload() {
        val prefs = FakePreferences(mapOf(
            "setup_complete" to true,
            "theme_colors" to "GREEN",
            "pure_black" to true,
            "play_fee_ask_seen" to true,
            "dont_ask_access" to setOf("SERVICE", "DO_NOT_DISTURB"),
        ))
        ConfigStore(prefs) { false }.update {
            it.copy(themeColors = ThemeColors.WALLPAPER, pureBlack = false, dontAskAccess = emptySet())
        }

        val reloaded = ConfigStore(prefs) { false }.config.value

        assertEquals(ThemeColors.WALLPAPER, reloaded.themeColors)
        assertFalse(reloaded.pureBlack)
        assertTrue(reloaded.playFeeAskSeen)
        assertEquals(emptySet<AccessNeed>(), reloaded.dontAskAccess)
    }

    @Test
    fun unknownStoredThemeColoursAndAccessNamesLoadAsDefaults() {
        val prefs = FakePreferences(mapOf(
            "setup_complete" to true,
            "theme_colors" to "UNKNOWN",
            "dont_ask_access" to setOf("SERVICE", "CAMERA"),
        ))

        val loaded = ConfigStore(prefs) { false }.config.value

        assertEquals(ThemeColors.WALLPAPER, loaded.themeColors)
        assertEquals(setOf(AccessNeed.SERVICE), loaded.dontAskAccess)
    }

    @Test
    fun freshInstallHasNoWhatsNewButAnUpgradeFromAnOlderVersionDoes() {
        val fresh = ConfigStore(FakePreferences(emptyMap()), installedVersionCode = 10200) { false }.config.value
        assertEquals(emptyList<HomeDialog>(), homeDialogs(fresh.copy(playFeeAskSeen = true), 10200, hasNotes = true))

        val upgraded = ConfigStore(FakePreferences(), installedVersionCode = 10200) { false }.config.value
        assertEquals(listOf(HomeDialog.WHATS_NEW), homeDialogs(upgraded.copy(playFeeAskSeen = true), 10200, hasNotes = true))
    }

    @Test
    fun theLockNoteOpensWhatsNewOnItsOwnOrTogetherWithTheReleaseNotes() {
        val seen = Config(playFeeAskSeen = true, whatsNewSeenVersionCode = 10400)
        val due = seen.copy(lockNoteDue = true)
        val updated = due.copy(whatsNewSeenVersionCode = 10300)
        fun text(config: Config, notes: String?) = whatsNewText(config, 10400, notes, lockNote = "Lock")

        for (hasNotes in listOf(true, false)) {
            assertEquals(emptyList<HomeDialog>(), homeDialogs(seen, 10400, hasNotes))
            assertEquals(listOf(HomeDialog.WHATS_NEW), homeDialogs(due, 10400, hasNotes))
            assertEquals(listOf(HomeDialog.WHATS_NEW), homeDialogs(updated, 10400, hasNotes))
        }
        assertEquals("Lock\n\nNotes", text(updated, "Notes"))
        assertEquals("Lock", text(updated, null))
        assertEquals("Lock", text(due, "Notes"))
        assertEquals("Notes", text(updated.copy(lockNoteDue = false), "Notes"))
    }

    @Test
    fun seenVersionSurvivesReload() {
        val prefs = FakePreferences()
        ConfigStore(prefs, installedVersionCode = 10300) { false }.update { it.copy(whatsNewSeenVersionCode = 10300) }
        assertEquals(10300, ConfigStore(prefs, installedVersionCode = 10300) { false }.config.value.whatsNewSeenVersionCode)
    }

    @Test
    fun oppoActionStartsUnmarkedAlsoAfterAnUpdateAndTheMarkSurvivesAReload() {
        assertFalse(ConfigStore(FakePreferences(emptyMap())) { false }.config.value.oppoActionMarkedDone)
        val prefs = FakePreferences()
        val store = ConfigStore(prefs) { false }
        assertFalse(store.config.value.oppoActionMarkedDone)

        store.update { it.copy(oppoActionMarkedDone = true) }

        assertTrue(ConfigStore(prefs) { false }.config.value.oppoActionMarkedDone)
    }

    @Test
    fun vibrationsSurviveAReload() {
        val prefs = FakePreferences()
        val store = ConfigStore(prefs) { false }
        store.update {
            it.copy(
                gestureVibrations = it.gestureVibrations + (Gesture.DOUBLE to VibrationChoice.Off),
                ringerVibrations = it.ringerVibrations + (RingerMode.SILENT to VibrationChoice.Preset(VibrationPattern.CLICK)),
            )
        }

        val reloaded = ConfigStore(prefs) { false }.config.value

        assertEquals(store.config.value, reloaded)
        assertEquals(VibrationChoice.Off, reloaded.vibration(Gesture.DOUBLE))
        assertEquals(VibrationChoice.Preset(VibrationPattern.CLICK), reloaded.vibration(RingerMode.SILENT))
    }

    @Test
    fun unknownOrMissingStoredVibrationsLoadAsDefaults() {
        val prefs = FakePreferences(mapOf(
            "setup_complete" to true,
            "vibration_DOUBLE" to """{"type":"custom","timings":[0,40]}""",
            "ringer_vibration_SILENT" to """{"type":"preset","pattern":"WOBBLE"}""",
        ))

        val loaded = ConfigStore(prefs) { false }.config.value

        assertEquals(DEFAULT_GESTURE_VIBRATIONS, loaded.gestureVibrations)
        assertEquals(DEFAULT_RINGER_VIBRATIONS, loaded.ringerVibrations)
    }
}
