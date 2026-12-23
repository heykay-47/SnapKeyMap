package com.heykay.snapkeymap.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.heykay.snapkeymap.AccessNeed
import com.heykay.snapkeymap.AccessPrompts
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.ActionRunner
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.SettingsBackup
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.LogAccessNeed
import com.heykay.snapkeymap.LogSource
import com.heykay.snapkeymap.MAX_HOLD_MS
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.TIMING_STEP_MS
import com.heykay.snapkeymap.buildReport
import com.heykay.snapkeymap.bugReportUrl
import com.heykay.snapkeymap.gatherReportInfo
import com.heykay.snapkeymap.minShownHoldMs
import com.heykay.snapkeymap.shownHoldMs
import com.heykay.snapkeymap.actionSummary
import com.heykay.snapkeymap.texts
import com.heykay.snapkeymap.withUnlockedOnly
import java.time.LocalDate
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private const val SHIZUKU_LOG_REQUEST = 2

private data class HomeChecks(
    val logNeed: LogAccessNeed,
    val notificationsAllowed: Boolean,
    val backgroundAllowed: Boolean,
    val canAskShizuku: Boolean,
)

private fun readHomeChecks(context: Context) = HomeChecks(
    logNeed = SnapEngine.logAccessNeed(),
    notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled(),
    backgroundAllowed = context.getSystemService(PowerManager::class.java)
        .isIgnoringBatteryOptimizations(context.packageName),
    canAskShizuku = runCatching {
        Shizuku.pingBinder() && !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false),
)

@Composable
fun HomeScreen(
    onPick: (Gesture) -> Unit,
    onLearn: () -> Unit,
    onLogAccess: () -> Unit,
    onAbout: () -> Unit,
    onHelp: () -> Unit,
    onThemes: () -> Unit,
) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val access by SnapEngine.logAccess.collectAsStateWithLifecycle()
    val precise by SnapEngine.preciseDetection.collectAsStateWithLifecycle()
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val last by SnapEngine.lastGesture.collectAsStateWithLifecycle()
    val lastKeySeenAt by SnapEngine.lastKeySeenAt.collectAsStateWithLifecycle()
    val listeningSince by SnapEngine.listeningSince.collectAsStateWithLifecycle()
    val logSource by SnapEngine.logSource.collectAsStateWithLifecycle()
    val inputLive by SnapEngine.inputLive.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val layoutDirection = LocalLayoutDirection.current
    var showTiming by rememberSaveable { mutableStateOf(false) }
    var showPausedApps by rememberSaveable { mutableStateOf(false) }
    var showDndDialog by rememberSaveable { mutableStateOf(false) }
    var showUnlockHint by rememberSaveable { mutableStateOf(false) }
    var showBackupWarning by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<SettingsBackup?>(null) }
    val installed = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    val whatsNew = remember {
        runCatching { context.assets.open("whats_new.txt").bufferedReader().use { it.readText().trim() } }
            .getOrNull()?.takeIf { it.isNotEmpty() }
    }
    var dialogs by rememberSaveable {
        mutableStateOf(homeDialogs(config, installed.longVersionCode.toInt(), whatsNew != null))
    }
    val backupFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) writeBackup(context, uri, SnapEngine.store.config.value)
    }
    // The picked file survives rotation; the parsed backup is read from it again if the dialog was showing.
    var restoreUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val restoreFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) restoreUri = uri
    }
    var showChooseAgain by rememberSaveable { mutableStateOf(false) }
    val chooseRestoreFile = {
        try {
            restoreFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No file picker available", Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(restoreUri) {
        val uri = restoreUri ?: return@LaunchedEffect
        when (val file = withContext(Dispatchers.IO) { readBackup { context.contentResolver.openInputStream(uri) } }) {
            is BackupFile.Ready -> pendingRestore = file.backup
            is BackupFile.Invalid -> {
                restoreUri = null
                Toast.makeText(context, file.message, Toast.LENGTH_LONG).show()
            }
            BackupFile.NoAccess -> {
                restoreUri = null
                showChooseAgain = true
            }
        }
    }
    val pausedSummary by produceState("None", config.pausedApps, resumes, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            value = withContext(Dispatchers.Default) {
                if (config.pausedApps.isEmpty()) "None" else {
                    val pm = context.packageManager
                    config.pausedApps.mapNotNull { packageName ->
                        runCatching { pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString() }.getOrNull()
                    }.sortedBy { it.lowercase() }.joinToString(", ")
                        .takeIf { it.isNotEmpty() } ?: "${config.pausedApps.size} apps"
                }
            }
        }
    }
    val checks by rememberAccessChecks(
        serviceOn, config.needsLogAccess, config.enabled,
        read = { readHomeChecks(context) },
        // Only while the status card asks for one of these grants. Without the service, it asks for that first.
        needsPoll = {
            serviceOn && ((config.needsLogAccess && it.logNeed != LogAccessNeed.NONE) || (config.enabled && it.canAskShizuku))
        },
    )
    val logNeed = if (config.needsLogAccess) checks.logNeed else LogAccessNeed.NONE
    val waitingForShizuku = serviceOn && config.enabled && logNeed == LogAccessNeed.START_SHIZUKU
    val warning = when {
        !serviceOn -> stringResource(
            if (config.needsLogAccess) R.string.service_off_logs else R.string.service_off_key_event,
        )
        logNeed == LogAccessNeed.GRANT -> "Log access is missing. Grant it again to detect the key."
        logNeed == LogAccessNeed.ALLOW_SHIZUKU -> stringResource(R.string.shizuku_not_allowed)
        waitingForShizuku -> stringResource(R.string.shizuku_waiting_body)
        !config.isTaught -> "Teach the Snap Key again so it can be detected."
        else -> null
    }

    SnapScaffold(
        title = "SnapKey Map",
        titleLeadingContent = {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) {
                Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null,
                    modifier = Modifier.matchParentSize())
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null,
                    modifier = Modifier.matchParentSize().graphicsLayer(scaleX = 1.4f, scaleY = 1.4f))
            }
        },
        actions = {
            IconButton(onClick = onThemes) {
                Icon(config.theme.icon, contentDescription = "Theme")
            }
            IconButton(onClick = onHelp) {
                Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "Help")
            }
            IconButton(onClick = onAbout) {
                Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.about_title))
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                top = padding.calculateTopPadding() + 16.dp,
                end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                StatusCard(
                    warning = warning,
                    waitingForShizuku = waitingForShizuku,
                    onFix = {
                        when {
                            !serviceOn -> context.openAccessibilitySettings()
                            waitingForShizuku -> context.openShizuku()
                            logNeed == LogAccessNeed.GRANT || logNeed == LogAccessNeed.ALLOW_SHIZUKU -> onLogAccess()
                            else -> onLearn()
                        }
                    },
                    enabled = config.enabled,
                    onEnabledChange = { on -> SnapEngine.store.update { it.copy(enabled = on) } },
                    listening = !config.needsLogAccess || precise || access == LogAccess.FULL,
                    access = access,
                    config = config,
                    last = last,
                    lastKeySeenAt = lastKeySeenAt,
                    listeningSince = listeningSince,
                    logSource = logSource,
                    precise = precise,
                    inputLive = inputLive,
                    canAskShizuku = checks.canAskShizuku,
                )
            }

            item {
                TextButton(onClick = onLearn, modifier = Modifier.fillMaxWidth()) {
                    Text("Teach the Snap Key again")
                }
            }
            item { SectionHeader("What the Snap Key does") }
            item {
                SettingsCard {
                    Gesture.DETECTED.forEachIndexed { index, gesture ->
                        if (index > 0) HorizontalDivider()
                        GestureRow(
                            gesture = gesture,
                            action = config.action(gesture),
                            available = config.canDetect(gesture),
                            unlockedOnly = gesture in config.unlockedOnly,
                            onUnlockedOnlyChange = { on ->
                                SnapEngine.store.update { it.withUnlockedOnly(gesture, on) }
                                if (on && !config.unlockHintShown) showUnlockHint = true
                            },
                            onClick = { onPick(gesture) },
                            onTry = {
                                ActionRunner.runGesture(
                                    SnapAccessibilityService.instance ?: context,
                                    config,
                                    gesture,
                                    config.action(gesture),
                                    alwaysConfirm = true,
                                )
                            },
                        )
                    }
                }
            }
            if (config.action(Gesture.DOUBLE) != SnapAction.NoAction || config.action(Gesture.TAP_HOLD) != SnapAction.NoAction) {
                item {
                    Text(
                        "With a double press or tap, then hold set, a single press waits a split second to see if a second press follows.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                SettingsCard {
                    ListItem(
                        modifier = Modifier.clickable { showTiming = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Timing") },
                        leadingContent = { Icon(Icons.Rounded.AvTimer, contentDescription = null) },
                        supportingContent = { Text("Double ${config.doublePressWindowMs} ms · Hold ${config.shownHoldMs} ms", maxLines = 1) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.toggleable(
                            value = config.showConfirmations,
                            role = Role.Switch,
                            onValueChange = { on -> SnapEngine.store.update { it.copy(showConfirmations = on) } },
                        ),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Show confirmations") },
                        supportingContent = { Text("Pop-ups such as Vibrate or Do Not Disturb on. Errors always show.") },
                        trailingContent = { Switch(checked = config.showConfirmations, onCheckedChange = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable { showPausedApps = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Pause in apps") },
                        leadingContent = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                        supportingContent = { Text(pausedSummary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable {
                            AccessPrompts.askAgain(AccessNeed.DO_NOT_DISTURB)
                            showDndDialog = true
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Do Not Disturb access") },
                        leadingContent = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                        supportingContent = { Text("For Do Not Disturb and Silent actions") },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                }
            }
            item { SectionHeader("Backup") }
            item {
                SettingsCard {
                    ListItem(
                        modifier = Modifier.clickable { showBackupWarning = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Back up settings") },
                        leadingContent = { Icon(Icons.Rounded.Save, contentDescription = null) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable(onClick = chooseRestoreFile),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("Restore settings") },
                        leadingContent = { Icon(Icons.Rounded.Restore, contentDescription = null) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                }
            }
            item { SectionHeader("Tips") }
            item {
                NoteCard(
                    icon = Icons.Rounded.Settings,
                    title = "Set Oppo's own Snap Key action to None",
                    body = "Settings › Snap Key. Otherwise Oppo's action runs as well as yours.",
                ) {
                    CardTextButton("Open phone settings") { context.openPhoneSettings() }
                }
            }
            if (!checks.notificationsAllowed) {
                item {
                    NoteCard(
                        icon = Icons.Rounded.Notifications,
                        title = "Allow notifications",
                        body = "Only to tell you when detection pauses. Your actions work without them.",
                    ) {
                        CardTextButton("Open settings") { context.openNotificationSettings() }
                    }
                }
            }
            if (!checks.backgroundAllowed) {
                item {
                    NoteCard(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Let it run in the background",
                        body = "Reduces the chance of ColorOS closing the app. If it still stops working, " +
                            "open App info › Battery and allow background activity.",
                    ) {
                        @SuppressLint("BatteryLife")
                        val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}"))
                        CardTextButton("Allow") { context.openSafely(request) }
                        CardTextButton("App info") { context.openAppInfo() }
                    }
                }
            }
        }
    }
    if (showTiming) TimingDialog(config = config, onDismiss = { showTiming = false })
    if (showPausedApps) PausedAppsSheet(onDismiss = { showPausedApps = false })
    if (showDndDialog) DndAccessDialog(onDone = { showDndDialog = false })
    if (showBackupWarning) {
        SnapDialog(
            onDismissRequest = { showBackupWarning = false },
            title = "Back up settings?",
            body = "The file can contain contact numbers, links and app names. It is saved only where you choose.",
            confirm = DialogAction("Back up") {
                showBackupWarning = false
                try {
                    backupFile.launch("snapkeymap-backup-${LocalDate.now()}.json")
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, "No file picker available", Toast.LENGTH_SHORT).show()
                }
            },
            dismiss = DialogAction("Cancel") { showBackupWarning = false },
        )
    }
    pendingRestore?.let { backup ->
        val close = {
            pendingRestore = null
            restoreUri = null
        }
        SnapDialog(
            onDismissRequest = close,
            title = "Restore settings?",
            body = "This replaces your gesture actions, ringer presets, paused apps, timing, theme, confirmations and the learned key. " +
                "Check what each gesture will do:",
            content = {
                backup.actionSummary(context.texts).forEach { (title, action) ->
                    Column {
                        Text(title, style = MaterialTheme.typography.labelLarge)
                        Text(action, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirm = DialogAction("Restore") {
                SnapEngine.store.update { backup.applyTo(it) }
                close()
                Toast.makeText(context, "Settings restored", Toast.LENGTH_SHORT).show()
            },
            dismiss = DialogAction("Cancel", close),
        )
    }
    if (showChooseAgain) SnapDialog(
        onDismissRequest = { showChooseAgain = false },
        title = "Choose the backup file again",
        body = "SnapKey Map can't open the file you chose. Android may have ended its access, or the file may have moved.",
        confirm = DialogAction("Choose file") {
            showChooseAgain = false
            chooseRestoreFile()
        },
        dismiss = DialogAction("Cancel") { showChooseAgain = false },
    )
    if (showUnlockHint) UnlockHintDialog(onDismiss = {
        SnapEngine.store.update { it.copy(unlockHintShown = true) }
        showUnlockHint = false
    })
    when (dialogs.firstOrNull()) {
        HomeDialog.PLAY_FEE -> {
            LaunchedEffect(Unit) { SnapEngine.store.update { it.copy(playFeeAskSeen = true) } }
            PlayFeeDialog(onDismiss = { dialogs = dialogs.drop(1) })
        }
        HomeDialog.WHATS_NEW -> {
            LaunchedEffect(Unit) {
                SnapEngine.store.update { it.copy(whatsNewSeenVersionCode = installed.longVersionCode.toInt()) }
            }
            WhatsNewDialog(
                versionName = installed.versionName.orEmpty(),
                notes = whatsNew.orEmpty(),
                onDismiss = { dialogs = dialogs.drop(1) },
                onGetUpdates = {
                    dialogs = dialogs.drop(1)
                    onAbout()
                },
            )
        }
        null -> Unit
    }
}

@Composable
private fun WhatsNewDialog(versionName: String, notes: String, onDismiss: () -> Unit, onGetUpdates: () -> Unit) {
    SnapDialog(
        onDismissRequest = onDismiss,
        title = "What's new in $versionName",
        body = notes,
        confirm = DialogAction("OK", onDismiss),
        dismiss = DialogAction("Get updates", onGetUpdates),
    )
}

@Composable
private fun PlayFeeDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val teaUrl = stringResource(R.string.buy_me_a_tea_url)
    val sponsorsUrl = stringResource(R.string.github_sponsors_url)
    fun open(url: String) {
        context.openSafely(Intent(Intent.ACTION_VIEW, url.toUri()))
        onDismiss()
    }
    // The one-off tea comes first, as the easiest yes for a one-time fee.
    SnapStackedDialog(
        onDismissRequest = onDismiss,
        title = "Help bring SnapKey Map to the Play Store",
        body = "Google charges a one-time \$25 fee to publish an app on the Play Store. " +
            "If SnapKey Map is useful to you, any amount helps cover it. " +
            "The app stays free and open source either way.",
        actions = listOf(
            DialogAction(stringResource(R.string.buy_me_a_tea)) { open(teaUrl) },
            DialogAction(stringResource(R.string.github_sponsors)) { open(sponsorsUrl) },
        ),
        dismiss = DialogAction("Not now", onDismiss),
    )
}

@Composable
internal fun UnlockHintDialog(onDismiss: () -> Unit) {
    SnapDialog(
        onDismissRequest = onDismiss,
        title = "Only when unlocked",
        body = "With the lock on, this action won't run while your phone is locked, so presses in a pocket or bag do nothing. " +
            "Tap the lock again to turn it off.",
        confirm = DialogAction("OK", onDismiss),
    )
}

@Composable
private fun TimingDialog(config: Config, onDismiss: () -> Unit) {
    SnapDialog(
        onDismissRequest = onDismiss,
        title = "Timing",
        confirm = DialogAction("Done", onDismiss),
        dismiss = DialogAction("Reset") {
            SnapEngine.store.update { it.copy(doublePressWindowMs = 350L, holdMs = 650L) }
        },
    ) {
        TimingSlider(
            title = "Double-press window",
            description = "Double-press window in milliseconds",
            savedMs = config.doublePressWindowMs,
            valueRange = 200f..600f,
            steps = 15,
            onSave = { ms -> SnapEngine.store.update { it.copy(doublePressWindowMs = ms) } },
        )
        Text("How long a single press waits after release for another press.", style = MaterialTheme.typography.bodySmall)
        TimingSlider(
            title = "Press and hold",
            description = "Hold time in milliseconds",
            savedMs = config.shownHoldMs,
            valueRange = config.minShownHoldMs.toFloat()..MAX_HOLD_MS.toFloat(),
            steps = ((MAX_HOLD_MS - config.minShownHoldMs) / TIMING_STEP_MS - 1).toInt(),
            onSave = { ms -> SnapEngine.store.update { it.copy(holdMs = ms) } },
        )
        Text("How long to keep the key down for a hold.", style = MaterialTheme.typography.bodySmall)
    }
}

/** Saves when the change ends: the finger lifts, the arrow key is released, or TalkBack sets a value. */
@Composable
private fun TimingSlider(
    title: String,
    description: String,
    savedMs: Long,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onSave: (Long) -> Unit,
) {
    var shownMs by remember(savedMs) { mutableStateOf(savedMs) }
    val save = { if (shownMs != savedMs) onSave(shownMs) }
    // Closing the dialog or rotating the phone mid-change ends it without a release.
    val currentSave by rememberUpdatedState(save)
    DisposableEffect(Unit) { onDispose { currentSave() } }
    Text("$title: $shownMs ms")
    Slider(
        value = shownMs.toFloat(),
        onValueChange = { shownMs = (it / 25).roundToInt() * 25L },
        onValueChangeFinished = save,
        valueRange = valueRange,
        steps = steps,
        modifier = Modifier.semantics {
            contentDescription = description
            stateDescription = "$shownMs milliseconds"
        },
    )
}

@Composable
private fun StatusCard(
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
        warning != null ->
            (if (waitingForShizuku) stringResource(R.string.shizuku_waiting_title) else "Needs attention") to warning
        !enabled -> "Turned off" to "The Snap Key does what Oppo set it to."
        !listening -> "Paused" to when (access) {
            LogAccess.WAITING -> waitingForLogsText(logSource)
            LogAccess.LIMITED -> "Log access was declined. Wait a minute, then tap Connect and choose Allow."
            else -> "Tap Connect to start listening for the Snap Key again."
        }
        else -> "Ready" to (last?.let { detected ->
            "Last: $lastGesture · ${lastGestureAge(now - detected.atMs)}"
        } ?: "Press the Snap Key to try it.")
    }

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
                                stateDescription = if (ready && last != null) {
                                    // atMs counts from boot, so shift it to the wall clock before formatting it as a time.
                                    val wallOffset = System.currentTimeMillis() - SnapEngine.now()
                                    "Last: $lastGesture at " +
                                        java.text.DateFormat.getTimeInstance(java.text.DateFormat.MEDIUM)
                                            .format(Date(wallOffset + last.atMs))
                                } else if (ready) "Press the Snap Key to try it." else body
                            })
                        Text(body, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.size(12.dp))
                    Switch(
                        checked = enabled,
                        onCheckedChange = onEnabledChange,
                        modifier = Modifier.semantics { contentDescription = "Use SnapKey Map" },
                    )
                }
                CardTextButton(
                    text = if (showDetails) "Hide details" else "Details",
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = { showDetails = !showDetails },
                )
                if (showDetails) {
                    Text(
                        listOfNotNull(
                            listeningSince?.let {
                                "Listening since ${timeFormat.format(Date(it))}" +
                                    when {
                                        precise -> " · Precise input via Shizuku"
                                        logSource == LogSource.SHIZUKU && access == LogAccess.FULL -> " · Logs via Shizuku"
                                        config.needsLogAccess -> " · System logs"
                                        else -> ""
                                    }
                            },
                            lastKeySeenAt?.let { "Last key press ${timeFormat.format(Date(it))}" } ?: "No key press yet",
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = cardScheme.onSurfaceVariant,
                    )
                    if (config.needsLogAccess && ((config.inputKey == null &&
                        (inputLive || (logSource == LogSource.SHIZUKU && access == LogAccess.FULL))) ||
                        (config.logSignature?.hasExplicitKeyEdges == true && config.logKeyCode == null))) {
                        Text(
                            "Teach the Snap Key again for more precise detection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cardScheme.onSurfaceVariant,
                        )
                    }
                    Row(Modifier.offset(x = (-12).dp)) {
                        TextButton(onClick = {
                            val info = gatherReportInfo(context, config, precise)
                            val wallOffset = System.currentTimeMillis() - SnapEngine.now()
                            val secondsFormat = java.text.DateFormat.getTimeInstance(java.text.DateFormat.MEDIUM)
                            val report = buildReport(info, config, SnapEngine.detections.value) {
                                secondsFormat.format(Date(wallOffset + it))
                            }
                            context.getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("SnapKey Map bug report", report))
                            if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Report copied", Toast.LENGTH_SHORT).show()
                        }) { Text("Copy report") }
                        TextButton(onClick = {
                            val info = gatherReportInfo(context, config, precise)
                            val wallOffset = System.currentTimeMillis() - SnapEngine.now()
                            val url = bugReportUrl(info, config, SnapEngine.lastGesture.value) {
                                timeFormat.format(Date(wallOffset + it))
                            }
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "No browser available to open the bug form", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("Report a bug") }
                    }
                }
                if (warning != null) {
                    Button(onClick = onFix) {
                        Text(if (waitingForShizuku) stringResource(R.string.shizuku_open) else "Fix")
                    }
                } else if (enabled && !listening && access != LogAccess.WAITING) {
                    Button(onClick = { SnapEngine.connect() }) { Text("Connect") }
                }
                if (warning == null && enabled && canAskShizuku && config.needsLogAccess) {
                    var shizukuNote by rememberSaveable { mutableStateOf<String?>(null) }
                    DisposableEffect(Unit) {
                        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, result ->
                            if (requestCode == SHIZUKU_LOG_REQUEST && result != PackageManager.PERMISSION_GRANTED) {
                                shizukuNote = "Shizuku permission denied. Tap Use Shizuku again to allow SnapKey Map."
                            }
                        }
                        Shizuku.addRequestPermissionResultListener(listener)
                        onDispose { Shizuku.removeRequestPermissionResultListener(listener) }
                    }
                    Text(
                        shizukuNote ?: "Shizuku is running. Allow SnapKey Map in Shizuku and you won't be asked " +
                            "for log access after restarts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cardScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = {
                        shizukuNote = try {
                            if (Shizuku.shouldShowRequestPermissionRationale()) {
                                context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
                                    ?.let { context.openSafely(it) }
                                "Shizuku won't ask again. Allow SnapKey Map in Shizuku's authorized apps."
                            } else {
                                Shizuku.requestPermission(SHIZUKU_LOG_REQUEST)
                                null
                            }
                        } catch (_: Exception) {
                            "Shizuku isn't available. Start Shizuku again and retry."
                        }
                    }) {
                        Text("Use Shizuku")
                    }
                }
            }
        }
    }
}

@Composable
internal fun GestureRow(
    gesture: Gesture,
    action: SnapAction,
    available: Boolean,
    unlockedOnly: Boolean,
    onUnlockedOnlyChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onTry: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val packageName = (action as? SnapAction.OpenApp)?.packageName
    val missingApp = remember(packageName, resumes) {
        packageName != null && context.packageManager.getLaunchIntentForPackage(packageName) == null
    }
    ListItem(
        modifier = Modifier.clickable(enabled = available, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(gestureIcon(gesture), contentDescription = null) },
        headlineContent = { Text(stringResource(gesture.title)) },
        supportingContent = {
            if (available) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(actionIcon(action), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        if (missingApp) "App not installed" else action.label(context.texts),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics {
                            contentDescription = if (missingApp) "App not installed" else action.spokenLabel(context.texts)
                        },
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Your phone doesn't report holding the key, so this can't be detected.")
                }
            }
        },
        trailingContent = {
            if (available) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (action != SnapAction.NoAction) {
                        if (onTry != null) {
                            IconButton(onClick = onTry) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Try ${stringResource(gesture.title)}")
                            }
                        }
                        IconToggleButton(checked = unlockedOnly, onCheckedChange = onUnlockedOnlyChange) {
                            Icon(
                                if (unlockedOnly) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Only when unlocked",
                                tint = if (unlockedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
        },
    )
}
