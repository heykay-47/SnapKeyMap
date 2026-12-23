package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapActionTest {
    @Test
    fun migratesTheSavedRingerCycle() {
        val action = SnapAction.fromJson("""{"type":"device","action":"RINGER_CYCLE"}""")

        assertEquals(SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE, RingerMode.SILENT)), action)
        assertEquals(action, SnapAction.fromJson(action!!.toJson()))
    }

    @Test
    fun ringerRoundTripPreservesEveryCycleAndItsOrder() {
        cycles().forEach { modes ->
            val action = SnapAction.Ringer(modes)
            assertEquals(action, SnapAction.fromJson(action.toJson()))
        }
    }

    @Test
    fun cyclesInTheChosenOrderAndStartsAtFirstModeWhenOutsideTheList() {
        cycles().forEach { modes ->
            val action = SnapAction.Ringer(modes)
            modes.forEachIndexed { index, mode ->
                assertEquals(modes[(index + 1) % modes.size], action.nextMode(mode))
            }
            (RingerMode.entries - modes.toSet()).forEach { outside ->
                assertEquals(modes.first(), action.nextMode(outside))
            }
            assertEquals(modes.first(), action.nextMode(null))
        }
    }

    @Test
    fun withoutAccessSilentIsSkippedForTheNextModeInTheUsersCycle() {
        val ring = RingerMode.RING
        val vibrate = RingerMode.VIBRATE
        val silent = RingerMode.SILENT
        // cycle, current mode, expected mode without Do Not Disturb access
        listOf(
            Triple(listOf(ring, silent, vibrate), ring, vibrate),
            Triple(listOf(ring, vibrate, silent), vibrate, ring),
            Triple(listOf(ring, vibrate, silent), ring, vibrate),
            Triple(listOf(silent, ring), ring, ring),
            Triple(listOf(silent, vibrate), null, vibrate),
            Triple(listOf(vibrate, silent), vibrate, vibrate),
        ).forEach { (modes, current, expected) ->
            assertEquals("$modes at $current", expected, SnapAction.Ringer(modes).nextMode(current, allowSilent = false))
        }
    }

    @Test
    fun withoutAccessTheCycleNeverLandsOnSilentOrLeavesTheChosenModes() {
        cycles().forEach { modes ->
            val action = SnapAction.Ringer(modes)
            (RingerMode.entries + null).forEach { current ->
                val next = action.nextMode(current, allowSilent = false)
                assertNotEquals("$modes at $current", RingerMode.SILENT, next)
                assertTrue("$modes at $current", next in modes)
            }
        }
    }

    @Test
    fun labelsUseTheChosenModes() {
        assertEquals("Ring → Vibrate", SnapAction.Ringer(listOf(RingerMode.RING, RingerMode.VIBRATE)).label(EnglishTexts))
        assertEquals("Ring → Silent → Vibrate", SnapAction.Ringer(
            listOf(RingerMode.RING, RingerMode.SILENT, RingerMode.VIBRATE),
        ).label(EnglishTexts))
    }

    @Test
    fun labelsNameWhatTheActionOpens() {
        assertEquals("Do nothing", SnapAction.NoAction.label(EnglishTexts))
        assertEquals("Open 100% Maps", SnapAction.OpenApp("com.example.maps", "100% Maps").label(EnglishTexts))
        assertEquals("Open or leave Maps", SnapAction.OpenApp("com.example.maps", "Maps", leaveWhenInFront = true).label(EnglishTexts))
        assertEquals("Open https://example.com/a%20b", SnapAction.OpenLink("https://example.com/a%20b").label(EnglishTexts))
        assertEquals("Call Mum", SnapAction.CallContact("+15551234567", "Mum").label(EnglishTexts))
        assertEquals("Route home", SnapAction.OpenShortcut("intent:#Intent;end", "Route home").label(EnglishTexts))
    }

    @Test
    fun spokenLabelsReadRingerArrowsAsThen() {
        assertEquals("Ring, then Silent, then Vibrate", SnapAction.Ringer(
            listOf(RingerMode.RING, RingerMode.SILENT, RingerMode.VIBRATE),
        ).spokenLabel(EnglishTexts))
        assertEquals("Open Maps", SnapAction.OpenApp("com.example.maps", "Maps").spokenLabel(EnglishTexts))
    }

    @Test
    fun openAppKeepsWhetherItLeavesAndOlderOnesOnlyOpen() {
        val saved = """{"type":"app","package":"com.example.maps","name":"Maps"}"""
        val open = SnapAction.OpenApp("com.example.maps", "Maps")
        assertEquals(open, SnapAction.fromJson(saved))
        listOf(open, open.copy(leaveWhenInFront = true)).forEach { assertEquals(it, SnapAction.fromJson(it.toJson())) }
    }

    @Test
    fun timerKeepsItsLengthAndRefusesOneAClockAppCannotRun() {
        listOf(1, 90, 300, 86_400).forEach { seconds ->
            val timer = SnapAction.Timer(seconds)
            assertEquals(timer, SnapAction.fromJson(timer.toJson()))
        }
        listOf("0", "-60", "86401", "99999999999", "1.5", "\"300\"", "null").forEach { seconds ->
            assertNull(seconds, SnapAction.fromJson("""{"type":"timer","seconds":$seconds}"""))
        }
        assertNull(SnapAction.fromJson("""{"type":"timer"}"""))
    }

    @Test
    fun taskerTaskKeepsItsExactNameAndShowsIt() {
        listOf("Lights on", " Lights  on ", "Größe ☀ 100% \"x\"", "%s", "a".repeat(200)).forEach { name ->
            val task = SnapAction.TaskerTask(name)
            assertEquals(task, SnapAction.fromJson(task.toJson()))
            assertEquals(task, SnapAction.TaskerTask.named(name))
            assertEquals("Tasker: $name", task.label(EnglishTexts))
            assertEquals("Tasker: $name", task.spokenLabel(EnglishTexts))
        }
    }

    @Test
    fun taskerTaskRefusesANameNoTaskCanHave() {
        listOf(null, "", "   ", "Lights\non", "a".repeat(201)).forEach { assertNull(SnapAction.TaskerTask.named(it)) }
        listOf("\"\"", "\"  \"", "\"a\\nb\"", "5", "null", "{}").forEach { name ->
            assertNull(name, SnapAction.fromJson("""{"type":"tasker","task":$name}"""))
        }
        assertNull(SnapAction.fromJson("""{"type":"tasker"}"""))
    }

    @Test
    fun timerLabelsSpellOutTheLength() {
        mapOf(
            1 to "Timer for 1 second",
            60 to "Timer for 1 minute",
            300 to "Timer for 5 minutes",
            90 to "Timer for 1 minute 30 seconds",
            3_600 to "Timer for 1 hour",
            7_325 to "Timer for 2 hours 2 minutes 5 seconds",
            86_400 to "Timer for 24 hours",
        ).forEach { (seconds, label) ->
            assertEquals(label, SnapAction.Timer(seconds).label(EnglishTexts))
            assertEquals(label, SnapAction.Timer(seconds).spokenLabel(EnglishTexts))
        }
    }

    @Test
    fun aTypedLengthMustBeBetweenOneSecondAndADay() {
        assertEquals(300, timerSeconds("0", "5", "0"))
        assertEquals(5_400, timerSeconds("", "90", ""))
        assertEquals(1, timerSeconds("", "", "1"))
        assertEquals(86_400, timerSeconds("24", "0", "0"))
        listOf(listOf("", "", ""), listOf("0", "0", "0"), listOf("24", "0", "1"), listOf("999", "999", "999"), listOf("", "x", ""))
            .forEach { (hours, minutes, seconds) -> assertNull(timerSeconds(hours, minutes, seconds)) }
    }

    @Test
    fun invalidSavedCyclesAreRejected() {
        listOf("[]", "[\"RING\"]", "[\"RING\",\"RING\"]", "[\"RING\",\"UNKNOWN\"]").forEach { modes ->
            assertNull(SnapAction.fromJson("""{"type":"ringer","modes":$modes}"""))
        }
    }

    @Test
    fun deviceActionsStillRoundTripIncludingMediaMute() {
        DeviceAction.entries.forEach { device ->
            val action = SnapAction.Device(device)
            assertEquals(action, SnapAction.fromJson(action.toJson()))
        }
    }

    @Test
    fun panelsSavedByVersion13StillOpenPanels() {
        mapOf(
            "WIFI_PANEL" to "Wi-Fi panel",
            "BLUETOOTH_SETTINGS" to "Bluetooth settings",
            "NFC_PANEL" to "NFC panel",
            "INTERNET_PANEL" to "Internet / mobile data panel",
        ).forEach { (name, label) ->
            assertEquals(label, SnapAction.fromJson("""{"type":"device","action":"$name"}""")!!.label(EnglishTexts))
        }
    }

    @Test
    fun savedSplitScreenMappingLoadsAsDoNothing() {
        assertEquals(SnapAction.NoAction, SnapAction.fromJson("""{"type":"device","action":"SPLIT_SCREEN"}"""))
    }

    private fun cycles(): List<List<RingerMode>> = RingerMode.entries.flatMap { first ->
        (RingerMode.entries - first).flatMap { second ->
            listOf(listOf(first, second), listOf(first, second) + (RingerMode.entries - setOf(first, second)))
        }
    }
}
