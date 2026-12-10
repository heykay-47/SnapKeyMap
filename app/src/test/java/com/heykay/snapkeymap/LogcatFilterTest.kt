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
    private val myPid = 4321

    private fun line(time: String, pid: Int, tag: String, message: String) =
        "10-18 $time  1000  $pid  $pid I $tag: $message"

    @Test
    fun learnedOplusKeyNeedsItsEdgeAndKeyCodeTags() {
        val tags = logcatTags(precise = false, teaching = false, config = oplus)!!
        val keyCodeLine = "overrideInterceptKeyBeforeQueueing:KeyEvent { action=ACTION_DOWN, keyCode=KEYCODE_ACTION_BUTTON_CLICK }"

        assertTrue(KeyMatching.matches(oplus.keyBinding(), KeySample.Log("1000", oplusTag, oplusMessage, null)))
        assertEquals("KEYCODE_ACTION_BUTTON_CLICK", loggedKeyCode("1000", keyCodeTag, keyCodeLine))
        assertEquals(listOf(oplusTag, keyCodeTag), tags)
        assertEquals(listOf(oplusTag), logTags(oplus.logSignature, logKeyCode = null))
        assertEquals(listOf("WindowManager"), logTags(KeySignature("WindowManager", "key # pressed", "1000"), "KEYCODE_ACTION_BUTTON_CLICK"))
    }

    @Test
    fun keysWithoutAReliableTagReadEveryLine() {
        assertEquals(emptyList<String>(), logTags(null, null))
        assertEquals(emptyList<String>(), logTags(KeySignature("WindowManager", "key # pressed"), null))
        listOf("Window Manager", "Tag:Sub", "Tag,Other", "*", "-d").forEach {
            assertEquals(it, emptyList<String>(), logTags(KeySignature(it, "key # pressed", "1000"), null))
        }
    }

    @Test
    fun readerStopsUnderPreciseInputAndReadsEverythingDuringTeaching() {
        assertNull(logcatTags(precise = true, teaching = false, config = oplus))
        assertEquals(emptyList<String>(), logcatTags(precise = true, teaching = true, config = oplus))
        assertEquals(emptyList<String>(), logcatTags(precise = false, teaching = true, config = oplus))
        assertEquals(listOf(oplusTag, keyCodeTag), logcatTags(precise = false, teaching = false, config = oplus))
    }

    @Test
    fun shellLogcatStartsAtTheGivenTimeAndFiltersBySafeTags() {
        val format = listOf("logcat", "-v", "threadtime,uid", "-T", "1700000000.005")
        assertEquals(format + listOf("$oplusTag:V", "*:S"), logcatCommand(listOf(oplusTag), 1_700_000_000_005L))
        assertEquals(format, logcatCommand(emptyList(), 1_700_000_000_005L))
        listOf(listOf("-f"), listOf("*"), listOf("Tag Other"), listOf(oplusTag, "Tag:V")).forEach {
            assertEquals(it.toString(), format, logcatCommand(it, 1_700_000_000_005L))
        }
    }

    @Test
    fun replayedReleaseFromBeforeTheRestartIsNotDelivered() {
        val lines = LogStreamLines(myPid, replaysLastLine = true) { listOf(oplusTag) }
        val replayedRelease = line("04:27:44.100", 1500, oplusTag, oplusMessage)
        val press = line("04:27:50.200", 1500, oplusTag, oplusMessage)

        assertNull(lines.read(replayedRelease))
        assertTrue(lines.foreignSeen)
        assertEquals("04:27:50.200", lines.read(press)?.timestamp?.substringAfter(' '))
    }

    @Test
    fun streamStartedAtItsOwnTimeDeliversItsFirstLine() {
        val lines = LogStreamLines(myPid, replaysLastLine = false) { listOf(oplusTag) }
        assertEquals(oplusMessage, lines.read(line("04:27:50.200", 1500, oplusTag, oplusMessage))?.message)
    }

    @Test
    fun onceAccessIsProvenOnlyLearnedTagsAreDelivered() {
        val lines = LogStreamLines(myPid, replaysLastLine = false) { listOf(oplusTag) }
        assertEquals("start", lines.read(line("04:27:44.100", 1500, "ActivityManager", "start"))?.message)
        assertTrue(lines.foreignSeen)
        assertNull(lines.read(line("04:27:44.200", 1500, "ActivityManager", "stop")))
        assertEquals(oplusTag, lines.read(line("04:27:44.300", 1500, oplusTag, oplusMessage))?.tag)
    }

    @Test
    fun ownProbesCountWithoutProvingAccess() {
        val lines = LogStreamLines(myPid, replaysLastLine = true) { listOf(oplusTag) }
        repeat(2) { assertNull(lines.read(line("04:27:44.100", myPid, "SnapKeyMap", "log access probe"))) }
        assertFalse(lines.foreignSeen)
        assertEquals(2, lines.ownProbes)
    }
}
