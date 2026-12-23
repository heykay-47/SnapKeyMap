package com.heykay.snapkeymap.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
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

@Composable
internal fun StatusCard(
    status: HomeStatus,
    onFix: (HomeWarning) -> Unit,
    listening: Boolean,
    access: LogAccess,
    config: Config,
    last: SnapEngine.Detected?,
    lastKeySeenAt: Long?,
    listeningSince: Long?,
    logSource: LogSource?,
    precise: Boolean,
    inputLive: Boolean,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val timeFormat = DateFormat.getTimeFormat(context)
    var showDetails by rememberSaveable { mutableStateOf(false) }
    val warning = status.warning
    val ready = warning == null && status.on && listening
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
        !status.on -> stringResource(R.string.status_turned_off) to stringResource(R.string.status_off_body)
        warning != null -> stringResource(warning.title) to stringResource(warning.body)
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

    StatusColors(highlighted = ready) { container, content ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column {
                    Text(title, style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                            stateDescription = spokenState
                        })
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
                if (warning != null) {
                    // Turned off keeps the title, so the warning needs its own line.
                    if (!status.on) Text(stringResource(warning.body), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { onFix(warning) }) { Text(stringResource(warning.button)) }
                } else if (status.on && !listening && access != LogAccess.WAITING) {
                    Button(onClick = { SnapEngine.connect() }) { Text(stringResource(R.string.connect)) }
                }
                if (status.items.isNotEmpty()) SetupChecklist(status.items)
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (config.needsLogAccess && ((config.inputKey == null &&
                        (inputLive || (logSource == LogSource.SHIZUKU && access == LogAccess.FULL))) ||
                        (config.logSignature?.hasExplicitKeyEdges == true && config.logKeyCode == null))) {
                        Text(
                            stringResource(R.string.teach_for_precise),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(Modifier.offset(x = (-12).dp)) {
                        TextButton(onClick = { context.copyBugReport(config, precise) }) {
                            Text(stringResource(R.string.copy_report))
                        }
                        TextButton(onClick = { context.openBugForm(config, precise) }) {
                            Text(stringResource(R.string.report_bug))
                        }
                    }
                }
            }
        }
    }
}

/**
 * The colours of the main switch bar and the status card. On primaryContainer, the switch, buttons and secondary
 * text take the content colour.
 */
@Composable
internal fun StatusColors(highlighted: Boolean, block: @Composable (container: Color, content: Color) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scheme = if (highlighted) colors.copy(
        primary = colors.onPrimaryContainer,
        onPrimary = colors.primaryContainer,
        onSurfaceVariant = colors.onPrimaryContainer,
        outline = colors.onPrimaryContainer,
    ) else colors
    // One call for both states, so a change keeps the content's state, animation and TalkBack focus.
    MaterialTheme(colorScheme = scheme) {
        block(
            if (highlighted) colors.primaryContainer else colors.surfaceContainerHighest,
            if (highlighted) colors.onPrimaryContainer else colors.onSurface,
        )
    }
}
