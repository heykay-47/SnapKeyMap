package com.heykay.snapkeymap.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.MAX_HOLD_MS
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.TIMING_STEP_MS
import com.heykay.snapkeymap.minShownHoldMs
import com.heykay.snapkeymap.shownHoldMs
import kotlin.math.roundToInt

@Composable
internal fun TimingDialog(config: Config, onDismiss: () -> Unit) {
    SnapDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.timing),
        confirm = DialogAction(stringResource(R.string.done), onDismiss),
        dismiss = DialogAction(stringResource(R.string.reset)) {
            SnapEngine.store.update { it.copy(doublePressWindowMs = 350L, holdMs = 650L) }
        },
    ) {
        TimingSlider(
            title = stringResource(R.string.double_press_window),
            description = stringResource(R.string.double_press_window_spoken),
            savedMs = config.doublePressWindowMs,
            valueRange = 200f..600f,
            steps = 15,
            onSave = { ms -> SnapEngine.store.update { it.copy(doublePressWindowMs = ms) } },
        )
        Text(stringResource(R.string.double_press_window_help), style = MaterialTheme.typography.bodySmall)
        TimingSlider(
            title = stringResource(R.string.hold_time),
            description = stringResource(R.string.hold_time_spoken),
            savedMs = config.shownHoldMs,
            valueRange = config.minShownHoldMs.toFloat()..MAX_HOLD_MS.toFloat(),
            steps = ((MAX_HOLD_MS - config.minShownHoldMs) / TIMING_STEP_MS - 1).toInt(),
            onSave = { ms -> SnapEngine.store.update { it.copy(holdMs = ms) } },
        )
        Text(stringResource(R.string.hold_time_help), style = MaterialTheme.typography.bodySmall)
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
    val spokenValue = stringResource(R.string.timing_value_spoken, shownMs)
    val save = { if (shownMs != savedMs) onSave(shownMs) }
    // Closing the dialog or rotating the phone mid-change ends it without a release.
    val currentSave by rememberUpdatedState(save)
    DisposableEffect(Unit) { onDispose { currentSave() } }
    Text(stringResource(R.string.timing_value, title, shownMs))
    Slider(
        value = shownMs.toFloat(),
        onValueChange = { shownMs = (it / 25).roundToInt() * 25L },
        onValueChangeFinished = save,
        valueRange = valueRange,
        steps = steps,
        modifier = Modifier.semantics {
            contentDescription = description
            stateDescription = spokenValue
        },
    )
}
