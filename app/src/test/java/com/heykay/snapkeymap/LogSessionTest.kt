package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What one run of `logcat -T 1` passes on. It starts with the newest line that was already in the log. */
class LogSessionTest {
    private val ownPid = 4242
    private var timesFull = 0
    private val received = mutableListOf<String>()

    private fun line(time: String, message: String, pid: Int = 2768) =
        "10-18 $time  1000  $pid  3177 I KEYLOG_OplusKeyEventUtil: $message"

    private fun probe(time: String) = "10-18 $time 10201  $ownPid  4300 I SnapKeyMap: log access probe"

    private fun read(vararg lines: String, local: Boolean = true, shouldParse: (String) -> Boolean = { true }): LogAccess {
        val remaining = ArrayDeque(lines.toList())
        return readLogSession(
            nextLine = remaining::removeFirstOrNull,
            ownPid = ownPid,
            canBeDeclined = local,
            shouldParse = shouldParse,
            onFull = { timesFull++ },
            onLine = { received += it.message },
        )
    }

    @Test
    fun lineFromBeforeTheSessionProvesAccessButIsNotPassedOn() {
        read("--------- beginning of main", line("12:00:00.000", "old press"))

        assertEquals(1, timesFull)
        assertTrue(received.isEmpty())
    }

    @Test
    fun linesAfterTheOldOnePassEvenWhenTheClockWasSetBack() {
        read(line("12:00:00.000", "old press"), line("09:00:00.000", "press"), line("09:00:00.120", "release"))

        assertEquals(listOf("press", "release"), received)
        assertEquals(1, timesFull)
    }

    @Test
    fun everyOtherLineIsLiveWhenTheOldOneIsOurOwn() {
        read(probe("12:00:00.000"), line("12:00:01.000", "press"))

        assertEquals(listOf("press"), received)
    }

    @Test
    fun seeingOnlyOurOwnProbesMeansAccessWasDeclined() {
        assertEquals(LogAccess.LIMITED, read(probe("12:00:00.000"), probe("12:00:01.500"), line("12:00:02.000", "press")))
        assertEquals(0, timesFull)
        assertTrue(received.isEmpty())
        assertEquals(LogAccess.OFF, read(probe("12:00:00.000"), probe("12:00:01.500"), local = false))
    }

    @Test
    fun skippedLinesDoNotDelaySeeingFullAccess() {
        read(line("12:00:00.000", "old"), line("12:00:01.000", "noise"), line("12:00:02.000", "press")) { "press" in it }

        assertEquals(1, timesFull)
        assertEquals(listOf("press"), received)
    }
}
