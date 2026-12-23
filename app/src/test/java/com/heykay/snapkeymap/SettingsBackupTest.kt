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
        pausedApps = setOf("com.example.paused", "com.example.other"),
        unlockedOnly = setOf(Gesture.DOUBLE, Gesture.TAP_HOLD),
        unlockHintShown = true,
        actions = mapOf(
            Gesture.SINGLE to SnapAction.OpenApp("com.example.app", "Example app"),
            Gesture.DOUBLE to SnapAction.CallContact("+123456789", "Example contact"),
            Gesture.LONG to SnapAction.Ringer(ringSilent),
            Gesture.TAP_HOLD to SnapAction.OpenLink("https://example.com/path?q=backup"),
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
            unlockHintShown = true,
            dontAskAccess = setOf(AccessNeed.SERVICE),
            playFeeAskSeen = false,
            whatsNewSeenVersionCode = 10200,
        )
        val actionKinds = listOf(
            SnapAction.NoAction,
            SnapAction.OpenApp("com.example.missing", "Missing app"),
            SnapAction.OpenShortcut("intent:#Intent;action=example;end", "Example shortcut"),
            SnapAction.OpenLink("https://example.com"),
            SnapAction.CallContact("+987654321", "Another contact"),
            SnapAction.Device(DeviceAction.SCREENSHOT),
            SnapAction.Ringer(vibrateRing),
        )
        actionKinds.forEach { action ->
            val original = source.copy(actions = source.actions + (Gesture.SINGLE to action))
            val backup = parsed(backupToJson(original))
            listOf(Config(), current).forEach { destination ->
                assertEquals(original.copy(
                    enabled = destination.enabled,
                    setupComplete = destination.setupComplete,
                    introSeen = destination.introSeen,
                    grantMethod = destination.grantMethod,
                    setupSkipped = destination.setupSkipped,
                    unlockHintShown = destination.unlockHintShown,
                    dontAskAccess = destination.dontAskAccess,
                    playFeeAskSeen = destination.playFeeAskSeen,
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
            unlockHintShown = defaults.unlockHintShown,
            dontAskAccess = defaults.dontAskAccess,
            playFeeAskSeen = defaults.playFeeAskSeen,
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
            parseBackup("""{"format":2}"""),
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
            getJSONObject("actions").put("TRIPLE", JSONObject(SnapAction.NoAction.toJson()))
        }.toString())
        assertRejected(json().put("unlockedOnly", JSONArray(listOf("TRIPLE"))).toString())
        assertRejected(json().put("theme", "UNKNOWN").toString())
        assertRejected(json().apply {
            getJSONObject("actions").put("SINGLE", JSONObject().put("type", "unknown"))
        }.toString())
        assertRejected(json().apply {
            getJSONObject("actions").put("SINGLE", JSONObject().put("type", "device").put("action", "UNKNOWN"))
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
                getJSONObject("actions").put("LONG", JSONObject().put("type", "ringer").put("modes", JSONArray(modes)))
            }.toString())
        }
    }

    @Test
    fun rejectsWrongFieldTypesInsteadOfCoercingThem() {
        assertRejected(json().put("showConfirmations", "false").toString())
        assertRejected(json().put("holdMs", "900").toString())
        assertRejected(json().put("pausedApps", JSONArray(listOf(42))).toString())
        assertRejected(json().apply { getJSONObject("key").getJSONObject("keyEvent").put("keyCode", 2147483648L) }.toString())
        assertRejected(json().apply { getJSONObject("key").remove("inputKey") }.toString())
        assertRejected(json().apply { getJSONObject("actions").getJSONObject("DOUBLE").put("number", 123) }.toString())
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
            getJSONObject("gestureVibrations").put("TRIPLE", JSONObject(VibrationChoice.Off.toJson()))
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
        assertTrue(json.getJSONObject("actions").get("SINGLE") is JSONObject)
        assertTrue(json.get("ringerPresets") is JSONArray)
        listOf("enabled", "setupComplete", "introSeen", "grantMethod", "setupSkipped", "unlockHintShown", "playFeeAskSeen", "whatsNewSeenVersionCode", "dontAskAccess").forEach {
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
                getJSONObject("actions").put("SINGLE", JSONObject(SnapAction.OpenShortcut(uri, "Weather").toJson()))
            }.toString())
            assertTrue("Expected $uri to be refused, got $result", result is BackupResult.Error)
            assertTrue((result as BackupResult.Error).message.contains("SnapKey Map itself"))
        }
        parsed(json().apply {
            getJSONObject("actions").put("SINGLE", JSONObject(
                SnapAction.OpenShortcut("intent:#Intent;component=com.heykay.snapkeymapper/.Main;end", "Other").toJson(),
            ))
        }.toString())
    }

    @Test
    fun refusesUnsafeLinkSchemes() {
        fun withLink(url: String) = json().apply {
            getJSONObject("actions").put("SINGLE", JSONObject(SnapAction.OpenLink(url).toJson()))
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
            assertEquals(SnapAction.OpenLink(url), parsed(withLink(url)).actions[Gesture.SINGLE])
        }
    }

    @Test
    fun summaryShowsWhatEachGestureOpens() {
        val backup = parsed(backupToJson(source.copy(actions = mapOf(
            Gesture.SINGLE to SnapAction.OpenApp("com.example.app", "Example app"),
            Gesture.DOUBLE to SnapAction.CallContact("+123456789", "Example contact"),
            Gesture.LONG to SnapAction.OpenShortcut(
                "intent:#Intent;action=example;component=com.example.maps/.RouteActivity;end", "Route home",
            ),
            Gesture.TAP_HOLD to SnapAction.OpenLink("sms:+123456789"),
        ))))
        assertEquals(
            listOf(
                Gesture.SINGLE to "Open Example app (com.example.app)",
                Gesture.DOUBLE to "Call Example contact (+123456789)",
                Gesture.LONG to "Route home (com.example.maps/.RouteActivity)",
                Gesture.TAP_HOLD to "Open sms:+123456789",
            ),
            backup.actionSummary(),
        )
        val sparse = parsed(backupToJson(source.copy(actions = mapOf(
            Gesture.SINGLE to SnapAction.OpenShortcut("intent:#Intent;package=com.example.tasker;end", "Task"),
            Gesture.DOUBLE to SnapAction.OpenShortcut("intent:#Intent;action=example;end", "Example"),
        ))))
        assertEquals(
            listOf(
                Gesture.SINGLE to "Task (com.example.tasker)",
                Gesture.DOUBLE to "Example (intent:#Intent;action=example;end)",
                Gesture.LONG to "Do nothing",
                Gesture.TAP_HOLD to "Do nothing",
            ),
            sparse.actionSummary(),
        )
    }

    private fun json(): JSONObject = JSONObject(backupToJson(source))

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
}
