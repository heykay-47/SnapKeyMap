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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.DEFAULT_GESTURE_VIBRATION
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.Texts
import com.heykay.snapkeymap.VibrationChoice
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.defaultVibrationChoice
import com.heykay.snapkeymap.vibrationChoices
import com.heykay.snapkeymap.vibrate

/** A Ringer action vibrates for the mode it switches to, so it shows the shared ringer mode choices instead. */
internal fun vibrationSummary(config: Config, gesture: Gesture, texts: Texts): String = when (val action = config.action(gesture)) {
    is SnapAction.Ringer -> action.modes.joinToString(" · ") { "${texts.get(it.label)}: ${texts.get(config.vibration(it).label)}" }
    else -> texts.get(config.vibration(gesture).label)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VibrationSheet(gesture: Gesture, onDismiss: () -> Unit) {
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
                    VibrationChoiceChoices(title = stringResource(mode.label), default = mode.defaultVibrationChoice, current = config.vibration(mode)) { vibration ->
                        SnapEngine.store.update { it.copy(ringerVibrations = it.ringerVibrations + (mode to vibration)) }
                    }
                }
            } else {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SheetTitle("Vibration", "Plays just before the action runs.")
                }
                VibrationChoiceChoices(title = null, default = DEFAULT_GESTURE_VIBRATION, current = config.vibration(gesture)) { vibration ->
                    SnapEngine.store.update { it.copy(gestureVibrations = it.gestureVibrations + (gesture to vibration)) }
                }
            }
        }
    }
}

@Composable
private fun VibrationChoiceChoices(title: String?, default: VibrationChoice, current: VibrationChoice, onPick: (VibrationChoice) -> Unit) {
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
        vibrationChoices(default, current).forEach { vibration ->
            ListItem(
                modifier = Modifier.selectable(selected = vibration == current, role = Role.RadioButton) {
                    onPick(vibration)
                    vibrate(context, vibration)
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { RadioButton(selected = vibration == current, onClick = null) },
                headlineContent = { Text(stringResource(vibration.label)) },
                supportingContent = if (vibration == default) {
                    { Text("Default") }
                } else {
                    null
                },
                trailingContent = if (vibration != VibrationChoice.Off) {
                    {
                        IconButton(onClick = { vibrate(context, vibration) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Preview ${stringResource(vibration.label)}")
                        }
                    }
                } else {
                    null
                },
            )
        }
    }
}
