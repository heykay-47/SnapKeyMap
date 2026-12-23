package com.heykay.snapkeymap.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.ZonedDateTime
import java.util.Date
import java.util.TimeZone
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** The time of a minute of the day in the phone's 12 or 24-hour format. UTC, because every day there has every minute. */
internal fun Context.phoneTime(minuteOfDay: Int): String =
    DateFormat.getTimeFormat(this).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(minuteOfDay * 60_000L))

/**
 * The time, read again at each new minute, when the user sets the clock, its format or the time zone, and when the
 * screen starts.
 */
@Composable
internal fun rememberNow(): ZonedDateTime {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(ZonedDateTime.now(), context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            clockChanges(context).collect { value = ZonedDateTime.now() }
        }
    }
    return now
}

/** [phoneTime] for text that stays on the screen. It is a new function when the clock is read again, so the text follows. */
@Composable
internal fun rememberPhoneTime(): (Int) -> String {
    val context = LocalContext.current
    val now = rememberNow()
    return remember(context, now) { { minute -> context.phoneTime(minute) } }
}

private fun clockChanges(appContext: Context): Flow<Unit> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_TIME_TICK)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }
    ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    trySend(Unit)
    awaitClose { appContext.unregisterReceiver(receiver) }
}
