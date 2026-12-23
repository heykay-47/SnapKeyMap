package com.heykay.snapkeymap

import java.net.URI
import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BugReportTest {
    private val info = ReportInfo(
        versionName = "1.2.0",
        versionCode = 10200,
        phoneModel = "Find X9",
        colorOsVersion = "16.0",
        androidRelease = "16",
        sdk = 36,
        shizukuState = "Running and allowed",
        detectionMode = "Precise input via Shizuku",
        hasLogPermission = true,
        shizukuUsable = false,
    )
    private val timeFormat: (Long) -> String = { "time-$it" }

    @Test
    fun reportAndUrlIncludeActionKindsWithoutPrivateTargetsOrLogMessages() {
        val config = Config(
            logSignature = KeySignature("KeyTag", "private raw log message", "1000"),
            appRules = mapOf("com.private.app" to AppRule.Pause),
            lockScreenActions = mapOf(Gesture.SINGLE to SnapAction.NoAction),
        ).withActions(mapOf(
            Gesture.SINGLE to SnapAction.CallContact("+15551234567", "Mum"),
            Gesture.DOUBLE to SnapAction.OpenLink("https://secret.example/x"),
            Gesture.LONG to SnapAction.OpenApp("com.whatsapp", "WhatsApp"),
            Gesture.TAP_HOLD to SnapAction.OpenShortcut("intent:#Intent;component=a/b;end", "Route"),
        ))
        val last = SnapEngine.Detected(Gesture.SINGLE, 123L, DetectionSource.PRECISE_INPUT)
        val report = buildReport(info, config, listOf(last), timeFormat)
        val url = bugReportUrl(info, config, last, timeFormat)
        val decodedUrl = URLDecoder.decode(url, "UTF-8")

        listOf(report, url, decodedUrl).forEach { text ->
            listOf("+15551234567", "https://secret.example/x", "secret.example", "com.whatsapp", "WhatsApp",
                "intent:", "Route", "Mum", "private raw log message", "com.private.app").forEach { secret ->
                assertFalse("Leaked $secret", text.contains(secret))
            }
        }
        listOf(report, decodedUrl).forEach { text ->
            listOf("Call a contact", "Open a link", "Open an app", "Open a shortcut", "lock screen: Do nothing",
                "tag=KeyTag", "time-123", "PRECISE_INPUT").forEach { expected ->
                assertTrue("Missing $expected", text.contains(expected))
            }
        }
        assertTrue(decodedUrl.contains("Last: Press at time-123"))
    }

    @Test
    fun aTimerIsReportedWithoutItsLength() {
        val config = Config().withActions(mapOf(Gesture.SINGLE to SnapAction.Timer(5_400)))
        assertTrue(buildReport(info, config, emptyList(), timeFormat).contains("Press: Start a timer; vibration:"))
    }

    @Test
    fun aFlashlightIsReportedWithoutItsBrightness() {
        val config = Config().withActions(mapOf(Gesture.SINGLE to SnapAction.Flashlight(75)))
        val report = buildReport(info, config, emptyList(), timeFormat)
        assertTrue(report.contains("Press: Flashlight on / off, chosen brightness; vibration:"))
        assertFalse(report.contains("75"))
    }

    @Test
    fun aTaskerTaskIsReportedWithoutItsName() {
        val config = Config().withActions(mapOf(Gesture.SINGLE to SnapAction.TaskerTask("Private task")))
        val report = buildReport(info, config, emptyList(), timeFormat)
        val url = URLDecoder.decode(bugReportUrl(info, config, null, timeFormat), "UTF-8")
        listOf(report, url).forEach {
            assertTrue(it.contains("Press: Run a Tasker task; vibration:"))
            assertFalse(it.contains("Private task"))
        }
    }

    @Test
    fun aBroadcastIsReportedWithoutItsActionOrApp() {
        val app = SnapAction.SendBroadcast.App("com.private.app", "Private app")
        val broadcast = SnapAction.SendBroadcast("com.example.SECRET", app)
        val config = Config(
            lockScreenActions = mapOf(Gesture.SINGLE to SnapAction.SendBroadcast("com.example.SECRET")),
            appRules = mapOf("com.example.camera" to AppRule.Use(mapOf(Gesture.SINGLE to broadcast))),
        ).withActions(mapOf(Gesture.SINGLE to broadcast))
        val report = buildReport(info, config, emptyList(), timeFormat)
        val url = URLDecoder.decode(bugReportUrl(info, config, null, timeFormat), "UTF-8")
        listOf(report, url).forEach { text ->
            assertTrue(text.contains("Press: Send a broadcast; vibration:"))
            listOf("SECRET", "com.private.app", "Private app").forEach { assertFalse("Leaked $it", text.contains(it)) }
        }
    }

    @Test
    fun reportIncludesEnvironmentTimingLearnedKeysLocksAndBoundedHistory() {
        val config = Config(
            grantMethod = GrantMethod.SHIZUKU,
            keyEvent = LearnedKey(42, 24),
            inputKey = InputKey("02ab"),
            logKeyCode = "999",
            gestureVibrations = DEFAULT_GESTURE_VIBRATIONS + (Gesture.SINGLE to VibrationChoice.Off),
        ).withActions(mapOf(
            Gesture.SINGLE to SnapAction.Device(DeviceAction.SCREENSHOT),
            Gesture.DOUBLE to SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE)),
        ))
        val detections = (0L until 25L).map {
            SnapEngine.Detected(Gesture.SINGLE, it, DetectionSource.SYSTEM_LOG)
        }
        val report = buildReport(info, config, detections, timeFormat)

        listOf("1.2.0 (10200)", "Find X9", "ColorOS: 16.0", "Android: 16 (SDK 36)",
            "Grant method: Shizuku", "Running and allowed", "Precise input via Shizuku",
            "keyEvent: code=42, scan=24", "inputKey: 02ab", "logSignature: not set", "logKeyCode: 999",
            "Double-press window: 350 ms", "Hold threshold: 650 ms", "Take a screenshot",
            "Ringer: Ring → Vibrate", "Do nothing", "lock screen: same", "time-24 [SYSTEM_LOG]",
            "Take a screenshot; vibration: Off;", "vibration: Ring Long buzz, Vibrate Triple click;").forEach {
            assertTrue("Missing $it", report.contains(it))
        }
        assertEquals(20, report.lines().count { it.contains("[SYSTEM_LOG]") })
        assertFalse(report.contains("time-4 [SYSTEM_LOG]"))
        assertTrue(report.contains("Triple press: Do nothing"))
    }

    @Test
    fun urlKeepsTheLastDetectionWhenEveryGestureHasLongActions() {
        val ringer = Gesture.entries.associateWith { SnapAction.Ringer(RingerMode.entries.toList()) }
        val config = Config(lockScreenActions = Gesture.entries.associateWith { SnapAction.Device(DeviceAction.INTERNET_PANEL) })
            .withActions(ringer)
        val last = SnapEngine.Detected(Gesture.TAP_HOLD, 123L, DetectionSource.PRECISE_INPUT)

        val url = bugReportUrl(info, config, last, timeFormat)
        assertTrue(url.length < 2000)
        assertTrue(queryFields(url).getValue("actions")
            .startsWith("Last: Tap, then hold at time-123 [PRECISE_INPUT]\nPress: Ringer: "))
    }

    @Test
    fun everyGestureFitsInTheUrlWithDoNothingOnTheLockScreen() {
        val config = Config(lockScreenActions = Gesture.entries.associateWith { SnapAction.NoAction })
            .withActions(Gesture.entries.associateWith { SnapAction.Device(DeviceAction.SCREENSHOT) })
        val last = SnapEngine.Detected(Gesture.TAP_HOLD, 123L, DetectionSource.PRECISE_INPUT)
        val actions = queryFields(bugReportUrl(info, config, last, timeFormat)).getValue("actions")
        assertEquals(5, actions.lines().count { it.endsWith("lock screen: Do nothing") })
    }

    @Test
    fun theLockScreenActionIsReportedByKindOnly() {
        val config = Config(lockScreenActions = mapOf(
            Gesture.SINGLE to SnapAction.OpenLink("https://secret.example/x"),
            Gesture.DOUBLE to SnapAction.CallContact("+15551234567", "Mum"),
            Gesture.LONG to SnapAction.Device(DeviceAction.FLASHLIGHT),
        )).withActions(mapOf(Gesture.LONG to SnapAction.Device(DeviceAction.FLASHLIGHT)))
        val report = buildReport(info, config, emptyList(), timeFormat)
        val url = URLDecoder.decode(bugReportUrl(info, config, null, timeFormat), "UTF-8")
        for (text in listOf(report, url)) {
            assertEquals(
                listOf("Open a link", "Call a contact", "same", "same", "same"),
                text.lines().filter { "; lock screen: " in it }.map { it.substringAfter("; lock screen: ").substringBefore("&") },
            )
            listOf("secret.example", "+15551234567", "Mum").forEach { assertFalse(it, it in text) }
        }
    }

    @Test
    fun theScreenOffActionIsReportedByKindAndOnlyWhenItDiffers() {
        val config = Config(screenOffActions = mapOf(
            Gesture.SINGLE to SnapAction.OpenLink("https://secret.example/x"),
            Gesture.LONG to SnapAction.Device(DeviceAction.FLASHLIGHT),
        )).withActions(mapOf(Gesture.LONG to SnapAction.Device(DeviceAction.FLASHLIGHT)))
        val report = buildReport(info, config, emptyList(), timeFormat)
        assertEquals(listOf("Open a link"), report.lines().filter { "screen off: " in it }.map { it.substringAfter("screen off: ") })
        assertFalse("secret.example" in report)
    }

    @Test
    fun appRulesAreReportedByCountAndKindOnly() {
        val config = Config(appRules = mapOf(
            "com.secret.bank" to AppRule.Pause,
            "com.secret.game" to AppRule.Pause,
            "com.secret.camera" to AppRule.Use(mapOf(
                Gesture.SINGLE to SnapAction.OpenApp("com.secret.chat", "Secret chat"),
                Gesture.LONG to SnapAction.NoAction,
            )),
            "com.secret.maps" to AppRule.Use(mapOf(Gesture.SINGLE to SnapAction.OpenApp("com.secret.mail", "Secret mail"))),
        ))
        val report = buildReport(info, config, emptyList(), timeFormat)
        val url = URLDecoder.decode(bugReportUrl(info, config, null, timeFormat), "UTF-8")
        for (text in listOf(report, url)) {
            assertTrue(text, "App rules: 2 paused, 2 with own actions; Press: Open an app (2); Press & hold: Do nothing (1)" in text)
            assertFalse(text, text.contains("secret", ignoreCase = true))
        }
    }

    @Test
    fun profilesAreReportedByCountAndKindOnly() {
        val config = Config(profiles = listOf(
            Profile("default", "Secret one", mapOf(Gesture.SINGLE to SnapAction.Device(DeviceAction.FLASHLIGHT))),
            Profile("night", "Secret two", mapOf(Gesture.SINGLE to SnapAction.OpenApp("com.secret", "Secret app"))),
            Profile("work", "Secret three", mapOf(Gesture.SINGLE to SnapAction.OpenLink("https://secret.example"))),
        ))
        fun line(config: Config, scheduleApplies: Boolean = false): String {
            val report = buildReport(info.copy(scheduleApplies = scheduleApplies), config, emptyList(), timeFormat)
            assertFalse(report.contains("secret", ignoreCase = true))
            assertFalse(URLDecoder.decode(bugReportUrl(info, config, null, timeFormat), "UTF-8").contains("secret", ignoreCase = true))
            return report.lines().single { it.startsWith("Profiles: ") }
        }
        val others = "others: Press: Open an app (1), Open a link (1)"
        val night = config.copy(schedule = ProfileSchedule("night", 0, 60))
        assertEquals("Profiles: 3, the active one is above; schedule: off; $others", line(config))
        assertEquals("Profiles: 3, the active one is above; schedule: off; $others", line(night.withScheduleOn(false)))
        assertEquals(
            "Profiles: 3, the active one is above; schedule: for another Profile, in use now; $others", line(night, true),
        )
        assertTrue(line(night.withActiveProfile("night")).contains("schedule: for the active Profile, not in use now"))
        assertFalse(buildReport(info, Config(), emptyList(), timeFormat).contains("Profile"))
    }

    @Test
    fun reportTextStaysTheSame() {
        val config = Config(
            grantMethod = GrantMethod.SHIZUKU,
            keyEvent = LearnedKey(42, 24),
            inputKey = InputKey("02ab"),
            logKeyCode = "999",
            gestureVibrations = mapOf(
                Gesture.SINGLE to VibrationChoice.Off,
                Gesture.TRIPLE to VibrationChoice.Preset(VibrationPattern.TICK),
                Gesture.LONG to VibrationChoice.Preset(VibrationPattern.CLICK),
                Gesture.TAP_HOLD to VibrationChoice.Preset(VibrationPattern.DOUBLE_CLICK),
            ),
        ).withActions(mapOf(
            Gesture.SINGLE to SnapAction.Device(DeviceAction.FLASHLIGHT),
            Gesture.DOUBLE to SnapAction.Ringer(RingerMode.entries.toList()),
            Gesture.TRIPLE to SnapAction.OpenApp("com.whatsapp", "WhatsApp"),
            Gesture.LONG to SnapAction.OpenLink("https://example.com"),
            Gesture.TAP_HOLD to SnapAction.OpenApp("com.whatsapp", "WhatsApp", leaveWhenInFront = true),
        ))
        val detections = Gesture.entries.mapIndexed { index, gesture ->
            SnapEngine.Detected(gesture, index.toLong(), DetectionSource.SYSTEM_LOG)
        }

        assertEquals(
            """
            SnapKey Map 1.2.0 (10200)
            Phone: Find X9
            ColorOS: 16.0
            Android: 16 (SDK 36)
            Grant method: Shizuku
            Log permission: granted
            Shizuku: Running and allowed
            Detection mode: Precise input via Shizuku
            keyEvent: code=42, scan=24
            inputKey: 02ab
            logSignature: not set
            logKeyCode: 999
            Double-press window: 350 ms
            Hold threshold: 650 ms

            Press: Flashlight on / off; vibration: Off; lock screen: same
            Double press: Ringer: Ring → Vibrate → Silent; vibration: Ring Long buzz, Vibrate Triple click, Silent Heavy click; lock screen: same
            Triple press: Open an app; vibration: Tick; lock screen: same
            Press & hold: Open a link; vibration: Click; lock screen: same
            Tap, then hold: Open or leave an app; vibration: Double click; lock screen: same
            App rules: none

            Last 20 detections:
            Press at time-0 [SYSTEM_LOG]
            Double press at time-1 [SYSTEM_LOG]
            Triple press at time-2 [SYSTEM_LOG]
            Press & hold at time-3 [SYSTEM_LOG]
            Tap, then hold at time-4 [SYSTEM_LOG]
            """.trimIndent(),
            buildReport(info, config, detections, timeFormat),
        )
    }

    @Test
    fun reportNamesEveryDeviceAction() {
        val names = DeviceAction.entries.associateWith { action ->
            val config = Config().withActions(mapOf(Gesture.SINGLE to SnapAction.Device(action)))
            val url = bugReportUrl(info, config, null, timeFormat)
            queryFields(url).getValue("actions").substringAfter("Press: ").substringBefore("; vibration")
        }

        assertEquals(
            mapOf(
                DeviceAction.FLASHLIGHT to "Flashlight on / off",
                DeviceAction.DO_NOT_DISTURB to "Do Not Disturb on / off",
                DeviceAction.STOPWATCH to "Stopwatch start / stop",
                DeviceAction.WIFI to "Wi-Fi on / off",
                DeviceAction.BLUETOOTH to "Bluetooth on / off",
                DeviceAction.MOBILE_DATA to "Mobile data on / off",
                DeviceAction.AUTO_ROTATE to "Auto-rotate on / off",
                DeviceAction.LOCATION to "Location on / off",
                DeviceAction.AIRPLANE_MODE to "Airplane mode on / off",
                DeviceAction.SCREENSHOT to "Take a screenshot",
                DeviceAction.CIRCLE_TO_SEARCH to "Circle to Search",
                DeviceAction.LOCK_SCREEN to "Lock the screen",
                DeviceAction.NOTIFICATIONS to "Show notifications",
                DeviceAction.QUICK_SETTINGS to "Show quick settings",
                DeviceAction.RECENT_APPS to "Recent apps",
                DeviceAction.HOME to "Go to home screen",
                DeviceAction.BACK to "Go back",
                DeviceAction.POWER_MENU to "Power menu",
                DeviceAction.PLAY_PAUSE to "Play / pause",
                DeviceAction.NEXT_TRACK to "Next track",
                DeviceAction.PREVIOUS_TRACK to "Previous track",
                DeviceAction.MEDIA_VOLUME_UP to "Media volume up",
                DeviceAction.MEDIA_VOLUME_DOWN to "Media volume down",
                DeviceAction.MEDIA_MUTE to "Mute / unmute media",
                DeviceAction.VOLUME_PANEL to "Show volume slider",
                DeviceAction.CAMERA to "Camera",
                DeviceAction.VIDEO_CAMERA to "Video camera",
                DeviceAction.ASSISTANT to "Voice assistant",
                DeviceAction.WIFI_PANEL to "Wi-Fi panel",
                DeviceAction.BLUETOOTH_SETTINGS to "Bluetooth settings",
                DeviceAction.NFC_PANEL to "NFC panel",
                DeviceAction.INTERNET_PANEL to "Internet / mobile data panel",
            ),
            names,
        )
    }

    @Test
    fun logAccessMatchesTheFormOptionsForEveryGrantAndPermissionState() {
        val options = setOf("Shizuku", "Computer (ADB)", "Not granted yet")
        (GrantMethod.entries + null).forEach { method ->
            listOf(false, true).forEach { permission ->
                listOf(false, true).forEach { needsLog ->
                    val config = Config(grantMethod = method, keyEvent = if (needsLog) null else LearnedKey(42, 0))
                    val url = bugReportUrl(info.copy(hasLogPermission = permission), config, null, timeFormat)
                    val access = queryFields(url).getValue("log-access")

                    assertTrue(access in options)
                    assertEquals(when {
                        needsLog && !permission -> "Not granted yet"
                        method == GrantMethod.SHIZUKU -> "Shizuku"
                        method == GrantMethod.ADB -> "Computer (ADB)"
                        else -> "Not granted yet"
                    }, access)
                    assertTrue(url.length < 2000)
                    assertFalse(url.contains("+"))
                    assertEquals(setOf("template", "app-version", "device", "log-access", "teach", "actions"),
                        queryFields(url).keys)
                }
            }
        }
    }

    @Test
    fun reportsShizukuAsLogAccessWhenThePhoneRefusedThePermission() {
        for (method in GrantMethod.entries) {
            val shizukuOnly = info.copy(hasLogPermission = false, shizukuUsable = true)
            val url = bugReportUrl(shizukuOnly, Config(grantMethod = method), null, timeFormat)
            assertEquals("Shizuku", queryFields(url).getValue("log-access"))
        }
    }

    @Test
    fun urlStaysBoundedWithLongUnicodeEnvironmentAndLearnedFields() {
        val longText = "手機 &?".repeat(1000)
        val url = bugReportUrl(
            info.copy(versionName = longText, phoneModel = longText, colorOsVersion = longText),
            Config(inputKey = InputKey(longText), logSignature = KeySignature(longText, "never include me")),
            SnapEngine.Detected(Gesture.LONG, 123L, DetectionSource.SYSTEM_LOG),
            { longText },
        )

        assertTrue(url.length < 1800)
        assertEquals("bug_report.yml", queryFields(url)["template"])
        assertFalse(url.contains("never"))
    }

    private fun queryFields(url: String): Map<String, String> = URI(url).rawQuery.split("&").associate { field ->
        val (key, value) = field.split("=", limit = 2)
        key to URLDecoder.decode(value, "UTF-8")
    }
}
