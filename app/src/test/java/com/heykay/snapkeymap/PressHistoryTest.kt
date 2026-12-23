package com.heykay.snapkeymap

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PressHistoryTest {
    private val history = PressHistory()
    private val flashlight = SnapAction.Device(DeviceAction.FLASHLIGHT)
    private val ringer = SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE))
    private val maps = SnapAction.OpenApp("com.example.maps", "Maps")
    private val inUse = PressContext(screenOn = true, locked = false, foregroundApp = maps.packageName, minuteOfDay = 720)

    private fun started(action: SnapAction) = PressOutcome.Ran(action, ActionResult.Started())

    private fun press(outcome: PressOutcome = started(flashlight), gesture: Gesture? = Gesture.SINGLE, atMs: Long = 0) =
        history.add(gesture, atMs, DetectionSource.KEY_EVENT, outcome)

    private fun PressOutcome.text(appName: String? = "Maps") = lines(EnglishTexts) { appName }

    private fun shown() = history.presses.value.newestFirst()

    private fun Config.press(context: PressContext) =
        resolve(Gesture.SINGLE, context).outcome(context.foregroundApp).text()

    @Test
    fun saysWhyTheSettingsRanNothing() {
        val nothing = mapOf<Gesture, SnapAction>(Gesture.SINGLE to SnapAction.NoAction)
        val config = Config().withActions(mapOf(Gesture.SINGLE to flashlight))
        val scheduled = config.copy(
            profiles = config.profiles + Profile("night", "Night", nothing),
            schedule = ProfileSchedule("night", 0, 0),
        )
        listOf(
            Config().withActions(emptyMap()).press(inUse) to "This gesture had no action",
            config.withUnlockedOnly(Gesture.SINGLE, true).press(inUse.copy(locked = true)) to
                "This gesture was set to do nothing while the phone is locked",
            config.copy(screenOffActions = nothing).press(inUse.copy(screenOn = false)) to
                "This gesture was set to do nothing while the screen is off",
            config.withPaused(maps.packageName, true).press(inUse) to "SnapKey Map was paused in Maps",
            config.copy(appRules = mapOf(maps.packageName to AppRule.Use(nothing))).press(inUse) to
                "This gesture was set to do nothing in Maps",
            scheduled.press(inUse) to "This gesture was set to do nothing in the scheduled Profile",
        ).forEach { (actual, reason) -> assertEquals(listOf("Nothing ran", reason), actual) }
    }

    @Test
    fun theLockStopsThePressOnlyWhileThePhoneIsLocked() {
        val config = Config().withActions(mapOf(Gesture.SINGLE to flashlight)).withUnlockedOnly(Gesture.SINGLE, true)
        assertEquals("Flashlight on / off", config.press(inUse).first())
        assertEquals("Nothing ran", config.press(inUse.copy(locked = true)).first())
    }

    @Test
    fun saysWhyAPressNeverBecameAGesture() {
        assertEquals(
            mapOf(
                NoGesture.TURNED_OFF to listOf("Nothing ran", "SnapKey Map was turned off"),
                NoGesture.RELEASE_LOST to listOf("Nothing ran", "The phone didn't report that the key was released"),
                NoGesture.INTERRUPTED to
                    listOf("Nothing ran", "Key detection stopped or restarted before the press was finished"),
            ),
            NoGesture.entries.associateWith { PressOutcome.NotAGesture(it).text() },
        )
    }

    @Test
    fun namesNoAppThatIsGone() {
        assertEquals(
            listOf("Nothing ran", "SnapKey Map was paused in the app you were using"),
            PressOutcome.Paused("com.example.gone").text(appName = null),
        )
        assertEquals(
            listOf("Nothing ran", "This gesture was set to do nothing in the app you were using"),
            PressOutcome.DoNothing(ActionSource.APP_RULE, "com.example.gone").text(appName = null),
        )
    }

    @Test
    fun showsTheActionAndWhatItReported() {
        val reminder = "Allow Do Not Disturb access to use Silent"
        listOf(
            started(maps) to listOf("Open Maps", "Started. SnapKey Map can't tell if it worked."),
            PressOutcome.Ran(flashlight, ActionResult.Done("Flashlight on")) to
                listOf("Flashlight on / off", "Flashlight on"),
            PressOutcome.Ran(ringer, ActionResult.Done("Vibrate", reminder)) to
                listOf("Ring → Vibrate", "Vibrate", reminder),
            PressOutcome.Ran(maps, ActionResult.NotRun("Maps isn't installed any more")) to
                listOf("Open Maps", "Didn't run", "Maps isn't installed any more"),
        ).forEach { (outcome, expected) -> assertEquals(expected, outcome.text()) }
        assertEquals("Ring, then Vibrate", started(ringer).lines(EnglishTexts, spoken = true) { null }.first())
    }

    @Test
    fun listsTheLastFiftyPressesNewestFirst() {
        repeat(60) { press(atMs = it.toLong()) }
        assertEquals((59L downTo 10L).toList(), shown().map { it.atMs })
    }

    @Test
    fun aLateResultLandsOnItsOwnPress() {
        val first = press(started(ringer))
        val second = press(started(ringer))
        press(started(maps))

        history.report(second, ActionResult.Done("Vibrate"))
        history.report(first, ActionResult.Done("Ring"))

        assertEquals(
            listOf(ActionResult.Started(), ActionResult.Done("Vibrate"), ActionResult.Done("Ring")),
            shown().map { (it.outcome as PressOutcome.Ran).result },
        )
    }

    @Test
    fun aResultForAClearedOrOldPressChangesNothing() {
        val cleared = press(started(ringer))
        history.clear()
        history.report(cleared, ActionResult.Done("Vibrate"))
        assertTrue(shown().isEmpty())

        press(started(maps))
        history.report(cleared, ActionResult.Done("Vibrate"))
        assertEquals(listOf(started(maps)), shown().map { it.outcome })

        val old = press(started(ringer))
        repeat(50) { press() }
        history.report(old, ActionResult.Done("Vibrate"))
        assertTrue(shown().all { it.outcome == started(flashlight) })
    }

    @Test
    fun theBugReportKeepsItsLastTwentyDetections() {
        repeat(25) { press(atMs = it.toLong()) }
        val expected = (5L until 25L).map { SnapEngine.Detected(Gesture.SINGLE, it, DetectionSource.KEY_EVENT) }
        assertEquals(expected, history.presses.value.detections())

        repeat(60) { press(PressOutcome.NotAGesture(NoGesture.TURNED_OFF), gesture = null) }
        assertEquals("presses without a gesture leave them alone", expected, history.presses.value.detections())
        assertEquals(50, shown().size)
        assertTrue(shown().all { it.gesture == null })
    }

    @Test
    fun theBugReportHasNoneOfTheDetails() {
        val info = ReportInfo("1.4.0", 10400, "Find X9", "16.0", "16", 36, "Not running", "System logs", true, false)
        val outcomes = listOf(
            PressOutcome.Paused("com.secret.bank"),
            PressOutcome.Ran(SnapAction.CallContact("+15551234567", "Mum"), ActionResult.NotRun("Secret failure")),
            PressOutcome.Ran(SnapAction.OpenApp("com.secret.chat", "Secret chat"), ActionResult.Started("Secret reminder")),
            PressOutcome.Ran(flashlight, ActionResult.Done("Secret state")),
        )
        outcomes.forEach { press(it) }
        press(PressOutcome.NotAGesture(NoGesture.INTERRUPTED), gesture = null)
        val detections = history.presses.value.detections()
        val report = buildReport(info, Config(), detections) { "now" }
        val url = URLDecoder.decode(bugReportUrl(info, Config(), detections.last()) { "now" }, "UTF-8")

        listOf(report, url).forEach { text ->
            listOf("secret", "Mum", "5551234567", "Nothing ran", "Didn't run", "stopped or restarted").forEach {
                assertFalse("Leaked $it", text.contains(it, ignoreCase = true))
            }
        }
        assertEquals(outcomes.size, report.lines().count { it == "Press at now [KEY_EVENT]" })
        assertTrue(url.contains("Last: Press at now [KEY_EVENT]"))
    }
}
