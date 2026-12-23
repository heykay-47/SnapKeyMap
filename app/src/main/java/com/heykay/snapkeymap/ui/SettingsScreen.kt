package com.heykay.snapkeymap.ui

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.heykay.snapkeymap.AccessNeed
import com.heykay.snapkeymap.AccessPrompts
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.LogAccessNeed
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.shownHoldMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    onDone: () -> Unit,
    onLearn: () -> Unit,
    onLogAccess: () -> Unit,
    onThemes: () -> Unit,
    onAbout: () -> Unit,
) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    var showTiming by rememberSaveable { mutableStateOf(false) }
    var showPausedApps by rememberSaveable { mutableStateOf(false) }

    SnapScaffold(title = stringResource(R.string.settings_title), onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionHeader(stringResource(R.string.settings_snap_key))
            SettingsCard {
                SettingsRow(Icons.Rounded.TouchApp, stringResource(R.string.teach_again), onClick = onLearn)
                HorizontalDivider()
                SettingsRow(
                    Icons.Rounded.AvTimer,
                    stringResource(R.string.timing),
                    stringResource(R.string.timing_summary, config.doublePressWindowMs, config.shownHoldMs),
                ) { showTiming = true }
            }

            SectionHeader(stringResource(R.string.settings_behaviour))
            SettingsCard {
                ListItem(
                    modifier = Modifier.toggleable(
                        value = config.showConfirmations,
                        role = Role.Switch,
                        onValueChange = { on -> SnapEngine.store.update { it.copy(showConfirmations = on) } },
                    ),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.show_confirmations)) },
                    supportingContent = { Text(stringResource(R.string.show_confirmations_summary)) },
                    trailingContent = { Switch(checked = config.showConfirmations, onCheckedChange = null) },
                )
                HorizontalDivider()
                SettingsRow(
                    Icons.Rounded.Apps,
                    stringResource(R.string.pause_in_apps),
                    pausedAppsSummary(config.pausedApps),
                    summaryMaxLines = 1,
                ) { showPausedApps = true }
            }

            AccessGroup(config, onLogAccess)

            SectionHeader(stringResource(R.string.settings_appearance))
            SettingsCard {
                SettingsRow(
                    config.theme.icon,
                    stringResource(R.string.theme),
                    stringResource(
                        R.string.theme_summary,
                        stringResource(config.theme.label),
                        stringResource(shownThemeColors(config.themeColors, Build.VERSION.SDK_INT).label),
                    ),
                    onClick = onThemes,
                )
            }

            BackupGroup()

            SectionHeader(stringResource(R.string.about_title))
            SettingsCard {
                SettingsRow(
                    Icons.Rounded.Info,
                    stringResource(R.string.about_app),
                    stringResource(R.string.app_version, version),
                    onClick = onAbout,
                )
            }
        }
    }
    if (showTiming) TimingDialog(config = config, onDismiss = { showTiming = false })
    if (showPausedApps) PausedAppsSheet(onDismiss = { showPausedApps = false })
}

private data class SettingsChecks(
    val logPermission: Boolean,
    val logNeed: LogAccessNeed,
    val doNotDisturb: Boolean,
    val notifications: Boolean,
    val background: Boolean,
)

private fun readSettingsChecks(context: Context) = SettingsChecks(
    logPermission = SnapEngine.hasLogPermission(),
    logNeed = SnapEngine.logAccessNeed(),
    doNotDisturb = context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
    notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
    background = context.getSystemService(PowerManager::class.java)
        .isIgnoringBatteryOptimizations(context.packageName),
)

@Composable
private fun AccessGroup(config: Config, onLogAccess: () -> Unit) {
    val context = LocalContext.current
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    var showDndDialog by rememberSaveable { mutableStateOf(false) }
    // Never polls: every grant below is given on another screen, and coming back reads them again.
    val checks by rememberAccessChecks(read = { readSettingsChecks(context) }, needsPoll = { false })

    SectionHeader(stringResource(R.string.settings_access))
    SettingsCard {
        SettingsRow(
            Icons.Rounded.AccessibilityNew,
            stringResource(R.string.access_service),
            stringResource(if (serviceOn) R.string.access_on else R.string.access_off),
        ) { context.openAccessibilitySettings() }
        HorizontalDivider()
        SettingsRow(
            Icons.Rounded.Description,
            stringResource(R.string.access_logs),
            stringResource(
                when {
                    checks.logPermission -> R.string.access_allowed
                    !config.needsLogAccess -> R.string.access_not_needed
                    checks.logNeed == LogAccessNeed.NONE -> R.string.access_through_shizuku
                    checks.logNeed == LogAccessNeed.START_SHIZUKU -> R.string.shizuku_waiting_title
                    else -> R.string.access_not_allowed
                },
            ),
            onClick = onLogAccess,
        )
        HorizontalDivider()
        SettingsRow(
            Icons.Rounded.DoNotDisturbOn,
            stringResource(R.string.access_dnd),
            stringResource(allowedText(checks.doNotDisturb)) + "\n" + stringResource(R.string.access_dnd_summary),
        ) {
            AccessPrompts.askAgain(AccessNeed.DO_NOT_DISTURB)
            showDndDialog = true
        }
        HorizontalDivider()
        SettingsRow(
            Icons.Rounded.Notifications,
            stringResource(R.string.access_notifications),
            stringResource(allowedText(checks.notifications)),
        ) { context.openNotificationSettings() }
        HorizontalDivider()
        SettingsRow(
            Icons.Rounded.BatteryChargingFull,
            stringResource(R.string.access_background),
            stringResource(allowedText(checks.background)),
        ) { if (checks.background) context.openAppInfo() else context.requestBackgroundOperation() }
    }
    if (showDndDialog) DndAccessDialog(onDone = { showDndDialog = false })
}

@StringRes
private fun allowedText(allowed: Boolean): Int = if (allowed) R.string.access_allowed else R.string.access_not_allowed

/** The names of the paused apps, read again when the user returns, because one may have been uninstalled. */
@Composable
private fun pausedAppsSummary(pausedApps: Set<String>): String {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val none = stringResource(R.string.no_paused_apps)
    val summary by produceState(none, pausedApps, resumes, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            value = withContext(Dispatchers.Default) {
                if (pausedApps.isEmpty()) none else {
                    val pm = context.packageManager
                    pausedApps.mapNotNull { packageName ->
                        runCatching { pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString() }.getOrNull()
                    }.sortedBy { it.lowercase() }.joinToString(", ")
                        .takeIf { it.isNotEmpty() } ?: context.getString(R.string.paused_apps_count, pausedApps.size)
                }
            }
        }
    }
    return summary
}
