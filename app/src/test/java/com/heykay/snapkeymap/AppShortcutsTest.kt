package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppShortcutsTest {
    @Test
    fun labelsFitInTheLaunchersMenu() {
        for (shortcut in AppShortcut.entries) {
            val short = EnglishTexts.get(shortcut.shortLabel)
            val long = EnglishTexts.get(shortcut.longLabel)
            assertTrue(short, short.length <= 10)
            assertTrue(long, long.length <= 25)
        }
    }

    @Test
    fun idsStayTheSameForIconsOnTheHomeScreen() {
        assertEquals(listOf("on_off", "teach"), AppShortcut.entries.map { it.id })
    }

    @Test
    fun onOffSaysWhichStateItLeft() {
        val key = Config(keyEvent = LearnedKey(100, 0))
        val logKey = Config(logSignature = KeySignature("tag", "message", "1000"))
        assertEquals("SnapKey Map is on", message(key.copy(enabled = true)))
        assertEquals("SnapKey Map is off", message(key.copy(enabled = false)))
        assertEquals("SnapKey Map is on, but its service is off", message(logKey.copy(enabled = true), serviceRunning = false))
        assertEquals("SnapKey Map is off", message(logKey.copy(enabled = false), serviceRunning = false))
    }

    @Test
    fun onOffSaysWhyItCannotChangeAnything() {
        val logKey = Config(logSignature = KeySignature("tag", "message", "1000"))
        assertEquals("Set up SnapKey Map first", message(Config()))
        assertEquals("Set up SnapKey Map first", message(logKey, LogAccessNeed.GRANT))
        assertEquals("SnapKey Map is waiting for Shizuku", message(logKey, LogAccessNeed.START_SHIZUKU))
        assertEquals(
            "Turn on the SnapKey Map service first",
            message(Config(keyEvent = LearnedKey(100, 0)), serviceRunning = false),
        )
    }

    private fun message(config: Config, need: LogAccessNeed = LogAccessNeed.NONE, serviceRunning: Boolean = true) =
        EnglishTexts.get(shortcutMessage(tileState(config, need, serviceRunning)))
}
