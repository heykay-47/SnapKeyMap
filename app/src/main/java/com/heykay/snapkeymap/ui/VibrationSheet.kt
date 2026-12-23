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
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.Texts
import com.heykay.snapkeymap.VibrationChoice
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.actionsOf
import com.heykay.snapkeymap.defaultVibrationChoice
import com.heykay.snapkeymap.vibrationChoices
import com.heykay.snapkeymap.vibrate

/**
 * The Vibrations [gesture] plays, wherever its Actions are set. A Ringer action vibrates for the mode it switches to, so
 * it uses the shared [ringerModes] choices. Every other Action uses the Gesture's own.
 */
private class UsedVibrations(actions: List<SnapAction>) {
    val ringerModes = actions.filterIsInstance<SnapAction.Ringer>().flatMap { it.modes }.distinct()
    val gestureOwn = actions.any { it !is SnapAction.Ringer }
}

internal fun vibrationSummary(config: Config, gesture: Gesture, texts: Texts): String {
    val used = UsedVibrations(config.actionsOf(gesture))
    return (listOfNotNull(texts.get(config.vibration(gesture).label).takeIf { used.gestureOwn }) +
        used.ringerModes.map { "${texts.get(it.label)}: ${texts.get(config.vibration(it).label)}" }).joinToString(" · ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VibrationSheet(gesture: Gesture, onDismiss: () -> Unit) {
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val used = UsedVibrations(config.actionsOf(gesture))
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (used.gestureOwn) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SheetTitle(
                        stringResource(R.string.vibration),
                        inEveryProfile(stringResource(R.string.vibration_gesture_help), config),
                    )
                }
                VibrationChoiceChoices(title = null, default = DEFAULT_GESTURE_VIBRATION, current = config.vibration(gesture)) { vibration ->
                    SnapEngine.store.update { it.copy(gestureVibrations = it.gestureVibrations + (gesture to vibration)) }
                }
            }
            if (used.ringerModes.isNotEmpty()) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SheetTitle(
                        stringResource(if (used.gestureOwn) R.string.vibration_ringer else R.string.vibration),
                        stringResource(R.string.vibration_ringer_help),
                    )
                }
                used.ringerModes.forEach { mode ->
                    VibrationChoiceChoices(title = stringResource(mode.label), default = mode.defaultVibrationChoice, current = config.vibration(mode)) { vibration ->
                        SnapEngine.store.update { it.copy(ringerVibrations = it.ringerVibrations + (mode to vibration)) }
                    }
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
