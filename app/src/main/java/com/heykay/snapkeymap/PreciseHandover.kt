package com.heykay.snapkeymap

/**
 * Hands detection between log lines and precise input without cutting a press in half. Log detection
 * takes over at once. Precise input takes over only at a press of the learned key that starts while
 * the log side has no press in flight, so one source sees each press from start to end.
 */
internal class PreciseHandover(private val logIdle: () -> Boolean, private val onSwitch: (Boolean) -> Unit) {
    var precise = false
        private set
    private var wanted = false

    /** Whether precise input can see the Snap Key. */
    fun want(value: Boolean) {
        wanted = value
        if (!value && precise) switch(false)
    }

    /** Call before an edge of the learned key from precise input is used. */
    fun onInputEdge(down: Boolean) {
        if (wanted && !precise && down && logIdle()) switch(true)
    }

    private fun switch(value: Boolean) {
        precise = value
        onSwitch(value)
    }
}
