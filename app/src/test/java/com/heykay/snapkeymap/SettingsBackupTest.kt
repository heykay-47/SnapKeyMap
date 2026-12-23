package com.heykay.snapkeymap

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {
    private val ringSilent = listOf(RingerMode.RING, RingerMode.SILENT)
    private val vibrateRing = listOf(RingerMode.VIBRATE, RingerMode.RING)
    private val source = Config(
        enabled = false,
        showConfirmations = false,
        lockNoteDue = true,
        profiles = listOf(
            Profile("default", "Default", mapOf(
                Gesture.SINGLE to SnapAction.OpenApp("com.example.app", "Example app"),
                Gesture.DOUBLE to SnapAction.CallContact("+123456789", "Example contact"),
                Gesture.LONG to SnapAction.Ringer(ringSilent),
                Gesture.TAP_HOLD to SnapAction.OpenLink("https://example.com/path?q=backup"),
            )),
            Profile("night", "Night", mapOf(
                Gesture.SINGLE to SnapAction.NoAction,
                Gesture.TRIPLE to SnapAction.Device(DeviceAction.DO_NOT_DISTURB),
            )),
        ),
        schedule = ProfileSchedule("night", 22 * 60, 7 * 60),
        lockScreenActions = mapOf(
            Gesture.SINGLE to SnapAction.Device(DeviceAction.FLASHLIGHT),
            Gesture.DOUBLE to SnapAction.NoAction,
        ),
        screenOffActions = mapOf(Gesture.LONG to SnapAction.Device(DeviceAction.PLAY_PAUSE)),
        appRules = mapOf(
            "com.example.paused" to AppRule.Pause,
            "com.example.camera" to AppRule.Use(mapOf(Gesture.SINGLE to SnapAction.Device(DeviceAction.SCREENSHOT))),
        ),
        ringerPresets = listOf(vibrateRing, ringSilent),
        gestureVibrations = DEFAULT_GESTURE_VIBRATIONS + mapOf(
            Gesture.SINGLE to VibrationChoice.Off,
            Gesture.LONG to VibrationChoice.Preset(VibrationPattern.DOUBLE_CLICK),
        ),
        ringerVibrations = DEFAULT_RINGER_VIBRATIONS + (RingerMode.VIBRATE to VibrationChoice.Preset(VibrationPattern.CLICK)),
        keyEvent = LearnedKey(317, 759),
        inputKey = InputKey("KEY_F24"),
        logSignature = KeySignature("ExampleKey", "keyCode=# down", "1000"),
        logKeyCode = "317",
        holdRepeats = false,
        releaseGapMs = 420L,
        doublePressWindowMs = 500L,
        holdMs = 900L,
        theme = ThemeMode.DARK,
        themeColors = ThemeColors.AMBER,
        pureBlack = true,
        setupComplete = true,
        introSeen = true,
        playFeeAskSeen = true,
        oppoActionMarkedDone = true,
        whatsNewSeenVersionCode = 10300,
        grantMethod = GrantMethod.SHIZUKU,
        setupSkipped = setOf(SetupPage.BATTERY, SetupPage.NOTIFICATIONS),
        dontAskAccess = setOf(AccessNeed.DO_NOT_DISTURB, AccessNeed.SERVICE),
    )

    @Test
    fun roundTripRestoresAllBackedUpFieldsAndPreservesCurrentSetupState() {
        val current = Config(
            enabled = false,
            setupComplete = true,
            introSeen = true,
            grantMethod = GrantMethod.ADB,
            setupSkipped = setOf(SetupPage.NOTIFICATIONS),
            lockNoteDue = true,
            dontAskAccess = setOf(AccessNeed.SERVICE),
            playFeeAskSeen = false,
            whatsNewSeenVersionCode = 10200,
        )
        val actionKinds = listOf(
            SnapAction.NoAction,
            SnapAction.OpenApp("com.example.missing", "Missing app"),
            SnapAction.OpenApp("com.example.missing", "Missing app", leaveWhenInFront = true),
            SnapAction.OpenShortcut("intent:#Intent;action=example;end", "Example shortcut"),
            SnapAction.OpenLink("https://example.com"),
            SnapAction.CallContact("+987654321", "Another contact"),
            SnapAction.Device(DeviceAction.SCREENSHOT),
            SnapAction.Ringer(vibrateRing),
        )
        actionKinds.forEach { action ->
            val original = source.withAction(Gesture.SINGLE, action)
            val backup = parsed(backupToJson(original))
            listOf(Config(), current).forEach { destination ->
                assertEquals(original.copy(
                    enabled = destination.enabled,
                    setupComplete = destination.setupComplete,
                    introSeen = destination.introSeen,
                    grantMethod = destination.grantMethod,
                    setupSkipped = destination.setupSkipped,
                    lockNoteDue = destination.lockNoteDue,
                    dontAskAccess = destination.dontAskAccess,
                    playFeeAskSeen = destination.playFeeAskSeen,
                    oppoActionMarkedDone = destination.oppoActionMarkedDone,
                    whatsNewSeenVersionCode = destination.whatsNewSeenVersionCode,
                ), backup.applyTo(destination))
            }
        }
    }

    @Test
    fun nullLearnedKeyFieldsAndSparseActionsRoundTrip() {
        val defaults = Config()
        assertEquals(defaults, parsed(backupToJson(defaults)).applyTo(source).copy(
            enabled = defaults.enabled,
            setupComplete = defaults.setupComplete,
            introSeen = defaults.introSeen,
            grantMethod = defaults.grantMethod,
            setupSkipped = defaults.setupSkipped,
            lockNoteDue = defaults.lockNoteDue,
            dontAskAccess = defaults.dontAskAccess,
            playFeeAskSeen = defaults.playFeeAskSeen,
            oppoActionMarkedDone = defaults.oppoActionMarkedDone,
            whatsNewSeenVersionCode = defaults.whatsNewSeenVersionCode,
        ))
    }

    @Test
    fun themeColoursAndPureBlackDefaultWhenAbsentOrUnknown() {
        val older = parsed(json().apply {
            remove("themeColors")
            remove("pureBlack")
        }.toString()).applyTo(source)
        assertEquals(ThemeColors.WALLPAPER, older.themeColors)
        assertFalse(older.pureBlack)
        assertEquals(ThemeMode.DARK, older.theme)

        val unknown = parsed(json().put("themeColors", "UNKNOWN").toString()).applyTo(source)
        assertEquals(ThemeColors.WALLPAPER, unknown.themeColors)
        assertTrue(unknown.pureBlack)
    }

    @Test
    fun rejectsPureBlackThatIsNotABoolean() {
        assertRejected(json().put("pureBlack", "true").toString())
    }

    @Test
    fun rejectsThemeColoursThatAreNotText() {
        listOf(5, true, JSONObject.NULL, JSONArray(listOf("AMBER"))).forEach { value ->
            assertRejected(json().put("themeColors", value).toString())
        }
    }

    @Test
    fun newerVersionHasAnActionableError() {
        assertEquals(
            BackupResult.Error("This backup is from a newer SnapKey Map. Update the app first."),
            parseBackup("""{"format":3}"""),
        )
    }

    @Test
    fun rejectsMalformedTextAndMissingOrNonIntegerFormat() {
        listOf("not json", "", "[]", "{}", "{\"format\":", backupToJson(source) + " trailing").forEach(::assertRejected)
        listOf("1", 1.5, true, JSONObject.NULL).forEach { format ->
            assertRejected(json().put("format", format).toString())
        }
        assertRejected(json().put("format", 0).toString())
        assertRejected(json().apply { remove("format") }.toString())
    }

    @Test
    fun rejectsUnknownGesturesEnumsAndActionKinds() {
        assertRejected(json().apply {
            activeActions().put("QUADRUPLE", JSONObject(SnapAction.NoAction.toJson()))
        }.toString())
        assertRejected(json().put("theme", "UNKNOWN").toString())
        assertRejected(json().apply {
            activeActions().put("SINGLE", JSONObject().put("type", "unknown"))
        }.toString())
        assertRejected(json().apply {
            activeActions().put("SINGLE", JSONObject().put("type", "device").put("action", "UNKNOWN"))
        }.toString())
    }

    @Test
    fun rejectsInvalidRingerPresetsAndActionsWithoutApplyingAnything() {
        listOf(
            listOf("RING", "UNKNOWN"),
            listOf("RING", "RING"),
            listOf("RING"),
            emptyList(),
        ).forEach { modes ->
            assertRejected(json().put("ringerPresets", JSONArray().put(JSONArray(modes))).toString())
            assertRejected(json().apply {
                activeActions().put("LONG", JSONObject().put("type", "ringer").put("modes", JSONArray(modes)))
            }.toString())
        }
    }

    @Test
    fun rejectsWrongFieldTypesInsteadOfCoercingThem() {
        assertRejected(json().put("showConfirmations", "false").toString())
        assertRejected(json().put("holdMs", "900").toString())
        assertRejected(json().apply { getJSONObject("key").getJSONObject("keyEvent").put("keyCode", 2147483648L) }.toString())
        assertRejected(json().apply { getJSONObject("key").remove("inputKey") }.toString())
        assertRejected(json().apply { activeActions().getJSONObject("DOUBLE").put("number", 123) }.toString())
        assertRejected(json().apply { activeActions().getJSONObject("SINGLE").put("leaveWhenInFront", "true") }.toString())
    }

    @Test
    fun vibrationsDefaultWhenAbsentOrUnknown() {
        val old = parsed(json().apply {
            remove("gestureVibrations")
            remove("ringerVibrations")
        }.toString()).applyTo(source)
        assertEquals(DEFAULT_GESTURE_VIBRATIONS, old.gestureVibrations)
        assertEquals(DEFAULT_RINGER_VIBRATIONS, old.ringerVibrations)

        val partial = parsed(json().apply {
            getJSONObject("gestureVibrations").remove("SINGLE")
            getJSONObject("ringerVibrations").remove("VIBRATE")
        }.toString()).applyTo(source)
        assertEquals(DEFAULT_GESTURE_VIBRATION, partial.vibration(Gesture.SINGLE))
        assertEquals(VibrationChoice.Preset(VibrationPattern.DOUBLE_CLICK), partial.vibration(Gesture.LONG))
        assertEquals(RingerMode.VIBRATE.defaultVibrationChoice, partial.vibration(RingerMode.VIBRATE))

        val unknown = parsed(json().apply {
            getJSONObject("gestureVibrations").put("SINGLE", JSONObject().put("type", "preset").put("pattern", "WOBBLE"))
            getJSONObject("ringerVibrations").put("VIBRATE", JSONObject().put("type", "custom").put("timings", JSONArray(listOf(0, 40))))
        }.toString()).applyTo(source)
        assertEquals(DEFAULT_GESTURE_VIBRATION, unknown.vibration(Gesture.SINGLE))
        assertEquals(VibrationChoice.Preset(VibrationPattern.DOUBLE_CLICK), unknown.vibration(Gesture.LONG))
        assertEquals(RingerMode.VIBRATE.defaultVibrationChoice, unknown.vibration(RingerMode.VIBRATE))
    }

    @Test
    fun rejectsVibrationsForUnknownGesturesOrModesAndOfTheWrongType() {
        assertRejected(json().apply {
            getJSONObject("gestureVibrations").put("QUADRUPLE", JSONObject(VibrationChoice.Off.toJson()))
        }.toString())
        assertRejected(json().apply {
            getJSONObject("ringerVibrations").put("LOUD", JSONObject(VibrationChoice.Off.toJson()))
        }.toString())
        assertRejected(json().apply { getJSONObject("ringerVibrations").put("RING", "Off") }.toString())
        assertRejected(json().apply { getJSONObject("gestureVibrations").put("SINGLE", JSONObject().put("pattern", "TICK")) }.toString())
        assertRejected(json().apply { getJSONObject("gestureVibrations").put("SINGLE", JSONObject().put("type", 5)) }.toString())
        listOf(5, true, JSONObject.NULL, JSONArray()).forEach { value ->
            assertRejected(json().put("gestureVibrations", value).toString())
        }
    }

    @Test
    fun presetsIncludeAssignedModesWithoutDuplicates() {
        val backup = parsed(json().put("ringerPresets", JSONArray(ringerPresetsToJson(listOf(vibrateRing, vibrateRing)))).toString())
        assertEquals(listOf(vibrateRing, ringSilent), backup.applyTo(Config()).ringerPresets)
        val empty = parsed(json().put("ringerPresets", JSONArray()).toString())
        assertEquals(DEFAULT_RINGER_PRESETS + listOf(ringSilent), empty.applyTo(Config()).ringerPresets)
    }

    @Test
    fun logUidUsesTheExistingNormalization() {
        val backup = parsed(json().apply { getJSONObject("key").getJSONObject("logSignature").put("uid", "system") }.toString())
        assertEquals("1000", backup.applyTo(Config()).logSignature?.uid)
    }

    @Test
    fun jsonUsesNestedObjectsAndExcludesSetupAndPermissionState() {
        val json = json()
        assertTrue(json.activeActions().get("SINGLE") is JSONObject)
        assertTrue(json.get("ringerPresets") is JSONArray)
        listOf("enabled", "setupComplete", "introSeen", "grantMethod", "setupSkipped", "lockNoteDue", "playFeeAskSeen", "oppoActionMarkedDone", "whatsNewSeenVersionCode", "dontAskAccess").forEach {
            assertFalse("Backup must not contain $it", json.has(it))
            assertFalse("Key must not contain $it", json.getJSONObject("key").has(it))
        }
    }

    @Test
    fun restoreKeepsThisPhonesPlayFeeAskState() {
        val backup = parsed(backupToJson(source.copy(playFeeAskSeen = true)))
        assertFalse(backup.applyTo(Config(playFeeAskSeen = false)).playFeeAskSeen)
        assertTrue(backup.applyTo(Config(playFeeAskSeen = true)).playFeeAskSeen)
    }

    @Test
    fun restoreKeepsThisPhonesWhatsNewState() {
        val backup = parsed(backupToJson(source.copy(whatsNewSeenVersionCode = 10300)))
        assertEquals(10200, backup.applyTo(Config(whatsNewSeenVersionCode = 10200)).whatsNewSeenVersionCode)
    }

    @Test
    fun releaseGapOutsideTheTeachingRangeIsClamped() {
        mapOf(-1L to 150L, 0L to 150L, 149L to 150L, 300L to 300L, 451L to 450L, Long.MAX_VALUE to 450L).forEach { (stored, expected) ->
            val backup = parsed(json().apply { getJSONObject("key").put("releaseGapMs", stored) }.toString())
            assertEquals(expected, backup.applyTo(Config()).releaseGapMs)
        }
    }

    @Test
    fun refusesShortcutsIntoSnapKeyMapItself() {
        listOf(
            "intent:#Intent;component=com.heykay.snapkeymap/.ui.AccessActivity;end",
            "intent:#Intent;action=android.intent.action.MAIN;package=com.heykay.snapkeymap;end",
            "intent:#Intent;component=com.heykay.snapkeymap%2F.MainActivity;end",
            "intent:#Intent;package=com.example.other;component=com.heykay.snapkeymap/.MainActivity;end",
        ).forEach { uri ->
            val result = parseBackup(json().apply {
                activeActions().put("SINGLE", JSONObject(SnapAction.OpenShortcut(uri, "Weather").toJson()))
            }.toString())
            assertTrue("Expected $uri to be refused, got $result", result is BackupResult.Error)
            assertTrue((result as BackupResult.Error).message.contains("SnapKey Map itself"))
        }
        parsed(json().apply {
            activeActions().put("SINGLE", JSONObject(
                SnapAction.OpenShortcut("intent:#Intent;component=com.heykay.snapkeymapper/.Main;end", "Other").toJson(),
            ))
        }.toString())
    }

    @Test
    fun refusesUnsafeLinkSchemes() {
        fun withLink(url: String) = json().apply {
            activeActions().put("SINGLE", JSONObject(SnapAction.OpenLink(url).toJson()))
        }.toString()

        listOf(
            "javascript:alert(1)",
            "JavaScript:alert(1)",
            " javascript:alert(1)",
            "data:text/html,example",
            "file:///sdcard/example.html",
            "intent:#Intent;component=com.example/.Main;end",
            "android-app://com.example",
        ).forEach { url ->
            val result = parseBackup(withLink(url))
            assertTrue("Expected $url to be refused, got $result", result is BackupResult.Error)
            assertTrue((result as BackupResult.Error).message.contains("unsafe type of link"))
        }
        listOf(
            "https://example.com/javascript:page",
            "sms:+123456789",
            "spotify:track:example",
            "homeassistant://navigate/lovelace/0",
        ).forEach { url ->
            assertEquals(SnapAction.OpenLink(url), parsed(withLink(url)).applyTo(Config()).action(Gesture.SINGLE))
        }
    }

    @Test
    fun summaryShowsWhatEachGestureOpens() {
        val backup = parsed(backupToJson(Config().withActions(mapOf(
            Gesture.SINGLE to SnapAction.OpenApp("com.example.app", "Example app"),
            Gesture.DOUBLE to SnapAction.CallContact("+123456789", "Example contact"),
            Gesture.LONG to SnapAction.OpenShortcut(
                "intent:#Intent;action=example;component=com.example.maps/.RouteActivity;end", "Route home",
            ),
            Gesture.TAP_HOLD to SnapAction.OpenLink("sms:+123456789"),
        ))))
        assertEquals(
            listOf(
                "Press" to "Open Example app (com.example.app)",
                "Double press" to "Call Example contact (+123456789)",
                "Triple press" to "Do nothing",
                "Press & hold" to "Route home (com.example.maps/.RouteActivity)",
                "Tap, then hold" to "Open sms:+123456789",
            ),
            backup.actionSummary(EnglishTexts),
        )
        val sparse = parsed(backupToJson(Config().withActions(mapOf(
            Gesture.SINGLE to SnapAction.OpenShortcut("intent:#Intent;package=com.example.tasker;end", "Task"),
            Gesture.DOUBLE to SnapAction.OpenShortcut("intent:#Intent;action=example;end", "Example"),
        ))))
        assertEquals(
            listOf(
                "Press" to "Task (com.example.tasker)",
                "Double press" to "Example (intent:#Intent;action=example;end)",
                "Triple press" to "Do nothing",
                "Press & hold" to "Do nothing",
                "Tap, then hold" to "Do nothing",
            ),
            sparse.actionSummary(EnglishTexts),
        )
    }

    @Test
    fun summaryShowsActionsAssignedOutsideTheActiveProfile() {
        assertEquals(
            listOf(
                "Press on the lock screen" to "Flashlight on / off",
                "Press & hold with the screen off" to "Play / pause",
                "Press in com.example.camera" to "Take a screenshot",
                "Paused in" to "com.example.paused",
                "Triple press in the Night Profile" to "Do Not Disturb on / off",
            ),
            parsed(backupToJson(source)).actionSummary(EnglishTexts).drop(Gesture.entries.size),
        )
        val nothing = source.withAction(Gesture.DOUBLE, SnapAction.NoAction, ActionPlace.App("com.example.camera"))
        assertTrue(("Double press in com.example.camera" to "Do nothing") in parsed(backupToJson(nothing)).actionSummary(EnglishTexts))
        val triple = source.withAction(Gesture.TRIPLE, SnapAction.OpenLink("https://example.com/3"))
        assertTrue(("Triple press" to "Open https://example.com/3") in parsed(backupToJson(triple)).actionSummary(EnglishTexts))
    }

    @Test
    fun theProfileSummarySaysWhichIsActiveAndWhenAnotherTakesOver() {
        fun summary(config: Config) = parsed(backupToJson(config)).profileSummary(EnglishTexts) { "minute $it" }
        assertEquals(
            listOf("Active Profile" to "Default", "Schedule" to "Night, minute 1320 to minute 420"), summary(source),
        )
        assertEquals("Off", summary(source.withScheduleOn(false)).last().second)
        assertEquals(emptyList<Pair<String, String>>(), summary(source.withoutProfile("night")))
        assertEquals(emptyList<Pair<String, String>>(), parsed(FORMAT_1).profileSummary(EnglishTexts) { "$it" })
    }

    @Test
    fun anAppToOpenOrLeaveIsRestoredAndListedInEveryPlace() {
        val actions = mapOf<Gesture, SnapAction>(
            Gesture.SINGLE to SnapAction.OpenApp("com.example.maps", "Maps", leaveWhenInFront = true),
        )
        val original = Config(
            profiles = listOf(Profile("default", "Default", actions), Profile("night", "Night", actions)),
            lockScreenActions = actions,
            screenOffActions = actions,
            appRules = mapOf("com.example.camera" to AppRule.Use(actions)),
        )
        val backup = parsed(backupToJson(original))
        assertEquals(original, backup.applyTo(Config()))
        assertEquals(
            listOf("", " on the lock screen", " with the screen off", " in com.example.camera", " in the Night Profile")
                .map { "Press$it" to "Open or leave Maps (com.example.maps)" },
            backup.actionSummary(EnglishTexts).filter { it.second != "Do nothing" },
        )
    }

    @Test
    fun stopwatchAndTimerAreRestoredAndListedInEveryPlace() {
        val actions = mapOf(
            Gesture.SINGLE to SnapAction.Device(DeviceAction.STOPWATCH),
            Gesture.DOUBLE to SnapAction.Timer(90),
        )
        val original = Config(
            profiles = listOf(Profile("default", "Default", actions), Profile("night", "Night", actions)),
            lockScreenActions = actions,
            screenOffActions = actions,
            appRules = mapOf("com.example.camera" to AppRule.Use(actions)),
        )
        val backup = parsed(backupToJson(original))
        assertEquals(original, backup.applyTo(Config()))
        assertEquals(
            listOf("", " on the lock screen", " with the screen off", " in com.example.camera", " in the Night Profile")
                .flatMap { listOf("Press$it" to "Stopwatch start / stop", "Double press$it" to "Timer for 1 minute 30 seconds") },
            backup.actionSummary(EnglishTexts).filter { it.second != "Do nothing" },
        )
    }

    @Test
    fun phoneSwitchesAreRestoredAndListedInEveryPlace() {
        val actions = mapOf(
            Gesture.SINGLE to SnapAction.Device(DeviceAction.WIFI),
            Gesture.DOUBLE to SnapAction.Device(DeviceAction.AIRPLANE_MODE),
        )
        val original = Config(
            profiles = listOf(Profile("default", "Default", actions), Profile("night", "Night", actions)),
            lockScreenActions = actions,
            screenOffActions = actions,
            appRules = mapOf("com.example.camera" to AppRule.Use(actions)),
        )
        val backup = parsed(backupToJson(original))
        assertEquals(original, backup.applyTo(Config()))
        assertEquals(
            listOf("", " on the lock screen", " with the screen off", " in com.example.camera", " in the Night Profile")
                .flatMap { listOf("Press$it" to "Wi-Fi on / off", "Double press$it" to "Airplane mode on / off") },
            backup.actionSummary(EnglishTexts).filter { it.second != "Do nothing" },
        )
    }

    @Test
    fun aTaskerTaskIsRestoredAndListedInEveryPlace() {
        val actions = mapOf<Gesture, SnapAction>(Gesture.SINGLE to SnapAction.TaskerTask("Lights on"))
        val original = Config(
            profiles = listOf(Profile("default", "Default", actions), Profile("night", "Night", actions)),
            lockScreenActions = actions,
            screenOffActions = actions,
            appRules = mapOf("com.example.camera" to AppRule.Use(actions)),
        )
        val backup = parsed(backupToJson(original))
        assertEquals(original, backup.applyTo(Config()))
        assertEquals(
            listOf("", " on the lock screen", " with the screen off", " in com.example.camera", " in the Night Profile")
                .map { "Press$it" to "Tasker: Lights on" },
            backup.actionSummary(EnglishTexts).filter { it.second != "Do nothing" },
        )
    }

    @Test
    fun aBroadcastIsRestoredAndListedWithItsPackageInEveryPlace() {
        val actions = mapOf<Gesture, SnapAction>(
            Gesture.SINGLE to SnapAction.SendBroadcast(
                "com.example.LIGHTS_ON", SnapAction.SendBroadcast.App("com.arlosoft.macrodroid", "MacroDroid"),
            ),
            Gesture.DOUBLE to SnapAction.SendBroadcast("com.example.LIGHTS_OFF"),
        )
        val original = Config(
            profiles = listOf(Profile("default", "Default", actions), Profile("night", "Night", actions)),
            lockScreenActions = actions,
            screenOffActions = actions,
            appRules = mapOf("com.example.camera" to AppRule.Use(actions)),
        )
        val backup = parsed(backupToJson(original))
        assertEquals(original, backup.applyTo(Config()))
        assertEquals(
            listOf("", " on the lock screen", " with the screen off", " in com.example.camera", " in the Night Profile").flatMap {
                listOf(
                    "Press$it" to "Broadcast to MacroDroid: com.example.LIGHTS_ON (com.arlosoft.macrodroid)",
                    "Double press$it" to "Broadcast: com.example.LIGHTS_OFF",
                )
            },
            backup.actionSummary(EnglishTexts).filter { it.second != "Do nothing" },
        )
    }

    @Test
    fun refusesABroadcastThatTheAppCouldNotHaveSaved() {
        fun broadcast(action: Any) = JSONObject().put("type", "broadcast").put("action", action)
        val app = broadcast("com.example.LIGHTS_ON").put("name", "Lights")
        listOf(
            broadcast(""), broadcast(" a"), broadcast("a\nPress: Do nothing"), broadcast("a\u202Eb"),
            broadcast("a".repeat(201)), broadcast(5), broadcast(JSONObject.NULL),
            JSONObject(app.toString()).put("package", "com.heykay.snapkeymap"),
            JSONObject(app.toString()).put("package", "not a package"),
            JSONObject(app.toString()).put("package", JSONObject.NULL),
        ).forEach { action ->
            assertRejected(json().apply { activeActions().put("SINGLE", action) }.toString())
            assertRejected(json().apply { getJSONObject("lockScreenActions").put("SINGLE", action) }.toString())
        }
    }

    @Test
    fun aFlashlightBrightnessIsRestoredAndListedInEveryPlace() {
        val actions = mapOf<Gesture, SnapAction>(
            Gesture.SINGLE to SnapAction.Flashlight(2),
            Gesture.DOUBLE to SnapAction.Device(DeviceAction.FLASHLIGHT),
        )
        val original = Config(
            profiles = listOf(Profile("default", "Default", actions), Profile("night", "Night", actions)),
            lockScreenActions = actions,
            screenOffActions = actions,
            appRules = mapOf("com.example.camera" to AppRule.Use(actions)),
        )
        val backup = parsed(backupToJson(original))
        assertEquals(original, backup.applyTo(Config()))
        fun shown(levels: TorchLevels?) =
            backup.withBrightnessFor(levels).actionSummary(EnglishTexts).filter { it.second != "Do nothing" }
        fun everywhere(press: String) =
            listOf("", " on the lock screen", " with the screen off", " in com.example.camera", " in the Night Profile")
                .flatMap { listOf("Press$it" to press, "Double press$it" to "Flashlight on / off") }

        assertEquals(everywhere("Flashlight on / off, 2%"), shown(TorchLevels.of(45, 20)))
        assertEquals("Fewer levels", everywhere("Flashlight on / off, 25%"), shown(TorchLevels.of(4, 2)))
        assertEquals("No levels", everywhere("Flashlight on / off"), shown(null))
    }

    @Test
    fun refusesAFlashlightBrightnessThatIsOutOfRangeOrNotANumber() {
        listOf(0, -1, 101, 5_000_000_000L, 1.5, "50", JSONObject.NULL).forEach { percent ->
            val flashlight = JSONObject().put("type", "flashlight").put("percent", percent)
            assertRejected(json().apply { activeActions().put("SINGLE", flashlight) }.toString())
            assertRejected(json().apply { getJSONObject("lockScreenActions").put("SINGLE", flashlight) }.toString())
        }
    }

    @Test
    fun refusesATaskerTaskWithoutAUsableName() {
        listOf("", "  ", "a\nb", "a".repeat(201), 5, JSONObject.NULL).forEach { name ->
            val task = JSONObject().put("type", "tasker").put("task", name)
            assertRejected(json().apply { activeActions().put("SINGLE", task) }.toString())
            assertRejected(json().apply { getJSONObject("screenOffActions").put("SINGLE", task) }.toString())
        }
    }

    @Test
    fun refusesATimerLengthThatIsOutOfRangeOrNotANumber() {
        listOf(0, -1, 86_401, 5_000_000_000L, 1.5, "300", JSONObject.NULL).forEach { seconds ->
            val timer = JSONObject().put("type", "timer").put("seconds", seconds)
            assertRejected(json().apply { activeActions().put("SINGLE", timer) }.toString())
            assertRejected(json().apply { getJSONObject("lockScreenActions").put("SINGLE", timer) }.toString())
        }
    }

    @Test
    fun refusesAnUnsafeActionWhereverItIsAssigned() {
        val unsafe = mapOf(
            "unsafe type of link" to SnapAction.OpenLink("javascript:alert(1)"),
            "SnapKey Map itself" to
                SnapAction.OpenShortcut("intent:#Intent;component=com.heykay.snapkeymap/.MainActivity;end", "Weather"),
            "invalid package name" to SnapAction.OpenApp("not a package", "Weather"),
            "too long" to SnapAction.OpenLink("https://example.com/" + "a".repeat(32_000)),
        )
        unsafe.forEach { (reason, action) ->
            val actions = mapOf(Gesture.SINGLE to action)
            mapOf(
                " in the Default Profile" to source.withActions(actions),
                " in the Night Profile" to
                    source.copy(profiles = source.profiles.map { if (it.id == "night") it.copy(actions = actions) else it }),
                " on the lock screen" to source.copy(lockScreenActions = actions),
                " with the screen off" to source.copy(screenOffActions = actions),
                " in com.example.camera" to source.copy(appRules = mapOf("com.example.camera" to AppRule.Use(actions))),
            ).forEach { (place, config) ->
                val result = parseBackup(backupToJson(config))
                assertTrue("Expected $action$place to be refused", result is BackupResult.Error)
                val message = (result as BackupResult.Error).message
                assertTrue(message, message.contains(reason) && message.contains(place))
            }
        }
    }

    @Test
    fun refusesProfilesThatCannotExist() {
        fun withProfiles(change: JSONArray.() -> Unit) = json().apply { getJSONArray("profiles").change() }.toString()

        assertRejected(json().put("profiles", JSONArray()).toString())
        assertRejected(withProfiles { getJSONObject(1).put("id", "default") })
        assertRejected(withProfiles { getJSONObject(1).put("id", " ") })
        listOf("", " Night", "Night\nPress: Flashlight", "n".repeat(41)).forEach { name ->
            assertRejected(withProfiles { getJSONObject(1).put("name", name) })
        }
        fun extraProfiles(count: Int) = withProfiles {
            repeat(count) { put(JSONObject().put("id", "extra$it").put("name", "Extra").put("actions", JSONObject())) }
        }
        assertEquals(20, parsed(extraProfiles(18)).profiles.size)
        assertRejected(extraProfiles(19))
        assertRejected(json().put("activeProfile", "missing").toString())
        assertRejected(json().apply { remove("activeProfile") }.toString())
    }

    @Test
    fun refusesSchedulesOutsideTheDayOrForAMissingProfile() {
        fun withSchedule(profile: String, start: Any, end: Any, enabled: Any = true) = json().put(
            "schedule", JSONObject().put("profile", profile).put("startMinute", start).put("endMinute", end).put("enabled", enabled),
        ).toString()

        assertEquals(ProfileSchedule("night", 0, 1439), parsed(withSchedule("night", 0, 1439)).schedule)
        assertEquals(ProfileSchedule("night", 0, 60, enabled = false), parsed(withSchedule("night", 0, 60, false)).schedule)
        assertRejected(withSchedule("night", 0, 60, "yes"))
        assertRejected(withSchedule("night", -1, 60))
        assertRejected(withSchedule("night", 0, 1440))
        assertRejected(withSchedule("night", "22:00", 60))
        assertRejected(withSchedule("missing", 0, 60))
    }

    @Test
    fun refusesAppRulesForInvalidPackagesUnknownKindsOrTooManyApps() {
        fun withRule(packageName: String, rule: Any) =
            json().put("appRules", JSONObject().put(packageName, rule)).toString()
        val pause = JSONObject().put("type", "pause")

        listOf("", "camera", "com.example.", "com.example/.Main", "com.1example", "com." + "a".repeat(252)).forEach {
            assertRejected(withRule(it, pause))
        }
        assertRejected(withRule("com.example.app", JSONObject().put("type", "hide")))
        assertRejected(withRule("com.example.app", JSONObject().put("type", "use")))
        assertRejected(withRule("com.example.app", "pause"))
        fun rules(count: Int) = json().put("appRules", JSONObject().apply {
            repeat(count) { put("com.example.app$it", pause) }
        }).toString()
        assertEquals(1000, parsed(rules(1000)).appRules.size)
        assertRejected(rules(1001))
    }

    @Test
    fun refusesALearnedKeyThatIsNegativeOrTooLong() {
        fun withKey(change: JSONObject.() -> Unit) = json().apply { getJSONObject("key").change() }.toString()

        assertRejected(withKey { getJSONObject("keyEvent").put("keyCode", -1) })
        assertRejected(withKey { getJSONObject("logSignature").put("message", "m".repeat(5001)) })
        assertRejected(withKey { put("inputKey", "k".repeat(5001)) })
    }

    @Test
    fun format1RestoresWithItsVersion13Meaning() {
        val restored = parsed(FORMAT_1).applyTo(source)

        assertEquals("Open Example app", restored.action(Gesture.SINGLE).label(EnglishTexts))
        assertEquals(SnapAction.Ringer(ringSilent), restored.action(Gesture.LONG))
        assertEquals(SnapAction.NoAction, restored.action(Gesture.TAP_HOLD))
        assertEquals(1, restored.profiles.size)
        assertEquals(null, restored.schedule)
        assertEquals(mapOf(Gesture.DOUBLE to SnapAction.NoAction), restored.lockScreenActions)
        assertEquals(emptyMap<Gesture, SnapAction>(), restored.screenOffActions)
        assertEquals(mapOf("com.example.paused" to AppRule.Pause), restored.appRules)
        assertEquals(listOf(vibrateRing, ringSilent), restored.ringerPresets)
        assertEquals(DEFAULT_GESTURE_VIBRATIONS, restored.gestureVibrations)
        assertEquals(DEFAULT_RINGER_VIBRATIONS, restored.ringerVibrations)
        assertEquals(500L, restored.doublePressWindowMs)
        assertEquals(LearnedKey(317, 759), restored.keyEvent)
        val summary = parsed(FORMAT_1).actionSummary(EnglishTexts)
        assertEquals(Gesture.entries.map { it.englishName } + "Paused in", summary.map { it.first })
        assertEquals("com.example.paused", summary.last().second)
        assertTrue(("Triple press" to "Do nothing") in summary)
    }

    @Test
    fun format1RestoredThenBackedUpAsFormat2IsUnchanged() {
        val restored = parsed(FORMAT_1).applyTo(Config())
        val text = backupToJson(restored)
        assertEquals(2, JSONObject(text).getInt("format"))
        assertEquals(restored, parsed(text).applyTo(Config()))
    }

    @Test
    fun format1KeepsItsOwnChecks() {
        fun changed(change: JSONObject.() -> Unit) = JSONObject(FORMAT_1).apply(change).toString()

        assertRejected(changed { getJSONObject("actions").put("TRIPLE", JSONObject(SnapAction.NoAction.toJson())) })
        assertRejected(changed { put("unlockedOnly", JSONArray(listOf("TRIPLE"))) })
        assertRejected(changed { put("pausedApps", JSONArray(listOf(42))) })
        assertRejected(changed { put("pausedApps", JSONArray(listOf("not a package"))) })
        assertRejected(changed { remove("actions") })
        assertRejected(changed {
            getJSONObject("actions").put("SINGLE", JSONObject(SnapAction.OpenLink("javascript:alert(1)").toJson()))
        })
    }

    private fun json(): JSONObject = JSONObject(backupToJson(source))

    private fun JSONObject.activeActions(): JSONObject = getJSONArray("profiles").getJSONObject(0).getJSONObject("actions")

    private fun parsed(text: String): SettingsBackup {
        val result = parseBackup(text)
        assertTrue("Expected a valid backup, got $result", result is BackupResult.Ok)
        return (result as BackupResult.Ok).backup
    }

    private fun assertRejected(text: String) {
        val result = parseBackup(text)
        assertTrue("Expected a rejected backup, got $result", result is BackupResult.Error)
        assertTrue((result as BackupResult.Error).message.isNotBlank())
    }

    private companion object {
        /** A file as version 1.3.0 writes it. */
        const val FORMAT_1 = """{
          "format": 1,
          "actions": {
            "SINGLE": {"type": "app", "package": "com.example.app", "name": "Example app"},
            "DOUBLE": {"type": "device", "action": "SCREENSHOT"},
            "LONG": {"type": "ringer", "modes": ["RING", "SILENT"]},
            "TAP_HOLD": {"type": "none"}
          },
          "ringerPresets": [["VIBRATE", "RING"], ["RING", "SILENT"]],
          "unlockedOnly": ["DOUBLE"],
          "pausedApps": ["com.example.paused"],
          "doublePressWindowMs": 500,
          "holdMs": 900,
          "theme": "DARK",
          "themeColors": "AMBER",
          "pureBlack": true,
          "showConfirmations": false,
          "key": {
            "keyEvent": {"keyCode": 317, "scanCode": 759},
            "inputKey": null,
            "logSignature": null,
            "logKeyCode": null,
            "holdRepeats": false,
            "releaseGapMs": 420
          }
        }"""
    }
}
