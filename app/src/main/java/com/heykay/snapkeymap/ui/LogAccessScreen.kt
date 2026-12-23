package com.heykay.snapkeymap.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.GrantMethod
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.ShizukuGrantResult
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.canUseShizuku
import com.heykay.snapkeymap.grantLogAccessWithShizuku
import com.heykay.snapkeymap.grantRefusal
import com.heykay.snapkeymap.logGrantMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

private const val PLATFORM_TOOLS_URL = "https://developer.android.com/tools/releases/platform-tools"
private const val SHIZUKU_REQUEST = 1
internal const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
private const val COMPUTER_FALLBACK = "or choose the computer method."

@Composable
fun LogAccessScreen(onDone: () -> Unit) {
    val currentOnDone by rememberUpdatedState(onDone)
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val grant by rememberAccessChecks(
        config.grantMethod,
        read = ::readLogGrant,
        needsPoll = { it.needsPoll(config.grantMethod) },
    )
    val granting = remember { mutableStateOf(false) }
    // Without READ_LOGS the user continues with a button, so the grant can finish and its error can be read.
    val granted = grant.logs && grant.isDone(config.grantMethod)
    val grantedOnEntry = remember { granted }
    LaunchedEffect(granted) {
        if (granted && !grantedOnEntry) {
            if (SnapEngine.logAccess.value == LogAccess.OFF) SnapEngine.connect()
            currentOnDone()
        }
    }
    SnapScaffold(title = "One-time log access", onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (grantedOnEntry) {
                Text("Log access is granted. It stays after restarts and app updates.")
                Button(onClick = onDone) { Text("Continue") }
            }
            LogAccessInstructions(
                grant, granting,
                onContinue = {
                    SnapEngine.store.update { it.copy(grantMethod = GrantMethod.SHIZUKU) }
                    if (SnapEngine.logAccess.value == LogAccess.OFF) SnapEngine.connect()
                    onDone()
                },
            )
        }
    }
}

@Composable
internal fun LogAccessInstructions(
    access: LogGrant,
    granting: MutableState<Boolean>,
    method: GrantMethod? = null,
    onContinue: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shizukuRunning by remember { mutableStateOf(runCatching { Shizuku.pingBinder() }.getOrDefault(false)) }
    var busy by granting
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    val grant = rememberUpdatedState<() -> Unit> {
        scope.launch {
            try {
                val result = try {
                    grantLogAccessWithShizuku(context)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ShizukuGrantResult(-1, e.message ?: "Shizuku isn't available.")
                }
                val granted = SnapEngine.hasLogPermission()
                val refusal = grantRefusal(result)
                message = if (refusal != null && !granted && canUseShizuku()) {
                    context.getString(R.string.log_permission_refused, refusal)
                } else logGrantMessage(result, granted)
            } finally {
                busy = false
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, result ->
            // Not gated on busy: after a rotation busy is reset, but the answer to our request still counts.
            if (requestCode == SHIZUKU_REQUEST) {
                if (result == PackageManager.PERMISSION_GRANTED) {
                    busy = true
                    grant.value()
                } else {
                    busy = false
                    message = "Shizuku permission denied. Allow SnapKey Map in Shizuku's authorized apps, $COMPUTER_FALLBACK"
                }
            }
        }
        val binderReceived = Shizuku.OnBinderReceivedListener { shizukuRunning = true }
        val binderDead = Shizuku.OnBinderDeadListener {
            shizukuRunning = false
            if (busy) {
                busy = false
                message = "Shizuku disconnected. Start Shizuku again and retry, $COMPUTER_FALLBACK"
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        onDispose {
            Shizuku.removeRequestPermissionResultListener(listener)
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            "Grant system log access once. The permission stays after restarts and app updates.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "Oppo keeps the key private, so the app checks system logs to detect it. Log access can see " +
                "more than key events. Lines stay on your phone, are checked in memory, and are not saved as a log. " +
                "Teaching temporarily keeps observations and saves one learned signature.",
        )
        Text(
            if (method == GrantMethod.ADB) {
                "Android asks for one-time device-log access after each app or phone restart and may ask " +
                    "again when the reader reconnects. Choose Allow when asked."
            } else {
                "While Shizuku is running and SnapKey Map is allowed in it, the app reads logs as the shell user " +
                    "without the device-logs prompt. Otherwise, Android asks for one-time device-log access " +
                    "after each app or phone restart and may ask again on reconnect."
            },
        )
        if (method != GrantMethod.ADB) {
            Text(
                if (shizukuRunning) "Shizuku is running. Allow SnapKey Map when Shizuku asks."
                else "Start Shizuku with Wireless debugging, then return here.",
            )
            TextButton(onClick = { context.openShizukuGuide() }) { Text("Shizuku setup guide") }
            Column {
                Button(
                    enabled = shizukuRunning && !busy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        busy = true
                        message = null
                        try {
                            if (Shizuku.isPreV11()) {
                                busy = false
                                message = "Update Shizuku to version 11 or newer, $COMPUTER_FALLBACK"
                            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                                grant.value()
                            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                                busy = false
                                message = "Shizuku won't ask again. Open Shizuku and allow SnapKey Map in its authorized apps, $COMPUTER_FALLBACK"
                            } else {
                                Shizuku.requestPermission(SHIZUKU_REQUEST)
                            }
                        } catch (_: Exception) {
                            busy = false
                            message = "Shizuku isn't available. Start Shizuku again and retry, $COMPUTER_FALLBACK"
                        }
                    },
                ) { Text(if (busy) "Waiting for Shizuku…" else "Grant with Shizuku") }
                SpokenMessage(message, gap = 20.dp) {
                    SelectionContainer { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        if (access.onlyShizuku && !busy) {
            Text(stringResource(R.string.log_only_shizuku), style = MaterialTheme.typography.bodyMedium)
            if (message == null) {
                Text(stringResource(R.string.log_grant_too), style = MaterialTheme.typography.bodyMedium)
            }
            if (onContinue != null) Button(onClick = onContinue) { Text("Continue") }
        }
        if (method != GrantMethod.SHIZUKU) AdbLogAccessInstructions()
    }
}

internal fun Context.openShizukuGuide() =
    openSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/guide/setup/")))

internal fun Context.openShizuku() {
    packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.let { openSafely(it) } ?: openShizukuGuide()
}

@Composable
private fun AdbLogAccessInstructions() {
    val context = LocalContext.current
    val command = "adb shell pm grant ${context.packageName} android.permission.READ_LOGS"
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text("Using a computer", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        GuideStep(
            1,
            "Turn on USB debugging",
            "Settings › About device › Version: tap Build number 7 times. Then go to Settings › " +
                "Additional settings › Developer options and turn on USB debugging. If ColorOS blocks " +
                "the grant, turn on Disable permission monitoring, read the warning and restart the phone before retrying.",
        ) {
            OutlinedButton(onClick = {
                context.openSafely(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            }) { Text("Open developer options") }
        }
        GuideStep(
            2,
            "Get ADB on your computer",
            "Download Google's free SDK Platform-Tools for Windows, Mac or Linux and unzip it. " +
                "Open a terminal (Command Prompt on Windows) in the unzipped platform-tools folder.",
        ) {
            OutlinedButton(onClick = { context.shareText(PLATFORM_TOOLS_URL) }) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Send the link to my computer")
            }
        }
        GuideStep(
            3,
            "Plug in and run one command",
            "Connect the phone with a USB cable and tap Allow on the phone's pop-up. Then type this " +
                "and press Enter. In PowerShell, type .\\adb instead of adb.",
        ) {
            SelectionContainer {
                Text(
                    command,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { context.copyText(command) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Copy")
                }
                TextButton(onClick = { context.shareText(command) }) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Share")
                }
            }
        }
        GuideStep(4, "Come back here", "This screen notices the change by itself.")
    }
}

@Composable
private fun GuideStep(number: Int, title: String, body: String, content: @Composable () -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$number. $title", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(body, style = MaterialTheme.typography.bodyMedium)
        content()
    }
}
