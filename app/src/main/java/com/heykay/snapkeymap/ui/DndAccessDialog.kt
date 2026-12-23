package com.heykay.snapkeymap.ui

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.heykay.snapkeymap.ShizukuAccess
import com.heykay.snapkeymap.ShizukuGrantResult
import com.heykay.snapkeymap.dndGrantError
import com.heykay.snapkeymap.grantDndAccessWithShizuku
import com.heykay.snapkeymap.readShizukuAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class DndChecks(val granted: Boolean, val shizuku: ShizukuAccess)

/**
 * Closes itself when access is granted while it's open. With [onDontAskAgainChange], this is the access prompt an action
 * opens: it dismisses with Not now and offers a "Don't ask again" checkbox instead of Done.
 */
@Composable
internal fun DndAccessDialog(
    onDone: () -> Unit,
    forSilent: Boolean = false,
    dontAskAgain: Boolean = false,
    onDontAskAgainChange: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val notifications = context.getSystemService(NotificationManager::class.java)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var shizukuError by rememberSaveable { mutableStateOf<String?>(null) }
    val grantedAtOpen = rememberSaveable { notifications.isNotificationPolicyAccessGranted }
    val checks by rememberAccessChecks(
        read = { DndChecks(notifications.isNotificationPolicyAccessGranted, readShizukuAccess()) },
        needsPoll = { !it.granted && it.shizuku.needsPoll },
    )
    val granted = checks.granted

    LaunchedEffect(granted) {
        if (granted && !grantedAtOpen) {
            // With access granted there is nothing to stop asking about, and a later loss should ask again.
            onDontAskAgainChange?.invoke(false)
            onDone()
        }
    }

    val confirm = if (!granted && checks.shizuku.allowed && shizukuError == null) {
        DialogAction(if (busy) "Waiting for Shizuku…" else "Allow with Shizuku") {
            busy = true
            scope.launch {
                val error = try {
                    val result = grantDndAccessWithShizuku(context)
                    if (notifications.isNotificationPolicyAccessGranted) {
                        null
                    } else {
                        dndGrantError(result)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    dndGrantError(ShizukuGrantResult(-1, e.message.orEmpty()))
                }
                shizukuError = error
                busy = false
            }
        }
    } else {
        DialogAction("Open settings") {
            context.openSafely(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
    }

    SnapDialog(
        onDismissRequest = onDone,
        title = "Allow Do Not Disturb access?",
        confirm = confirm,
        confirmEnabled = !busy,
        dismiss = DialogAction(if (granted) "Done" else "Not now", onDone),
    ) {
        Column {
            Text(
                if (forSilent) {
                    "Without Shizuku, Silent needs this access and also turns on Do Not Disturb. Settings may call it Modes access."
                } else {
                    "SnapKey Map needs this access to turn Do Not Disturb on and off. Settings may call it Modes access."
                },
            )
            SpokenMessage(if (granted) "Do Not Disturb access granted." else shizukuError, gap = 12.dp) { Text(it) }
        }
        if (onDontAskAgainChange != null) DontAskAgainCheckbox(dontAskAgain, onDontAskAgainChange)
    }
}
