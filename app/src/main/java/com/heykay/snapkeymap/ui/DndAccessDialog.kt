package com.heykay.snapkeymap.ui

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.heykay.snapkeymap.canUseShizuku
import com.heykay.snapkeymap.grantDndAccessWithShizuku
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Closes itself when access is granted while it's open. With [onDontAskAgain], this is the access prompt an action
 * opens: it dismisses with Not now and offers a "Don't ask again" checkbox instead of Done.
 */
@Composable
internal fun DndAccessDialog(
    onDone: () -> Unit,
    forSilent: Boolean = false,
    onDontAskAgain: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val notifications = context.getSystemService(NotificationManager::class.java)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var shizukuError by remember { mutableStateOf<String?>(null) }
    var dontAskAgain by rememberSaveable { mutableStateOf(false) }
    val grantedAtOpen = rememberSaveable { notifications.isNotificationPolicyAccessGranted }
    val granted by produceState(notifications.isNotificationPolicyAccessGranted, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = notifications.isNotificationPolicyAccessGranted
                delay(1000)
            }
        }
    }
    val shizukuAvailable by produceState(canUseShizuku(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = canUseShizuku()
                delay(1000)
            }
        }
    }

    LaunchedEffect(granted) { if (granted && !grantedAtOpen) onDone() }

    val close = if (onDontAskAgain != null && dontAskAgain) onDontAskAgain else onDone
    val confirm = if (!granted && shizukuAvailable && shizukuError == null) {
        DialogAction(if (busy) "Waiting for Shizuku…" else "Allow with Shizuku") {
            busy = true
            scope.launch {
                val error = try {
                    val result = grantDndAccessWithShizuku(context)
                    if (notifications.isNotificationPolicyAccessGranted) {
                        null
                    } else {
                        result.output.trim().ifEmpty { "Access wasn't granted (exit ${result.exitCode}). Try Open settings." }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.message ?: "Couldn't allow access. Try Open settings."
                }
                // On success, stay busy until the poll sees the grant and closes the dialog.
                if (error != null) {
                    shizukuError = error
                    busy = false
                }
            }
        }
    } else {
        DialogAction("Open settings") {
            context.openSafely(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
    }

    SnapDialog(
        onDismissRequest = close,
        title = "Allow Do Not Disturb access?",
        body = if (forSilent) {
            "Without Shizuku, Silent needs this access and also turns on Do Not Disturb. Settings may call it Modes access."
        } else {
            "SnapKey Map needs this access to turn Do Not Disturb on and off. Settings may call it Modes access."
        },
        confirm = confirm,
        confirmEnabled = !busy,
        dismiss = DialogAction(if (onDontAskAgain == null) "Done" else "Not now", close),
    ) {
        if (granted) Text("Do Not Disturb access granted.") else shizukuError?.let { Text(it) }
        if (onDontAskAgain != null) DontAskAgainCheckbox(dontAskAgain) { dontAskAgain = it }
    }
}
