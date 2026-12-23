package com.heykay.snapkeymap.ui

import android.content.pm.PackageManager
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.LogSource
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.texts
import java.util.Date
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku

private const val SHIZUKU_LOG_REQUEST = 2

@Composable
internal fun StatusCard(
    warning: String?,
    waitingForShizuku: Boolean,
    onFix: () -> Unit,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    listening: Boolean,
    access: LogAccess,
    config: Config,
    last: SnapEngine.Detected?,
    lastKeySeenAt: Long?,
    listeningSince: Long?,
    logSource: LogSource?,
    precise: Boolean,
    inputLive: Boolean,
    canAskShizuku: Boolean,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val timeFormat = DateFormat.getTimeFormat(context)
    var showDetails by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val ready = warning == null && enabled && listening
    // Only "Last: …s ago" needs a clock, so only this card ticks, and only while it shows one.
    val now by produceState(SnapEngine.now(), ready, last, lifecycle) {
        if (ready && last != null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    value = SnapEngine.now()
                    delay(1000)
                }
            }
        }
    }
    val lastGesture = last?.let { stringResource(it.gesture.title).lowercase() }
    val (title, body) = when {
        warning != null -> stringResource(
            if (waitingForShizuku) R.string.shizuku_waiting_title else R.string.status_needs_attention,
        ) to warning
        !enabled -> stringResource(R.string.status_turned_off) to stringResource(R.string.status_off_body)
        !listening -> stringResource(R.string.status_paused) to stringResource(
            when (access) {
                LogAccess.WAITING -> waitingForLogsText(logSource)
                LogAccess.LIMITED -> R.string.status_access_declined
                else -> R.string.status_tap_connect
            },
        )
        else -> stringResource(R.string.status_ready) to if (last != null && lastGesture != null) {
            stringResource(R.string.last_gesture_ago, lastGesture, lastGestureAge(now - last.atMs, context.texts))
        } else stringResource(R.string.status_try_key)
    }

    val spokenState = if (ready && last != null && lastGesture != null) {
        // atMs counts from boot, so shift it to the wall clock before formatting it as a time.
        val wallOffset = System.currentTimeMillis() - SnapEngine.now()
        stringResource(
            R.string.last_gesture_at,
            lastGesture,
            java.text.DateFormat.getTimeInstance(java.text.DateFormat.MEDIUM).format(Date(wallOffset + last.atMs)),
        )
    } else body
    val switchLabel = stringResource(R.string.use_app)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ready) colors.primaryContainer else colors.surfaceContainerHighest,
            contentColor = if (ready) colors.onPrimaryContainer else colors.onSurface,
        ),
    ) {
        // On primaryContainer, the switch, buttons and secondary text take the card's content colour.
        val cardScheme = if (ready) colors.copy(
            primary = colors.onPrimaryContainer,
            onPrimary = colors.primaryContainer,
            onSurfaceVariant = colors.onPrimaryContainer,
            outline = colors.onPrimaryContainer,
        ) else colors
        MaterialTheme(colorScheme = cardScheme) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                                stateDescription = spokenState
                            })
                        Text(body, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.size(12.dp))
                    Switch(
                        checked = enabled,
                        onCheckedChange = onEnabledChange,
                        modifier = Modifier.semantics { contentDescription = switchLabel },
                    )
                }
                CardTextButton(
                    text = stringResource(if (showDetails) R.string.hide_details else R.string.details),
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = { showDetails = !showDetails },
                )
                if (showDetails) {
                    Text(
                        listOfNotNull(
                            listeningSince?.let { stringResource(R.string.listening_since, timeFormat.format(Date(it))) },
                            when {
                                listeningSince == null -> null
                                precise -> stringResource(R.string.source_precise_input)
                                logSource == LogSource.SHIZUKU && access == LogAccess.FULL ->
                                    stringResource(R.string.source_shizuku_logs)
                                config.needsLogAccess -> stringResource(R.string.source_system_logs)
                                else -> null
                            },
                            lastKeySeenAt?.let { stringResource(R.string.last_key_press, timeFormat.format(Date(it))) }
                                ?: stringResource(R.string.no_key_press),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = cardScheme.onSurfaceVariant,
                    )
                    if (config.needsLogAccess && ((config.inputKey == null &&
                        (inputLive || (logSource == LogSource.SHIZUKU && access == LogAccess.FULL))) ||
                        (config.logSignature?.hasExplicitKeyEdges == true && config.logKeyCode == null))) {
                        Text(
                            stringResource(R.string.teach_for_precise),
                            style = MaterialTheme.typography.bodySmall,
                            color = cardScheme.onSurfaceVariant,
                        )
                    }
                    Row(Modifier.offset(x = (-12).dp)) {
                        TextButton(onClick = { context.copyBugReport(config, precise) }) {
                            Text(stringResource(R.string.copy_report))
                        }
                        TextButton(onClick = { context.openBugForm(config, precise) }) {
                            Text(stringResource(R.string.report_bug))
                        }
                    }
                }
                if (warning != null) {
                    Button(onClick = onFix) {
                        Text(stringResource(if (waitingForShizuku) R.string.shizuku_open else R.string.fix))
                    }
                } else if (enabled && !listening && access != LogAccess.WAITING) {
                    Button(onClick = { SnapEngine.connect() }) { Text(stringResource(R.string.connect)) }
                }
                if (warning == null && enabled && canAskShizuku && config.needsLogAccess) {
                    var shizukuNote by rememberSaveable { mutableStateOf<String?>(null) }
                    DisposableEffect(Unit) {
                        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, result ->
                            if (requestCode == SHIZUKU_LOG_REQUEST && result != PackageManager.PERMISSION_GRANTED) {
                                shizukuNote = context.getString(R.string.shizuku_denied)
                            }
                        }
                        Shizuku.addRequestPermissionResultListener(listener)
                        onDispose { Shizuku.removeRequestPermissionResultListener(listener) }
                    }
                    Text(
                        shizukuNote ?: stringResource(R.string.shizuku_offer),
                        style = MaterialTheme.typography.bodySmall,
                        color = cardScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = {
                        shizukuNote = try {
                            if (Shizuku.shouldShowRequestPermissionRationale()) {
                                context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
                                    ?.let { context.openSafely(it) }
                                context.getString(R.string.shizuku_wont_ask)
                            } else {
                                Shizuku.requestPermission(SHIZUKU_LOG_REQUEST)
                                null
                            }
                        } catch (_: Exception) {
                            context.getString(R.string.shizuku_unavailable)
                        }
                    }) {
                        Text(stringResource(R.string.use_shizuku))
                    }
                }
            }
        }
    }
}
