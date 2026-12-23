package com.heykay.snapkeymap.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.LearnResult
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.LogAccessNeed
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.TeachingFailure
import com.heykay.snapkeymap.TeachingState

@Composable
fun LearnScreen(onDone: () -> Unit) {
    val activity = LocalActivity.current as ComponentActivity
    val run = remember(activity) { ViewModelProvider(activity)[TeachingRun::class.java] }
    // Saved, so the notice also shows when Android ended the app's process while the user was away.
    var stoppedByLeaving by rememberSaveable { mutableStateOf(false) }
    val teaching by SnapEngine.teaching.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val cancel = {
        run.cancel()
        SnapEngine.releaseTeachingLogs()
    }
    val leave = {
        stoppedByLeaving = false
        cancel()
        onDone()
    }
    val start = {
        stoppedByLeaving = false
        run.start()
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            // Rotation also stops the activity, but the user is still here and the run goes on.
            if (event == Lifecycle.Event.ON_STOP && !activity.isChangingConfigurations) {
                if (SnapEngine.teaching.value.losesProgressOnLeave) stoppedByLeaving = true
                cancel()
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (!activity.isChangingConfigurations) cancel()
        }
    }
    BackHandler(onBack = leave)

    SnapScaffold(title = "Teach your Snap Key", onBack = leave) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (val current = teaching.takeIf { run.handle != null }) {
                null, TeachingState.Closed -> Intro(stoppedByLeaving, onStart = start)
                TeachingState.Capturing, is TeachingState.Checking -> Running(run.prompt, progress = { run.progress }, onCancel = leave)
                else -> TeachingResult(
                    state = current,
                    onCheck = run::checkDifferentKey,
                    onSave = { if (run.save()) onDone() },
                    onRetry = start,
                    onBack = leave,
                )
            }
        }
    }
}

@Composable
private fun Intro(stoppedByLeaving: Boolean, onStart: () -> Unit) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val access by SnapEngine.logAccess.collectAsStateWithLifecycle()
    val logSource by SnapEngine.logSource.collectAsStateWithLifecycle()
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    val logNeed by rememberAccessChecks(
        config.needsLogAccess,
        read = SnapEngine::logAccessNeed,
        needsPoll = { config.needsLogAccess && it != LogAccessNeed.NONE },
    )
    val logReady = logNeed != LogAccessNeed.NONE || access == LogAccess.FULL

    if (stoppedByLeaving) {
        NoteCard(
            icon = Icons.Rounded.Info,
            title = "Teaching stopped",
            body = "Teaching stops when you leave the app or the screen turns off. Nothing from that try was saved. " +
                "Tap Start to try again.",
        )
    }
    Text(
        "You'll press the key 3 times, hold it once, then check a different key before saving. It takes about 30 seconds.",
        style = MaterialTheme.typography.bodyLarge,
    )
    NoteCard(
        icon = Icons.Rounded.Settings,
        title = "First: set Oppo's Snap Key action to None",
        body = stringResource(R.string.teach_oppo_action_body),
    ) {
        CardTextButton("Open phone settings") { context.openPhoneSettings() }
    }
    if (!serviceOn) {
        NoteCard(
            icon = Icons.Rounded.Warning,
            title = "Turn on the SnapKey Map service first",
            body = "Open accessibility settings and turn on SnapKey Map, then return here.",
            container = MaterialTheme.colorScheme.errorContainer,
        ) {
            CardTextButton("Open settings") { context.openAccessibilitySettings() }
        }
    }
    if (config.needsLogAccess && logNeed == LogAccessNeed.START_SHIZUKU) {
        NoteCard(
            icon = Icons.Rounded.Info,
            title = stringResource(R.string.shizuku_waiting_title),
            body = stringResource(R.string.shizuku_waiting_body),
        ) {
            CardTextButton(stringResource(R.string.shizuku_open)) { context.openShizuku() }
        }
    } else if (config.needsLogAccess && logNeed != LogAccessNeed.NONE) {
        NoteCard(
            icon = Icons.Rounded.Info,
            title = "No log access yet",
            body = "The app can only find the key if Android shares it directly. On Oppo phones it usually " +
                "doesn't, so you'll probably need the log access step.",
        )
    }
    if (logNeed == LogAccessNeed.NONE && access != LogAccess.FULL) {
        NoteCard(
            icon = Icons.Rounded.Info,
            title = "Connect to the system log",
            body = when (access) {
                LogAccess.WAITING -> stringResource(waitingForLogsText(logSource))
                LogAccess.LIMITED -> "Access was declined. Wait a minute, then tap Connect and choose Allow."
                else -> "Tap Connect. If Android asks, choose Allow."
            },
        ) {
            if (access != LogAccess.WAITING) {
                CardTextButton("Connect") { SnapEngine.prepareTeachingLogs() }
            }
        }
    }
    Button(
        onClick = onStart,
        enabled = serviceOn && logReady,
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Start") }
}

@Composable
private fun Running(state: LearnPrompt, progress: () -> Float, onCancel: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(64.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(state.prompt, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(state.detail, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = onCancel) { Text("Cancel") }
    }
}

/** Each result is a pane of its own, so TalkBack says its title when it replaces the last prompt. */
@Composable
private fun TeachingResult(
    state: TeachingState,
    onCheck: () -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    if (state is TeachingState.SaveFailed) {
        val title = "Couldn't save your key"
        NoteCard(
            icon = Icons.Rounded.Warning,
            title = title,
            modifier = Modifier.semantics { paneTitle = title },
            body = "The save was not confirmed. Your previous key is unchanged. Try saving again or cancel.",
            container = MaterialTheme.colorScheme.errorContainer,
        )
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Retry save") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        return
    }
    if (state is TeachingState.Failed) {
        val title = when (state.reason) {
            TeachingFailure.NOT_FOUND -> "Couldn't find your Snap Key"
            TeachingFailure.COLLISION -> "Your key was seen during the check"
            TeachingFailure.NO_DIFFERENT_KEY -> "Couldn't observe a different key"
            TeachingFailure.ACCESS_LOST -> "The check was interrupted"
        }
        val guidance = when (state.reason) {
            TeachingFailure.NOT_FOUND -> "Make sure access is connected. Press the Snap Key only when asked, then hold it at the end."
            TeachingFailure.COLLISION -> "Either you pressed the Snap Key, or the key you pressed looks the same to the app. " +
                "Try again, and press only a different key during the check."
            TeachingFailure.NO_DIFFERENT_KEY -> "Try again and press and release a volume key during the check. A complete press and release must be observable."
            TeachingFailure.ACCESS_LOST -> "Restore the service, full system logs and any required Shizuku input, then try again. Reconnecting alone cannot complete this check."
        }
        NoteCard(
            icon = Icons.Rounded.Warning,
            title = title,
            modifier = Modifier.semantics { paneTitle = title },
            body = "Nothing was saved. Your previous key is unchanged.\n\n$guidance",
            container = MaterialTheme.colorScheme.errorContainer,
        )
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        return
    }

    val seenAgain = (state as? TeachingState.Candidate)?.seenAgain == true
    val result = when (state) {
        is TeachingState.Candidate -> state.result
        is TeachingState.Ready -> state.result
        else -> return
    }
    val body = when (result) {
        is LearnResult.KeyEventFound -> "Your Snap Key talks to apps directly, so no log access is needed."
        is LearnResult.LogLineFound -> if (result.inputKey != null) {
            "The app will use precise key input while Shizuku runs, with the system log as a fallback."
        } else if (result.canDetectTriple) {
            "The app will spot your Snap Key in the system log."
        } else if (result.canDetectHold) {
            "The app will spot your Snap Key in the system log. Your phone doesn't report when you let go of " +
                "the key, so triple press doesn't work. The other gestures do."
        } else {
            "The app will spot your Snap Key in the system log. Your phone doesn't report holding the " +
                "key, so press and double press work, but triple press, press & hold and tap then hold don't."
        }
        LearnResult.NothingFound -> ""
    }
    val title = when {
        state is TeachingState.Ready -> "Different-key check passed"
        seenAgain -> "Check a different key again"
        else -> "Key found. Not saved yet."
    }
    NoteCard(
        icon = if (seenAgain) Icons.Rounded.Info else Icons.Rounded.CheckCircle,
        title = title,
        modifier = Modifier.semantics { paneTitle = title },
        body = if (seenAgain) {
            "The app saw your key again before you saved it, so the check no longer counts.\n\n" +
                "If you pressed the Snap Key, run the check again and don't press the Snap Key until you've saved. " +
                "If you pressed a different key, the app can't tell the two apart, so teach the Snap Key again.\n\n" +
                "Nothing has been saved yet."
        } else body + if (state is TeachingState.Ready) {
            "\n\nThis check covers the key you pressed, not every possible key. Save this key?"
        } else {
            "\n\nCheck a different key before saving. Your previous key is still unchanged."
        },
        container = MaterialTheme.colorScheme.primaryContainer,
    )
    if (result is LearnResult.LogLineFound) {
        result.inputKey?.let { key ->
            Text("Matched input key: ${key.code}", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "Matched log line: ${result.signature.tag}: ${result.signature.message}",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (state is TeachingState.Ready) {
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Save key") }
    } else {
        Button(onClick = onCheck, modifier = Modifier.fillMaxWidth()) { Text("Check a different key") }
    }
    TextButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Teach it again") }
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
}
