package com.heykay.snapkeymap.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.DEFAULT_GESTURE_HAPTIC
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.Haptic
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.defaultHaptic
import com.heykay.snapkeymap.hapticChoices
import com.heykay.snapkeymap.vibrate

/** A Ringer action vibrates for the mode it switches to, so it shows the shared ringer mode choices instead. */
internal fun hapticSummary(config: Config, gesture: Gesture): String = when (val action = config.action(gesture)) {
    is SnapAction.Ringer -> action.modes.joinToString(" · ") { "${it.label}: ${config.haptic(it).label}" }
    else -> config.haptic(gesture).label
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HapticSheet(gesture: Gesture, onDismiss: () -> Unit) {
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val action = config.action(gesture)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (action is SnapAction.Ringer) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SheetTitle("Vibration", "Plays when the ringer switches to each mode. All ringer mode actions share these.")
                }
                action.modes.forEach { mode ->
                    HapticChoices(title = mode.label, default = mode.defaultHaptic, current = config.haptic(mode)) { haptic ->
                        SnapEngine.store.update { it.copy(ringerHaptics = it.ringerHaptics + (mode to haptic)) }
                    }
                }
            } else {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SheetTitle("Vibration", "Plays just before the action runs.")
                }
                HapticChoices(title = null, default = DEFAULT_GESTURE_HAPTIC, current = config.haptic(gesture)) { haptic ->
                    SnapEngine.store.update { it.copy(gestureHaptics = it.gestureHaptics + (gesture to haptic)) }
                }
            }
        }
    }
}

@Composable
private fun HapticChoices(title: String?, default: Haptic, current: Haptic, onPick: (Haptic) -> Unit) {
    val context = LocalContext.current
    Column {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        hapticChoices(default, current).forEach { haptic ->
            ListItem(
                modifier = Modifier.selectable(selected = haptic == current, role = Role.RadioButton) {
                    onPick(haptic)
                    vibrate(context, haptic)
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { RadioButton(selected = haptic == current, onClick = null) },
                headlineContent = { Text(haptic.label) },
                supportingContent = if (haptic == default) {
                    { Text("Default") }
                } else {
                    null
                },
                trailingContent = if (haptic != Haptic.Off) {
                    {
                        IconButton(onClick = { vibrate(context, haptic) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview ${haptic.label}")
                        }
                    }
                } else {
                    null
                },
            )
        }
    }
}
