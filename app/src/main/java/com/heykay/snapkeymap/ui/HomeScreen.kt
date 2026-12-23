package com.heykay.snapkeymap.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.ActionRunner
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.LogAccessNeed
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.withUnlockedOnly
import rikka.shizuku.Shizuku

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
    onSettings: () -> Unit,
    onHelp: () -> Unit,
    onAbout: () -> Unit,
) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val access by SnapEngine.logAccess.collectAsStateWithLifecycle()
    val precise by SnapEngine.preciseDetection.collectAsStateWithLifecycle()
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    val last by SnapEngine.lastGesture.collectAsStateWithLifecycle()
    val lastKeySeenAt by SnapEngine.lastKeySeenAt.collectAsStateWithLifecycle()
    val listeningSince by SnapEngine.listeningSince.collectAsStateWithLifecycle()
    val logSource by SnapEngine.logSource.collectAsStateWithLifecycle()
    val inputLive by SnapEngine.inputLive.collectAsStateWithLifecycle()
    val layoutDirection = LocalLayoutDirection.current
    var showUnlockHint by rememberSaveable { mutableStateOf(false) }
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
        logNeed == LogAccessNeed.GRANT -> stringResource(R.string.warning_log_access)
        logNeed == LogAccessNeed.ALLOW_SHIZUKU -> stringResource(R.string.shizuku_not_allowed)
        waitingForShizuku -> stringResource(R.string.shizuku_waiting_body)
        !config.isTaught -> stringResource(R.string.warning_not_taught)
        else -> null
    }

    SnapScaffold(
        title = stringResource(R.string.app_name),
        titleLeadingContent = {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) {
                Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null,
                    modifier = Modifier.matchParentSize())
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null,
                    modifier = Modifier.matchParentSize().graphicsLayer(scaleX = 1.4f, scaleY = 1.4f))
            }
        },
        actions = {
            IconButton(onClick = onSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title))
            }
            MoreMenu(onHelp)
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

            item { SectionHeader(stringResource(R.string.gestures_heading)) }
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
                        stringResource(R.string.gesture_delay_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item { SectionHeader(stringResource(R.string.tips_heading)) }
            item {
                NoteCard(
                    icon = Icons.Rounded.Settings,
                    title = stringResource(R.string.oppo_action_title),
                    body = stringResource(R.string.oppo_action_body),
                ) {
                    CardTextButton(stringResource(R.string.open_phone_settings)) { context.openPhoneSettings() }
                }
            }
            if (!checks.notificationsAllowed) {
                item {
                    NoteCard(
                        icon = Icons.Rounded.Notifications,
                        title = stringResource(R.string.allow_notifications_title),
                        body = stringResource(R.string.allow_notifications_body),
                    ) {
                        CardTextButton(stringResource(R.string.open_settings)) { context.openNotificationSettings() }
                    }
                }
            }
            if (!checks.backgroundAllowed) {
                item {
                    NoteCard(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = stringResource(R.string.background_title),
                        body = stringResource(R.string.background_body),
                    ) {
                        CardTextButton(stringResource(R.string.allow)) { context.requestBackgroundOperation() }
                        CardTextButton(stringResource(R.string.app_info)) { context.openAppInfo() }
                    }
                }
            }
        }
    }
    if (showUnlockHint) UnlockHintDialog(onDismiss = {
        SnapEngine.store.update { it.copy(unlockHintShown = true) }
        showUnlockHint = false
    })
    OneTimeHomeDialogs(config, onAbout)
}

@Composable
private fun MoreMenu(onHelp: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.help_title)) },
                onClick = {
                    open = false
                    onHelp()
                },
            )
        }
    }
}
