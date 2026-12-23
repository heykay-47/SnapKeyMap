package com.heykay.snapkeymap.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.heykay.snapkeymap.ActionRunner
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.TorchLevels
import kotlin.math.roundToInt

/** [percent] is null for the phone's default brightness. */
@Composable
private fun brightnessValue(percent: Int?): String =
    if (percent == null) stringResource(R.string.flashlight_default) else stringResource(R.string.flashlight_percent, percent)

@Composable
internal fun brightnessText(percent: Int?): String =
    stringResource(R.string.flashlight_brightness, brightnessValue(percent))

/**
 * Sets the brightness and shows it on the real light. The light stays off until the user changes something, so opening
 * the dialog can't dazzle anyone. [initial] and [onConfirm] use null for the phone's default brightness.
 */
@Composable
internal fun FlashlightDialog(levels: TorchLevels, initial: Int?, onDismiss: () -> Unit, onConfirm: (Int?) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var choice by rememberSaveable { mutableStateOf(initial?.let(levels::choice)) }
    var lit by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val shown = choice ?: levels.defaultChoice
    val percent = choice?.let(levels::percent)

    fun pick(next: Int?) {
        choice = next
        // Paused, nothing would turn the light off again.
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        lit = true
        failed = !ActionRunner.previewTorch(context, levels.percent(next ?: levels.defaultChoice))
    }
    // Covers closing the dialog, leaving the app, locking the phone and rotating it. If the app's process ends, Android
    // turns the light off.
    LifecycleResumeEffect(Unit) {
        onPauseOrDispose {
            if (lit) ActionRunner.endTorchPreview(context)
            lit = false
        }
    }

    SnapDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.flashlight_title),
        confirm = DialogAction(stringResource(R.string.save)) { onConfirm(percent) },
        dismiss = DialogAction(stringResource(R.string.cancel), onDismiss),
    ) {
        Text(stringResource(R.string.flashlight_help))
        Text(brightnessText(percent))
        val description = stringResource(R.string.flashlight_brightness_spoken)
        val spokenValue = brightnessValue(percent)
        Slider(
            value = shown.toFloat(),
            onValueChange = {
                val next = it.roundToInt()
                if (next != choice) pick(next)
            },
            valueRange = 1f..levels.choices.toFloat(),
            steps = levels.choices - 2,
            modifier = Modifier.semantics {
                contentDescription = description
                stateDescription = spokenValue
                // Without steps between the ends, TalkBack moves a slider by a twentieth, which rounds back to where it was.
                if (levels.choices == 2) setProgress { target ->
                    pick(if (target > shown) 2 else 1)
                    true
                }
            },
        )
        TextButton(onClick = { pick(null) }, enabled = choice != null) {
            Text(stringResource(R.string.flashlight_use_default))
        }
        if (failed) Text(
            stringResource(R.string.flashlight_preview_failed),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
