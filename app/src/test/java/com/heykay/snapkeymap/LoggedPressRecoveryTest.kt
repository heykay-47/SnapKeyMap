package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Raw logcat lines in the Find X9's format, through parsing and key matching to the gesture. The Oppo line gives no
 * direction. The key line that the same thread writes just before it does.
 */
class LoggedPressRecoveryTest {
    private val snapCode = "KEYCODE_ACTION_BUTTON_CLICK"
    private val oplusMessage = "should not notify undefined keys in restrict listen mode"
    private val binding =
        KeyBinding.Logged(KeySignature("KEYLOG_OplusKeyEventUtil", oplusMessage, "1000"), snapCode, null)

    private inner class Harness(mapped: Set<Gesture>) {
        val clock = TestClock()
        val gestures = mutableListOf<Pair<Gesture, Long>>()
        private val detector =
            GestureDetector(clock::schedule, clock::cancel, { 650L }, { gestures += it to clock.now }).apply {
                wantsDouble = Gesture.DOUBLE in mapped
                wantsTriple = Gesture.TRIPLE in mapped
                wantsLong = Gesture.LONG in mapped
            }
        private val edges = OplusKeyEdges(detector::down, detector::up, detector::reset)
        private val keys = LoggedKeyContext()
        /** What the phone's clock shows at time 0. */
        var wallClock = 12 * 60 * 60 * 1000L

        private fun line(time: Long, tag: String, message: String) {
            clock.advanceTo(time)
            val wall = wallClock + time
            val stamp = "10-18 %02d:%02d:%02d.%03d".format(
                wall / 3_600_000, wall / 60_000 % 60, wall / 1000 % 60, wall % 1000,
            )
            val parsed = parseLogLine("$stamp  1000  2768  3177 I $tag: $message")!!
            val sample = keys.sample(1, 0, parsed.uid, parsed.tid, parsed.tag, parsed.message, parsed.timestamp)
            if (KeyMatching.matches(binding, sample)) edges.accept(parsed.timestamp, sample.down)
        }

        fun keyLine(time: Long, down: Boolean, code: String = snapCode) = line(time, "KEYLOG_PhoneWindowManagerExtImpl",
            "overrideInterceptKeyBeforeQueueing:KeyEvent { action=${if (down) "ACTION_DOWN" else "ACTION_UP"}, " +
                "keyCode=$code, scanCode=735, metaState=0, flags=0x8, repeatCount=0 },  keyguardOn = false")

        fun oplusLine(time: Long) = line(time, "KEYLOG_OplusKeyEventUtil", oplusMessage)

        /** An edge as the phone logs it, with its copies written [copiesAfter] milliseconds after the key line. */
        fun edge(time: Long, down: Boolean, copiesAfter: List<Long> = listOf(1, 1, 2)) {
            keyLine(time, down)
            copiesAfter.forEach { oplusLine(time + it) }
        }

        fun tap(time: Long) {
            edge(time, down = true)
            edge(time + 120, down = false)
        }
    }

    @Test
    fun pressAfterALostReleaseRunsOnItsPressAndNotOnItsRelease() {
        val h = Harness(mapped = setOf(Gesture.SINGLE))
        h.edge(0, down = true)
        h.tap(5000)
        h.tap(8000)
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.SINGLE to 1L, Gesture.SINGLE to 5001L, Gesture.SINGLE to 8001L), h.gestures)
    }

    @Test
    fun tapAfterALostReleaseIsNotReadAsAHoldOrADoublePress() {
        val h = Harness(mapped = setOf(Gesture.SINGLE, Gesture.DOUBLE, Gesture.LONG))
        h.edge(0, down = true)
        h.tap(5000)
        h.clock.advanceTo(10_000)

        // Without its release, the first press can only look like a hold.
        assertEquals(listOf(Gesture.LONG to 651L, Gesture.SINGLE to 5471L), h.gestures)
    }

    @Test
    fun doublePressStaysOneAfterAnUnfinishedPress() {
        val h = Harness(mapped = setOf(Gesture.SINGLE, Gesture.DOUBLE))
        h.edge(0, down = true)
        h.tap(5000)
        h.tap(5200)
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.DOUBLE to 5201L), h.gestures)
    }

    @Test
    fun threeLoggedPressesAtTheRecordedSpacingAreOneTriplePress() {
        val h = Harness(mapped = Gesture.entries.toSet())
        // The recorded double press, 105 ms down, 71 ms up, 101 ms down, with one more press.
        listOf(0L, 105L, 176L, 277L, 348L, 449L).forEachIndexed { index, time -> h.edge(time, down = index % 2 == 0) }
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.TRIPLE to 349L), h.gestures)
    }

    @Test
    fun threePressesAfterAnUnfinishedPressAreOneTriplePress() {
        val h = Harness(mapped = setOf(Gesture.SINGLE, Gesture.DOUBLE, Gesture.TRIPLE))
        h.edge(0, down = true)
        listOf(5000L, 5200L, 5400L).forEach(h::tap)
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.TRIPLE to 5401L), h.gestures)
    }

    @Test
    fun releaseWithoutItsPressRunsNothingAndTheNextTapIsRead() {
        val h = Harness(mapped = setOf(Gesture.SINGLE, Gesture.LONG))
        h.edge(0, down = false)
        h.clock.advanceTo(3000)
        assertEquals(emptyList<Pair<Gesture, Long>>(), h.gestures)

        h.tap(5000)
        h.clock.advanceTo(10_000)
        assertEquals(listOf(Gesture.SINGLE to 5121L), h.gestures)
    }

    @Test
    fun edgeLoggedThreeTimesOverSeveralMillisecondsIsOneEdge() {
        val h = Harness(mapped = setOf(Gesture.SINGLE, Gesture.DOUBLE))
        for (start in listOf(0L, 3000L)) {
            h.edge(start, down = true, copiesAfter = listOf(1, 6, 12))
            h.edge(start + 120, down = false, copiesAfter = listOf(1, 6, 12))
        }
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.SINGLE to 471L, Gesture.SINGLE to 3471L), h.gestures)
    }

    @Test
    fun lostKeyLineFallsBackToCountingInsteadOfUsingTheLastDirection() {
        val h = Harness(mapped = setOf(Gesture.SINGLE, Gesture.LONG))
        h.edge(0, down = true)
        repeat(3) { h.oplusLine(100) }
        h.clock.advanceTo(3000)
        h.tap(5000)
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.SINGLE to 100L, Gesture.SINGLE to 5121L), h.gestures)
    }

    @Test
    fun linesWithoutAnyDirectionStillAlternate() {
        val h = Harness(mapped = setOf(Gesture.SINGLE, Gesture.DOUBLE, Gesture.LONG))
        for (time in listOf(0L, 105L, 176L, 277L, 3000L, 5000L)) repeat(2) { h.oplusLine(time) }
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.DOUBLE to 176L, Gesture.LONG to 3650L), h.gestures)
    }

    @Test
    fun clockSetBackOntoTheLastEdgeDoesNotHideAPress() {
        val h = Harness(mapped = setOf(Gesture.SINGLE))
        h.tap(0)
        // The next press then carries the timestamp the last release had.
        h.wallClock -= 4880
        h.tap(5000)
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.SINGLE to 1L, Gesture.SINGLE to 5001L), h.gestures)
    }

    @Test
    fun anotherKeyOnTheSameThreadDoesNotLendItsDirection() {
        val h = Harness(mapped = setOf(Gesture.SINGLE, Gesture.LONG))
        h.edge(0, down = true)
        h.keyLine(50, down = true, code = "KEYCODE_VOLUME_DOWN")
        h.oplusLine(50)
        h.edge(120, down = false)
        h.keyLine(200, down = false, code = "KEYCODE_VOLUME_DOWN")
        h.oplusLine(200)
        h.clock.advanceTo(10_000)

        assertEquals(listOf(Gesture.SINGLE to 121L), h.gestures)
    }

    @Test
    fun releaseLoggedDuringTeachingUsesItsDirection() {
        val tracking = TeachingLogEdges()
        val sample = KeySample.Log("1000", "KEYLOG_OplusKeyEventUtil", oplusMessage, snapCode)
        // The press was lost, so counting would take this release for a press that is still held.
        tracking.observe("10-18 12:00:00.000", sample.copy(down = false))
        val seen = mutableListOf<String>()
        val edges = OplusKeyEdges({ seen += "down" }, { seen += "up" })
        tracking.restore(snapCode, edges)
        edges.accept("10-18 12:00:05.000")
        edges.accept("10-18 12:00:05.100")

        assertEquals(listOf("down", "up"), seen)
    }
}
