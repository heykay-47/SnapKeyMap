package com.heykay.snapkeymap.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine
import rikka.shizuku.Shizuku

private const val SHIZUKU_LOG_REQUEST = 2

/** What is left to set up, inside the status card. */
@Composable
internal fun SetupChecklist(items: List<SetupItem>) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(color = LocalContentColor.current.copy(alpha = 0.2f))
        Text(
            stringResource(R.string.checklist_heading),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        items.forEach { item ->
            key(item) { ChecklistItem(item) }
        }
    }
}

@Composable
private fun ChecklistItem(item: SetupItem) {
    val context = LocalContext.current
    when (item) {
        SetupItem.OPPO_ACTION -> ChecklistRow(Icons.Rounded.Settings, item) {
            CardTextButton(stringResource(R.string.open_phone_settings)) { context.openPhoneSettings() }
            CardTextButton(stringResource(R.string.mark_as_done)) {
                SnapEngine.store.update { it.copy(oppoActionMarkedDone = true) }
            }
        }
        SetupItem.SHIZUKU -> ShizukuItem()
        SetupItem.NOTIFICATIONS -> ChecklistRow(Icons.Rounded.Notifications, item) {
            CardTextButton(stringResource(R.string.open_settings)) { context.openNotificationSettings() }
        }
        SetupItem.BACKGROUND -> ChecklistRow(Icons.Rounded.BatteryChargingFull, item) {
            CardTextButton(stringResource(R.string.allow)) { context.requestBackgroundOperation() }
            CardTextButton(stringResource(R.string.app_info)) { context.openAppInfo() }
        }
    }
}

/** The buttons wrap, because two don't fit side by side with large text. */
@Composable
private fun ChecklistRow(
    icon: ImageVector,
    item: SetupItem,
    body: String = stringResource(item.body),
    bodyModifier: Modifier = Modifier,
    buttons: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(item.title), style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, modifier = bodyModifier)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons() }
        }
    }
}

@Composable
private fun ShizukuItem() {
    val context = LocalContext.current
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, result ->
            if (requestCode == SHIZUKU_LOG_REQUEST && result != PackageManager.PERMISSION_GRANTED) {
                problem = context.getString(R.string.shizuku_denied)
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        onDispose { Shizuku.removeRequestPermissionResultListener(listener) }
    }
    ChecklistRow(
        Icons.Rounded.Bolt,
        SetupItem.SHIZUKU,
        body = problem ?: stringResource(SetupItem.SHIZUKU.body),
        bodyModifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        CardTextButton(stringResource(R.string.use_shizuku)) { problem = context.requestShizuku() }
    }
}

/** Asks Shizuku for access. Returns what went wrong, or null when Shizuku shows its question. */
private fun Context.requestShizuku(): String? = try {
    if (Shizuku.shouldShowRequestPermissionRationale()) {
        packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.let { openSafely(it) }
        getString(R.string.shizuku_wont_ask)
    } else {
        Shizuku.requestPermission(SHIZUKU_LOG_REQUEST)
        null
    }
} catch (_: Exception) {
    getString(R.string.shizuku_unavailable)
}
