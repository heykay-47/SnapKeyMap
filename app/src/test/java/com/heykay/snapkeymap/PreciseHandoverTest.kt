package com.heykay.snapkeymap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreciseHandoverTest {
    /** Routes edges the way SnapEngine does: each source drives its own detector while it is in charge. */
    private class Harness {
        var now = 0L
        val gestures = mutableListOf<Pair<Gesture, String>>()
        private val tasks = mutableMapOf<Runnable, Long>()
        private fun detector(source: String) = GestureDetector(
            schedule = { task, delay -> tasks[task] = now + delay },
            cancel = { tasks.remove(it); Unit },
            holdMs = { 650L },
            onGesture = { gestures += it to source },
        ).apply { wantsDouble = true }
        val logs = detector("logs")
        val input = detector("input")
        val handover = PreciseHandover({ logs.idle }) {
            logs.reset()
            input.reset()
        }

        fun at(time: Long): Harness {
            while (true) {
                val next = tasks.entries.minByOrNull { it.value } ?: break
                if (next.value > time) break
                now = next.value
                tasks.remove(next.key)
                next.key.run()
            }
            now = time
            return this
        }

        fun log(down: Boolean) {
            if (handover.precise) return
            if (down) logs.down() else logs.up()
        }

        fun getevent(down: Boolean) {
            handover.want(true)
            handover.onInputEdge(down)
            if (!handover.precise) return
            if (down) input.down() else input.up()
        }
    }

    @Test
    fun pressStartedInLogsEndsInLogsWhenGeteventFirstSeesItsRelease() {
        val h = Harness()
        h.at(0).log(down = true)
        h.at(80).getevent(down = false)
        h.at(95).log(down = false)
        h.at(1000)

        assertEquals(listOf(Gesture.SINGLE to "logs"), h.gestures)
        assertFalse(h.handover.precise)
    }

    @Test
    fun preciseInputTakesOverAtTheNextPressAndItsLateLogLinesAreDropped() {
        val h = Harness()
        h.at(0).log(down = true)
        h.at(80).getevent(down = false)
        h.at(95).log(down = false)
        h.at(2000).getevent(down = true)
        h.at(2015).log(down = true)
        h.at(2080).getevent(down = false)
        h.at(2095).log(down = false)
        h.at(3000)

        assertTrue(h.handover.precise)
        assertEquals(listOf(Gesture.SINGLE to "logs", Gesture.SINGLE to "input"), h.gestures)
    }

    @Test
    fun doublePressInFlightInLogsIsNotSplit() {
        val h = Harness()
        h.at(0).log(down = true)
        h.at(80).log(down = false)
        h.at(200).getevent(down = true)
        h.at(215).log(down = true)
        h.at(280).getevent(down = false)
        h.at(295).log(down = false)
        h.at(1000)

        assertEquals(listOf(Gesture.DOUBLE to "logs"), h.gestures)
    }

    @Test
    fun logDetectionTakesOverAtOnce() {
        val h = Harness()
        h.at(0).getevent(down = true)
        assertTrue(h.handover.precise)
        h.handover.want(false)
        assertFalse(h.handover.precise)
    }
}
