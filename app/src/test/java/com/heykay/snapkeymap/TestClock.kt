package com.heykay.snapkeymap

/** Runs what a [GestureDetector] schedules, at the time it was scheduled for. */
internal class TestClock {
    var now = 0L
        private set
    private val tasks = mutableMapOf<Runnable, Long>()

    fun schedule(task: Runnable, delay: Long) { tasks[task] = now + delay }
    fun cancel(task: Runnable) { tasks.remove(task) }

    fun advanceTo(time: Long) {
        while (true) {
            val next = tasks.entries.minByOrNull { it.value } ?: break
            if (next.value > time) break
            now = next.value
            tasks.remove(next.key)
            next.key.run()
        }
        now = time
    }
}
