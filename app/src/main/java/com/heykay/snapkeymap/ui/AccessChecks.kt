package com.heykay.snapkeymap.ui

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.heykay.snapkeymap.GrantMethod
import com.heykay.snapkeymap.ShizukuAccess
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.readShizukuAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

private const val POLL_MS = 1000L

/** Hidden in PowerManager, but the system sends it to every registered receiver of the phone's main user. */
private const val ACTION_BATTERY_EXEMPTIONS_CHANGED = "android.os.action.POWER_SAVE_WHITELIST_CHANGED"

internal data class LogGrant(val logs: Boolean, val shizuku: ShizukuAccess) {
    /** The app can read the log, but only while Shizuku runs. */
    val onlyShizuku get() = !logs && shizuku.usable

    fun isDone(method: GrantMethod?): Boolean = shizuku.usable || (logs && method != GrantMethod.SHIZUKU)

    /** Android doesn't announce a READ_LOGS grant, so a grant from a computer has to be polled for. */
    fun needsPoll(method: GrantMethod?): Boolean = !logs || (method == GrantMethod.SHIZUKU && shizuku.needsPoll)
}

/** The log access method setup shows as chosen: what the user [picked] on the page, else what is [saved], else a guess. */
internal fun setupMethod(picked: GrantMethod?, saved: GrantMethod?, shizukuRunning: Boolean): GrantMethod =
    picked ?: saved ?: if (shizukuRunning) GrantMethod.SHIZUKU else GrantMethod.ADB

internal fun readLogGrant() = LogGrant(SnapEngine.hasLogPermission(), readShizukuAccess())

/**
 * Runs [read] off the main thread when the screen starts or resumes, and when Android or Shizuku announces a change.
 * While [needsPoll] says the screen waits for a grant that nobody announces, it also reads every second.
 * Pass whatever [read] and [needsPoll] capture as [keys].
 */
@Composable
internal fun <T> rememberAccessChecks(
    vararg keys: Any?,
    read: () -> T,
    needsPoll: (T) -> Boolean,
): State<T> {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Seeded with a real read, so the first frame doesn't guess that access is missing.
    return produceState(remember { read() }, lifecycle, *keys) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            recheck(
                signals = accessSignals(context, lifecycle),
                pollMs = POLL_MS,
                read = { withContext(Dispatchers.IO) { read() } },
                needsPoll = needsPoll,
            ).collect { value = it }
        }
    }
}

/** Reads once, then again after each signal, or after [pollMs] while the last value [needsPoll]. */
internal fun <T> recheck(
    signals: Flow<Unit>,
    pollMs: Long,
    read: suspend () -> T,
    needsPoll: (T) -> Boolean,
): Flow<T> = flow {
    coroutineScope {
        // Holds a signal that arrives during a read, so that read is followed by another.
        val changed = Channel<Unit>(Channel.CONFLATED)
        launch { signals.collect { changed.trySend(Unit) } }
        while (true) {
            val value = read()
            emit(value)
            if (needsPoll(value)) withTimeoutOrNull(pollMs) { changed.receive() } else changed.receive()
        }
    }
}

/**
 * [appContext] must be the application's. A rotation destroys the activity before this flow is closed, and Android
 * has already dropped an activity's receivers by then, so unregistering would throw.
 */
private fun accessSignals(appContext: Context, lifecycle: Lifecycle): Flow<Unit> = callbackFlow {
    val resumed = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME) trySend(Unit)
    }
    val binderReceived = Shizuku.OnBinderReceivedListener { trySend(Unit) }
    val binderDead = Shizuku.OnBinderDeadListener { trySend(Unit) }
    val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> trySend(Unit) }
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val filter = IntentFilter().apply {
        addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED)
        addAction(NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED)
        addAction(ACTION_BATTERY_EXEMPTIONS_CHANGED)
    }
    lifecycle.addObserver(resumed)
    Shizuku.addBinderReceivedListener(binderReceived)
    Shizuku.addBinderDeadListener(binderDead)
    Shizuku.addRequestPermissionResultListener(permissionResult)
    ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    // The first read may have run before these were registered, so read once more.
    trySend(Unit)
    awaitClose {
        lifecycle.removeObserver(resumed)
        Shizuku.removeBinderReceivedListener(binderReceived)
        Shizuku.removeBinderDeadListener(binderDead)
        Shizuku.removeRequestPermissionResultListener(permissionResult)
        appContext.unregisterReceiver(receiver)
    }
}
