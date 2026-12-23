package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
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
}
