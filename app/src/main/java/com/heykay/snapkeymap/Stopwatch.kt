package com.heykay.snapkeymap

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences

/**
 * The one stopwatch that every Stopwatch action shares. It has its own file, because it isn't a setting and no backup
 * contains it. Times come from SystemClock.elapsedRealtime, which ignores date changes but restarts at zero after a
 * reboot, so a start counts only while Android's boot count is the same.
 */
internal class Stopwatch(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("stopwatch", Context.MODE_PRIVATE))

    fun start(nowMs: Long, bootCount: Int) {
        prefs.edit().putLong("started_at", nowMs).putInt("boot_count", bootCount).apply()
    }

    /** Returns how long it ran, or null if it wasn't running. */
    fun stop(nowMs: Long, bootCount: Int): Long? {
        val startedAt = prefs.getLong("started_at", -1)
        val running = startedAt in 0..nowMs && prefs.getInt("boot_count", -1) == bootCount
        prefs.edit().clear().apply()
        return if (running) nowMs - startedAt else null
    }
}

/** Tenths of a second, or whole seconds from an hour on. Rounds down, like a clock. */
internal fun stopwatchTime(texts: Texts, ms: Long): String {
    val seconds = ms / 1000
    val minutes = seconds / 60
    return if (minutes < 60) texts.get(R.string.stopwatch_time, minutes, seconds % 60, ms / 100 % 10)
    else texts.get(R.string.stopwatch_time_hours, minutes / 60, minutes % 60, seconds % 60)
}

/** The Stop button in the running stopwatch's notification. */
class StopwatchStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ActionRunner.stopStopwatch(context.applicationContext)
    }
}
