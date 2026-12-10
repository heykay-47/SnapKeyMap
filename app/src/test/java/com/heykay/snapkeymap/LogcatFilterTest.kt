package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogcatFilterTest {
    private val oplusTag = "KEYLOG_OplusKeyEventUtil"
    private val keyCodeTag = "KEYLOG_PhoneWindowManagerExtImpl"
    private val oplusMessage = "should not notify undefined keys in restrict listen mode"
    private val oplus = Config(
        logSignature = KeySignature(oplusTag, oplusMessage, "1000"),
        logKeyCode = "KEYCODE_ACTION_BUTTON_CLICK",
        inputKey = InputKey("BTN_TRIGGER_HAPPY32"),
    )

    /** logcat prints a line only if its tag is listed, since `*:S` silences the rest. */
    private fun printed(filter: List<String>, tag: String) = filter.isEmpty() || "$tag:V" in filter

    @Test
    fun learnedOplusKeyKeepsItsEdgeAndKeyCodeLinesOnly() {
        val filter = logcatFilter(precise = false, teaching = false, config = oplus)!!
        val keyCodeLine = "overrideInterceptKeyBeforeQueueing:KeyEvent { action=ACTION_DOWN, keyCode=KEYCODE_ACTION_BUTTON_CLICK }"

        assertEquals("*:S", filter.last())
        assertTrue(KeyMatching.matches(oplus.keyBinding(), KeySample.Log("1000", oplusTag, oplusMessage, null)))
        assertTrue(printed(filter, oplusTag))
        assertEquals("KEYCODE_ACTION_BUTTON_CLICK", loggedKeyCode("1000", keyCodeTag, keyCodeLine))
        assertTrue(printed(filter, keyCodeTag))
        listOf("ActivityManager", "SnapKeyMap", "KEYLOG_Other").forEach { assertFalse(it, printed(filter, it)) }
    }

    @Test
    fun keyCodeTagIsAddedOnlyWhenTheLearnedKeyUsesIt() {
        assertEquals(listOf("$oplusTag:V", "*:S"), logcatFilterSpecs(oplus.logSignature, logKeyCode = null))
        assertEquals(
            listOf("WindowManager:V", "*:S"),
            logcatFilterSpecs(KeySignature("WindowManager", "key # pressed", "1000"), "KEYCODE_ACTION_BUTTON_CLICK"),
        )
    }

    @Test
    fun keysWithoutAReliableTagReadEveryLine() {
        assertEquals(emptyList<String>(), logcatFilterSpecs(null, null))
        assertEquals(emptyList<String>(), logcatFilterSpecs(KeySignature("WindowManager", "key # pressed"), null))
        listOf("Window Manager", "Tag:Sub", "Tag,Other", "*", "-d").forEach {
            assertEquals(it, emptyList<String>(), logcatFilterSpecs(KeySignature(it, "key # pressed", "1000"), null))
        }
    }

    @Test
    fun readerStopsUnderPreciseInputAndReadsEverythingDuringTeaching() {
        assertNull(logcatFilter(precise = true, teaching = false, config = oplus))
        assertEquals(emptyList<String>(), logcatFilter(precise = true, teaching = true, config = oplus))
        assertEquals(emptyList<String>(), logcatFilter(precise = false, teaching = true, config = oplus))
        assertEquals(listOf("$oplusTag:V", "$keyCodeTag:V", "*:S"), logcatFilter(precise = false, teaching = false, config = oplus))
    }

    @Test
    fun filteredCommandStartsAtTheGivenTimeAndUnfilteredReplaysOneLine() {
        val format = listOf("logcat", "-v", "threadtime,uid", "-T")
        assertEquals(format + "1", logcatCommand(emptyList(), 1_700_000_000_123L))
        assertEquals(
            format + listOf("1700000000.005", "$oplusTag:V", "*:S"),
            logcatCommand(listOf("$oplusTag:V", "*:S"), 1_700_000_000_005L),
        )
    }

    @Test
    fun commandRejectsAnythingButTagFilters() {
        listOf(
            listOf("-f", "/sdcard/log.txt"),
            listOf("*:V"),
            listOf("Tag:V Other:V", "*:S"),
            listOf("Tag:D", "*:S"),
            listOf("-d:V", "*:S"),
        ).forEach {
            assertEquals(it.toString(), listOf("logcat", "-v", "threadtime,uid", "-T", "1"), logcatCommand(it, 1_700_000_000_000L))
        }
    }
}
