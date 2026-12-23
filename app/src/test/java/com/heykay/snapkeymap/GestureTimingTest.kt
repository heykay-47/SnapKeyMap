package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When each gesture fires, for every combination of the Gestures that have an Action. Presses start 150 ms apart. */
class GestureTimingTest {
    private class Harness(wanted: Set<Gesture>) {
        val clock = TestClock()
        val fired = mutableListOf<Pair<Gesture, Long>>()
        val detector = GestureDetector(clock::schedule, clock::cancel, { 650L }, { fired += it to clock.now }, { 350L })

        init { want(wanted) }

        fun want(wanted: Set<Gesture>) {
            detector.wantsDouble = Gesture.DOUBLE in wanted
            detector.wantsTriple = Gesture.TRIPLE in wanted
            detector.wantsLong = Gesture.LONG in wanted
            detector.wantsTapHold = Gesture.TAP_HOLD in wanted
        }

        fun press(down: Long, up: Long) {
            clock.advanceTo(down)
            detector.down()
            clock.advanceTo(up)
            detector.up()
        }
    }

    private fun fired(wanted: Set<Gesture>, presses: List<LongRange>): List<Pair<Gesture, Long>> {
        val h = Harness(wanted)
        presses.forEach { h.press(it.first, it.last) }
        h.clock.advanceTo(10_000)
        return h.fired
    }

    private val first = 0L..50L
    private val second = 150L..200L
    private val third = 300L..350L
    private val onePress = listOf(first)
    private val hold = listOf(0L..1000L)
    private val twoPresses = listOf(first, second)
    private val pressThenHold = listOf(first, 150L..1150L)
    private val threePresses = listOf(first, second, third)

    private val none = emptySet<Gesture>()
    private val long = setOf(Gesture.LONG)
    private val double = setOf(Gesture.DOUBLE)
    private val tapHold = setOf(Gesture.TAP_HOLD)
    private val triple = setOf(Gesture.TRIPLE)
    private val combinations = listOf(
        none, long, double, tapHold, double + long, double + tapHold, long + tapHold, double + long + tapHold,
    )

    private fun assertFires(presses: List<LongRange>, expected: Map<Set<Gesture>, List<Pair<Gesture, Long>>>) {
        assertEquals("Every combination", 8, expected.size)
        expected.forEach { (wanted, gestures) -> assertEquals("$wanted", gestures, fired(wanted, presses)) }
    }

    @Test
    fun withoutATriplePressOnePressFiresAsInVersion13() {
        val afterTheWindow = listOf(Gesture.SINGLE to 400L)
        assertFires(onePress, mapOf(
            none to listOf(Gesture.SINGLE to 0L),
            long to listOf(Gesture.SINGLE to 50L),
            double to afterTheWindow,
            tapHold to afterTheWindow,
            double + long to afterTheWindow,
            double + tapHold to afterTheWindow,
            long + tapHold to afterTheWindow,
            double + long + tapHold to afterTheWindow,
        ))
    }

    @Test
    fun withoutATriplePressAHoldFiresAsInVersion13() {
        val whileHeld = listOf(Gesture.LONG to 650L)
        val afterTheWindow = listOf(Gesture.SINGLE to 1350L)
        assertFires(hold, mapOf(
            none to listOf(Gesture.SINGLE to 0L),
            long to whileHeld,
            double to afterTheWindow,
            tapHold to afterTheWindow,
            double + long to whileHeld,
            double + tapHold to afterTheWindow,
            long + tapHold to whileHeld,
            double + long + tapHold to whileHeld,
        ))
    }

    @Test
    fun withoutATriplePressTwoPressesFireAsInVersion13() {
        val onSecondDown = listOf(Gesture.DOUBLE to 150L)
        val onSecondUp = listOf(Gesture.DOUBLE to 200L)
        assertFires(twoPresses, mapOf(
            none to listOf(Gesture.SINGLE to 0L, Gesture.SINGLE to 150L),
            long to listOf(Gesture.SINGLE to 50L, Gesture.SINGLE to 200L),
            double to onSecondDown,
            tapHold to onSecondUp,
            double + long to onSecondDown,
            double + tapHold to onSecondUp,
            long + tapHold to onSecondUp,
            double + long + tapHold to onSecondUp,
        ))
    }

    @Test
    fun withoutATriplePressAPressThenAHoldFiresAsInVersion13() {
        val onSecondDown = listOf(Gesture.DOUBLE to 150L)
        val whileHeld = listOf(Gesture.TAP_HOLD to 800L)
        assertFires(pressThenHold, mapOf(
            none to listOf(Gesture.SINGLE to 0L, Gesture.SINGLE to 150L),
            long to listOf(Gesture.SINGLE to 50L, Gesture.LONG to 800L),
            double to onSecondDown,
            tapHold to whileHeld,
            double + long to onSecondDown,
            double + tapHold to whileHeld,
            long + tapHold to whileHeld,
            double + long + tapHold to whileHeld,
        ))
    }

    @Test
    fun withoutATriplePressThreePressesFireAsInVersion13() {
        val doubleOnDown = listOf(Gesture.DOUBLE to 150L, Gesture.SINGLE to 700L)
        val doubleOnUp = listOf(Gesture.DOUBLE to 200L, Gesture.SINGLE to 700L)
        assertFires(threePresses, mapOf(
            none to listOf(Gesture.SINGLE to 0L, Gesture.SINGLE to 150L, Gesture.SINGLE to 300L),
            long to listOf(Gesture.SINGLE to 50L, Gesture.SINGLE to 200L, Gesture.SINGLE to 350L),
            double to doubleOnDown,
            tapHold to doubleOnUp,
            double + long to doubleOnDown,
            double + tapHold to doubleOnUp,
            long + tapHold to doubleOnUp,
            double + long + tapHold to doubleOnUp,
        ))
    }

    /** [expected] gets the other Gestures that have an Action. */
    private fun assertFiresWithTriple(presses: List<LongRange>, expected: (Set<Gesture>) -> List<Pair<Gesture, Long>>) {
        for (others in combinations) assertEquals("Triple and $others", expected(others), fired(others + triple, presses))
    }

    @Test
    fun withATriplePressThreePressesFireOnlyItOnTheThirdDown() {
        assertFiresWithTriple(threePresses) { listOf(Gesture.TRIPLE to 300L) }
    }

    @Test
    fun withATriplePressTwoPressesFireADoublePressAfterTheWindow() {
        assertFiresWithTriple(twoPresses) { listOf(Gesture.DOUBLE to 550L) }
    }

    @Test
    fun withATriplePressOnePressFiresAfterTheWindow() {
        assertFiresWithTriple(onePress) { listOf(Gesture.SINGLE to 400L) }
    }

    @Test
    fun withATriplePressAHoldIsStillAHold() {
        assertFiresWithTriple(hold) { others ->
            listOf(if (Gesture.LONG in others) Gesture.LONG to 650L else Gesture.SINGLE to 1350L)
        }
    }

    @Test
    fun withATriplePressAPressThenAHoldIsStillTapThenHold() {
        assertFiresWithTriple(pressThenHold) { others ->
            listOf(if (Gesture.TAP_HOLD in others) Gesture.TAP_HOLD to 800L else Gesture.DOUBLE to 1500L)
        }
    }

    @Test
    fun holdingTheThirdPressIsATriplePressAndNothingElse() {
        assertFiresWithTriple(listOf(first, second, 300L..3000L)) { listOf(Gesture.TRIPLE to 300L) }
    }

    @Test
    fun aFourthPressStartsOver() {
        assertFiresWithTriple(threePresses + listOf(450L..500L)) {
            listOf(Gesture.TRIPLE to 300L, Gesture.SINGLE to 850L)
        }
    }

    @Test
    fun aThirdPressAfterTheWindowStartsOver() {
        assertFiresWithTriple(listOf(first, second, 549L..599L)) { listOf(Gesture.TRIPLE to 549L) }
        assertFiresWithTriple(listOf(first, second, 551L..601L)) {
            listOf(Gesture.DOUBLE to 550L, Gesture.SINGLE to 951L)
        }
    }

    /** An App rule, the lock screen or a changed setting can change what has an Action between two presses. */
    @Test
    fun losingTheTriplePressBetweenPressesStillCountsEveryPress() {
        fun lostBefore(edge: Int): List<Pair<Gesture, Long>> {
            val h = Harness(triple)
            listOf(0L, 50L, 150L, 200L, 300L, 350L).forEachIndexed { index, time ->
                h.clock.advanceTo(time)
                if (index == edge) h.want(none)
                if (index % 2 == 0) h.detector.down() else h.detector.up()
            }
            h.clock.advanceTo(10_000)
            return h.fired
        }
        // Already waiting for the third press, so it still counts.
        assertEquals(listOf(Gesture.TRIPLE to 300L), lostBefore(edge = 4))
        // From here on nothing waits, and the third press is a press of its own.
        assertEquals(listOf(Gesture.DOUBLE to 200L, Gesture.SINGLE to 300L), lostBefore(edge = 3))
        assertEquals(listOf(Gesture.DOUBLE to 150L, Gesture.SINGLE to 300L), lostBefore(edge = 2))
    }

    @Test
    fun gainingATriplePressAfterADoublePressRanDoesNotRunItToo() {
        val h = Harness(double)
        h.press(0, 50)
        h.press(150, 200)
        h.want(double + triple)
        h.press(300, 350)
        h.clock.advanceTo(10_000)
        assertEquals(listOf(Gesture.DOUBLE to 150L, Gesture.SINGLE to 700L), h.fired)
    }

    @Test
    fun resetForgetsTwoPressesThatWaitForAThird() {
        val h = Harness(double + triple)
        h.press(0, 50)
        h.press(150, 200)
        h.clock.advanceTo(250)
        h.detector.reset()
        h.press(300, 350)
        h.clock.advanceTo(10_000)
        assertEquals(listOf(Gesture.SINGLE to 700L), h.fired)
    }

    @Test
    fun onlyThePressThatRanTheTriplePressCountsAsHandled() {
        val h = Harness(double + triple)
        h.press(0, 50)
        h.clock.advanceTo(150)
        h.detector.down()
        assertFalse(h.detector.hasHandledPress)
        h.clock.advanceTo(200)
        h.detector.up()
        assertFalse(h.detector.hasHandledPress)
        h.clock.advanceTo(300)
        h.detector.down()
        assertTrue(h.detector.hasHandledPress)
        h.detector.up()
        assertFalse(h.detector.hasHandledPress)
    }

    /** Three presses with the spacing of the two double presses recorded on a Find X9. */
    private val recordedRhythms = listOf(
        listOf(0L..105L, 176L..277L, 352L..453L),
        listOf(0L..90L, 152L..262L, 304L..414L),
    )

    @Test
    fun threePressesAtTheRecordedSpacingAreATriplePress() {
        for (presses in recordedRhythms) {
            assertFiresWithTriple(presses) { listOf(Gesture.TRIPLE to presses.last().first) }
        }
    }

    /** Why [Config.canDetectTriple] is false for such a key: its next line comes before its release is known. */
    @Test
    fun aKeyWithoutExplicitEdgesReadsThreeQuickPressesAsOne() {
        for (presses in recordedRhythms) for (gap in RELEASE_GAP_RANGE_MS) {
            val h = Harness(double + triple)
            val release = Runnable { h.detector.up() }
            presses.flatMap { listOf(it.first, it.last) }.forEach { line ->
                h.clock.advanceTo(line)
                h.detector.down()
                h.clock.cancel(release)
                h.clock.schedule(release, gap)
            }
            h.clock.advanceTo(10_000)
            assertEquals("gap $gap", listOf(Gesture.SINGLE), h.fired.map { it.first })
        }
    }
}
