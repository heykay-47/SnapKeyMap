package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionSettingsStorageTest {
    /** Preferences as version 1.3.0 saves them. */
    private val version13 = mapOf(
        "setup_complete" to true,
        "enabled" to true,
        "action_SINGLE" to """{"type":"device","action":"CAMERA"}""",
        "action_DOUBLE" to """{"type":"app","package":"com.example.app","name":"Example app"}""",
        "action_LONG" to """{"type":"ringer","modes":["RING","SILENT"]}""",
        "action_TAP_HOLD" to """{"type":"none"}""",
        "unlocked_only" to setOf("DOUBLE", "TAP_HOLD"),
        "paused_apps" to setOf("com.example.paused", "com.example.game"),
        "ringer_presets" to """[["RING","VIBRATE","SILENT"]]""",
        "hold_ms" to 800L,
    )
    private val version13Keys =
        listOf("action_SINGLE", "action_DOUBLE", "action_LONG", "action_TAP_HOLD", "unlocked_only", "paused_apps")

    private fun load(prefs: FakePreferences) = ConfigStore(prefs) { false }.config.value

    private fun assertVersion13Settings(config: Config) {
        assertEquals(SnapAction.Device(DeviceAction.CAMERA), config.action(Gesture.SINGLE))
        assertEquals(SnapAction.OpenApp("com.example.app", "Example app"), config.action(Gesture.DOUBLE))
        assertEquals(SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.SILENT)), config.action(Gesture.LONG))
        assertEquals(SnapAction.NoAction, config.action(Gesture.TAP_HOLD))
        assertEquals(SnapAction.NoAction, config.action(Gesture.TRIPLE))
        assertEquals(1, config.profiles.size)
        assertEquals(
            mapOf(Gesture.DOUBLE to SnapAction.NoAction, Gesture.TAP_HOLD to SnapAction.NoAction),
            config.lockScreenActions,
        )
        assertEquals(
            mapOf("com.example.paused" to AppRule.Pause, "com.example.game" to AppRule.Pause),
            config.appRules,
        )
        assertEquals(emptyMap<Gesture, SnapAction>(), config.screenOffActions)
        assertEquals(null, config.schedule)
        assertEquals(800L, config.holdMs)
        assertTrue(listOf(RingerMode.RING, RingerMode.SILENT) in config.ringerPresets)
    }

    @Test
    fun version13SettingsKeepTheirMeaning() {
        assertVersion13Settings(load(FakePreferences(version13)))
    }

    @Test
    fun loadingVersion13SettingsAgainBeforeAnythingIsSavedGivesTheSameResult() {
        val prefs = FakePreferences(version13)
        val first = load(prefs)
        assertEquals(version13, prefs.getAll())
        assertEquals(first, load(prefs))
    }

    @Test
    fun theFirstSaveReplacesTheVersion13KeysInOneWrite() {
        val prefs = FakePreferences(version13)
        ConfigStore(prefs) { false }.update { it.copy(showConfirmations = false) }

        assertEquals(1, prefs.applies)
        version13Keys.forEach { assertFalse(it, prefs.contains(it)) }
        assertVersion13Settings(load(prefs))
        assertFalse(load(prefs).showConfirmations)
    }

    @Test
    fun aFailedFirstSaveLeavesTheVersion13Settings() {
        val prefs = FakePreferences(version13)
        prefs.outcomes += CommitOutcome.FALSE
        assertFalse(ConfigStore(prefs) { false }.updateConfirmed { it.withAction(Gesture.SINGLE, SnapAction.NoAction) })
        assertEquals(version13, prefs.getAll())
        assertVersion13Settings(load(prefs))
    }

    @Test
    fun version13KeysLeftBehindAreIgnoredOnceTheNewOnesExist() {
        val prefs = FakePreferences(version13)
        ConfigStore(prefs) { false }.update {
            it.withAction(Gesture.SINGLE, SnapAction.NoAction).copy(appRules = emptyMap())
                .withAction(Gesture.DOUBLE, null, ActionPlace.LockScreen)
        }
        prefs.edit().putString("action_SINGLE", version13.getValue("action_SINGLE") as String)
            .putStringSet("paused_apps", mutableSetOf("com.example.paused")).apply()

        val config = load(prefs)
        assertEquals(SnapAction.NoAction, config.action(Gesture.SINGLE))
        assertEquals(emptyMap<String, AppRule>(), config.appRules)
        assertEquals(mapOf(Gesture.TAP_HOLD to SnapAction.NoAction), config.lockScreenActions)
    }

    @Test
    fun aFreshInstallStartsWithTheFlashlightOnPress() {
        val config = load(FakePreferences(emptyMap()))
        assertEquals(SnapAction.Device(DeviceAction.FLASHLIGHT), config.action(Gesture.SINGLE))
        assertEquals(emptyMap<Gesture, SnapAction>(), config.lockScreenActions)
        assertEquals(emptyMap<String, AppRule>(), config.appRules)
    }

    @Test
    fun allActionSettingsSurviveAReload() {
        val prefs = FakePreferences()
        val store = ConfigStore(prefs) { false }
        store.update {
            it.copy(
                profiles = it.profiles + Profile("night", "Night", mapOf(Gesture.TRIPLE to SnapAction.NoAction)),
                activeProfileId = "night",
                schedule = ProfileSchedule("default", 22 * 60, 7 * 60, enabled = false),
                lockScreenActions = mapOf(
                    Gesture.SINGLE to SnapAction.Device(DeviceAction.STOPWATCH), Gesture.DOUBLE to SnapAction.Timer(90),
                    Gesture.TRIPLE to SnapAction.TaskerTask("Lights on"), Gesture.LONG to SnapAction.Flashlight(25),
                    Gesture.TAP_HOLD to SnapAction.SendBroadcast(
                        "com.example.LIGHTS_ON", SnapAction.SendBroadcast.App("com.arlosoft.macrodroid", "MacroDroid"),
                    ),
                ),
                screenOffActions = mapOf(Gesture.LONG to SnapAction.OpenApp("com.example.maps", "Maps", leaveWhenInFront = true)),
                appRules = mapOf(
                    "com.example.camera" to AppRule.Use(mapOf(Gesture.DOUBLE to SnapAction.OpenLink("https://example.com"))),
                    "com.example.paused" to AppRule.Pause,
                ),
            )
        }
        assertEquals("night", store.config.value.activeProfileId)
        assertEquals(store.config.value, load(prefs))

        store.update { it.copy(schedule = null) }
        assertEquals(null, load(prefs).schedule)
    }

    @Test
    fun aMissingActiveOrScheduledProfileIsRepairedOnSaveAndLoad() {
        val prefs = FakePreferences()
        val store = ConfigStore(prefs) { false }
        store.update {
            it.copy(
                profiles = listOf(Profile("a", "  Work\n", emptyMap()), Profile("a", "Copy", emptyMap()), Profile("b", "", emptyMap())),
                activeProfileId = "gone",
                schedule = ProfileSchedule("gone", 0, 60),
            )
        }
        assertEquals(listOf("Work", "Profile"), store.config.value.profiles.map { it.name })
        assertEquals("a", store.config.value.activeProfileId)
        assertEquals(null, store.config.value.schedule)

        store.update { it.copy(profiles = emptyList()) }
        assertEquals(Config().profiles, store.config.value.profiles)

        prefs.edit().putString("profiles", "not json").putString("schedule", """{"profile":"a","startMinute":9999,"endMinute":0}""").apply()
        assertEquals(Config().profiles, load(prefs).profiles)
        assertEquals(null, load(prefs).schedule)
    }

    @Test
    fun anUnreadableActionLoadsAsDoNothingInsteadOfFallingThrough() {
        val prefs = FakePreferences()
        ConfigStore(prefs) { false }.update { it }
        prefs.edit().putString("lock_screen_actions", """{"SINGLE":{"type":"future"},"QUADRUPLE":{"type":"none"}}""").apply()
        assertEquals(mapOf(Gesture.SINGLE to SnapAction.NoAction), load(prefs).lockScreenActions)
    }

    @Test
    fun pausingAnAppLeavesOtherSettingsAlone() {
        val rule = AppRule.Use(mapOf(Gesture.SINGLE to SnapAction.NoAction))
        val config = Config(appRules = mapOf("com.example.camera" to rule))
        val changed = config.withPaused("com.example.game", true)
        assertEquals(setOf("com.example.game"), changed.pausedApps)
        assertEquals(config, changed.withPaused("com.example.game", false))
        assertEquals("Only a pause can be ended", changed, changed.withPaused("com.example.camera", false))
        assertEquals(mapOf("com.example.game" to AppRule.Pause), changed.withoutAppRule("com.example.camera").appRules)
    }

    @Test
    fun anAppRuleIsWrittenClearedAndSwitchedOnlyInItsApp() {
        val flashlight = SnapAction.Device(DeviceAction.FLASHLIGHT)
        val camera = ActionPlace.App("com.example.camera")
        val prefs = FakePreferences(version13)
        val store = ConfigStore(prefs) { false }
        val paused = store.config.value.appRules
        fun after(change: (Config) -> Config): Map<String, AppRule> {
            store.update(change)
            assertEquals(store.config.value, load(prefs))
            return store.config.value.appRules
        }

        val one = mapOf<Gesture, SnapAction>(Gesture.SINGLE to flashlight)
        assertEquals(paused + ("com.example.camera" to AppRule.Use(one)), after { it.withAction(Gesture.SINGLE, flashlight, camera) })
        assertEquals(flashlight, store.config.value.actionAt(Gesture.SINGLE, camera))
        assertEquals(null, store.config.value.actionAt(Gesture.SINGLE, ActionPlace.App("com.example.other")))
        assertEquals(
            paused + ("com.example.camera" to AppRule.Use(one + (Gesture.DOUBLE to SnapAction.NoAction))),
            after { it.withAction(Gesture.DOUBLE, SnapAction.NoAction, camera) },
        )
        assertEquals(paused + ("com.example.camera" to AppRule.Use(one)), after { it.withAction(Gesture.DOUBLE, null, camera) })
        assertEquals("The last action takes the rule with it", paused, after { it.withAction(Gesture.SINGLE, null, camera) })

        after { it.withAction(Gesture.SINGLE, flashlight, camera) }
        val nowPaused = paused + ("com.example.camera" to AppRule.Pause)
        assertEquals(nowPaused, after { it.withPaused("com.example.camera", true) })
        assertEquals("Same action keeps the pause", nowPaused, after { it.withAction(Gesture.SINGLE, null, camera) })
        assertEquals(paused, after { it.withPaused("com.example.camera", false) })
    }

    @Test
    fun anAppRuleThatChangesNothingIsNotKept() {
        val store = ConfigStore(FakePreferences(emptyMap())) { false }
        store.update { it.copy(appRules = mapOf("com.example.camera" to AppRule.Use(emptyMap()), "com.example.game" to AppRule.Pause)) }
        assertEquals(mapOf("com.example.game" to AppRule.Pause), store.config.value.appRules)
    }

    @Test
    fun anActionIsSetAndClearedOnlyInItsPlaceAndSurvivesAReload() {
        val camera = SnapAction.Device(DeviceAction.CAMERA)
        val flashlight = SnapAction.Device(DeviceAction.FLASHLIGHT)
        val before = Config(
            profiles = listOf(
                Profile("default", "Default", mapOf(Gesture.SINGLE to camera, Gesture.LONG to camera)),
                Profile("night", "Night", mapOf(Gesture.SINGLE to camera)),
            ),
            lockScreenActions = mapOf(Gesture.LONG to flashlight),
            screenOffActions = mapOf(Gesture.SINGLE to camera),
            appRules = mapOf("com.example.camera" to AppRule.Use(mapOf(Gesture.SINGLE to camera))),
        )
        val prefs = FakePreferences()
        val store = ConfigStore(prefs) { false }
        fun afterSetting(action: SnapAction?, place: ActionPlace): Config {
            store.update { before.withAction(Gesture.SINGLE, action, place) }
            return load(prefs).also { assertEquals(store.config.value, it) }
        }
        fun assertOnlyChanged(expected: Config, actual: Config) {
            assertEquals(expected.profiles, actual.profiles)
            assertEquals(expected.lockScreenActions, actual.lockScreenActions)
            assertEquals(expected.screenOffActions, actual.screenOffActions)
            assertEquals(expected.appRules, actual.appRules)
        }

        for (action in listOf(SnapAction.NoAction, flashlight, SnapAction.Timer(60))) {
            val locked = afterSetting(action, ActionPlace.LockScreen)
            assertOnlyChanged(before.copy(lockScreenActions = mapOf(Gesture.LONG to flashlight, Gesture.SINGLE to action)), locked)
            assertEquals(action, locked.actionAt(Gesture.SINGLE, ActionPlace.LockScreen))
            assertOnlyChanged(before, locked.withAction(Gesture.SINGLE, null, ActionPlace.LockScreen))

            val screenOff = afterSetting(action, ActionPlace.ScreenOff)
            assertOnlyChanged(before.copy(screenOffActions = mapOf(Gesture.SINGLE to action)), screenOff)
            assertEquals(action, screenOff.actionAt(Gesture.SINGLE, ActionPlace.ScreenOff))
            assertOnlyChanged(before.copy(screenOffActions = emptyMap()), afterSetting(null, ActionPlace.ScreenOff))

            val normal = afterSetting(action, ActionPlace.InProfile("default"))
            assertOnlyChanged(before.withActions(mapOf(Gesture.SINGLE to action, Gesture.LONG to camera)), normal)
            assertEquals(null, normal.actionAt(Gesture.SINGLE, ActionPlace.LockScreen))
        }
        assertEquals(SnapAction.NoAction, afterSetting(null, ActionPlace.InProfile("default")).actionAt(Gesture.SINGLE, ActionPlace.InProfile("default")))
    }

    @Test
    fun homeShowsALockScreenActionOnlyWhenItDiffers() {
        val flashlight = SnapAction.Device(DeviceAction.FLASHLIGHT)
        val config = Config().withActions(mapOf(Gesture.SINGLE to flashlight))
        fun shown(gesture: Gesture, action: SnapAction?) =
            config.withAction(gesture, action, ActionPlace.LockScreen).differentLockScreenAction(gesture)

        assertEquals(null, shown(Gesture.SINGLE, null))
        assertEquals(null, shown(Gesture.SINGLE, flashlight))
        assertEquals(SnapAction.NoAction, shown(Gesture.SINGLE, SnapAction.NoAction))
        assertEquals(null, shown(Gesture.DOUBLE, SnapAction.NoAction))
        assertEquals(flashlight, shown(Gesture.DOUBLE, flashlight))
    }

    @Test
    fun homeShowsAScreenOffActionOnlyWhenItDiffersFromWhatWouldRunOtherwise() {
        val flashlight = SnapAction.Device(DeviceAction.FLASHLIGHT)
        val camera = SnapAction.Device(DeviceAction.CAMERA)
        val config = Config().withActions(mapOf(Gesture.SINGLE to flashlight))
        fun shown(screenOff: SnapAction?, locked: SnapAction? = null) = config
            .withAction(Gesture.SINGLE, locked, ActionPlace.LockScreen)
            .withAction(Gesture.SINGLE, screenOff, ActionPlace.ScreenOff).differentScreenOffAction(Gesture.SINGLE)

        assertEquals(null, shown(null))
        assertEquals(null, shown(null, locked = camera))
        assertEquals(null, shown(flashlight))
        assertEquals(null, shown(flashlight, locked = flashlight))
        assertEquals(camera, shown(camera))
        assertEquals(SnapAction.NoAction, shown(SnapAction.NoAction))
        assertEquals("Unlike on the lock screen", flashlight, shown(flashlight, locked = SnapAction.NoAction))
        assertEquals("Unlike while unlocked", camera, shown(camera, locked = camera))
        assertEquals(null, config.withAction(Gesture.DOUBLE, SnapAction.NoAction, ActionPlace.ScreenOff)
            .differentScreenOffAction(Gesture.DOUBLE))
    }

    @Test
    fun theLockNoteIsDueOnceAndOnlyForPeopleWhoHadUsedTheLock() {
        val neverUsed = version13 - "unlocked_only" + ("unlock_hint_shown" to false)
        assertFalse(load(FakePreferences(emptyMap())).lockNoteDue)
        assertFalse(load(FakePreferences(neverUsed)).lockNoteDue)
        assertFalse(load(FakePreferences(neverUsed + ("unlocked_only" to emptySet<String>()))).lockNoteDue)
        assertTrue("Used, then turned off again", load(FakePreferences(neverUsed + ("unlock_hint_shown" to true))).lockNoteDue)
        assertTrue("Restored from a backup", load(FakePreferences(neverUsed + ("unlocked_only" to setOf("DOUBLE")))).lockNoteDue)

        val prefs = FakePreferences(version13 + ("unlock_hint_shown" to true))
        val store = ConfigStore(prefs) { false }
        store.update { it.copy(showConfirmations = false) }
        assertTrue("Another change must not lose it", load(prefs).lockNoteDue)
        store.update { it.copy(lockNoteDue = false) }
        assertFalse(load(prefs).lockNoteDue)
    }

    @Test
    fun choosingDoNothingOnTheLockScreenInThisVersionMakesNoNoteDue() {
        val prefs = FakePreferences(emptyMap())
        ConfigStore(prefs) { false }.update { it.withAction(Gesture.SINGLE, SnapAction.NoAction, ActionPlace.LockScreen) }
        assertFalse(load(prefs).lockNoteDue)
    }
}
