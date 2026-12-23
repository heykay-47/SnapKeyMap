package com.heykay.snapkeymap.ui

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.durationText
import com.heykay.snapkeymap.texts
import com.heykay.snapkeymap.timerSeconds

private val QUICK_MINUTES = listOf(1, 3, 5, 10, 15, 30, 60)
private const val DEFAULT_TIMER_SECONDS = 5 * 60

/** Zero leaves the field empty, so typing 5 can't make it 50. */
private fun digits(value: Int): String = if (value == 0) "" else "$value"

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimerDialog(initial: Int?, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val start = initial ?: DEFAULT_TIMER_SECONDS
    var hours by rememberSaveable { mutableStateOf(digits(start / 3600)) }
    var minutes by rememberSaveable { mutableStateOf(digits(start / 60 % 60)) }
    var seconds by rememberSaveable { mutableStateOf(digits(start % 60)) }
    val length = timerSeconds(hours, minutes, seconds)
    val texts = LocalContext.current.texts

    SnapInputDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.timer_title),
        confirm = DialogAction(stringResource(R.string.save)) { length?.let(onConfirm) },
        confirmEnabled = length != null,
        dismiss = DialogAction(stringResource(R.string.cancel), onDismiss),
    ) {
        Text(stringResource(R.string.timer_help))
        FlowRow(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_MINUTES.forEach { quick ->
                FilterChip(
                    selected = length == quick * 60,
                    onClick = {
                        hours = digits(quick / 60)
                        minutes = digits(quick % 60)
                        seconds = ""
                    },
                    label = { Text(durationText(texts, quick * 60)) },
                )
            }
        }
        val fields: @Composable (Modifier) -> Unit = { field ->
            NumberField(stringResource(R.string.timer_hours), hours, field, maxDigits = 3) { hours = it }
            NumberField(stringResource(R.string.timer_minutes), minutes, field, maxDigits = 3) { minutes = it }
            NumberField(stringResource(R.string.timer_seconds), seconds, field, maxDigits = 3) { seconds = it }
        }
        if (hasLargeText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { fields(Modifier.fillMaxWidth()) }
        else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { fields(Modifier.weight(1f)) }
        Text(stringResource(R.string.timer_range), Modifier.padding(top = 8.dp))
    }
}

/** With [replaceOnTap], a tap or focus selects the number, so typing replaces it instead of being ignored in a full field. */
@Composable
internal fun NumberField(
    label: String,
    value: String,
    modifier: Modifier,
    maxDigits: Int,
    imeAction: ImeAction = ImeAction.Unspecified,
    replaceOnTap: Boolean = false,
    onChange: (String) -> Unit,
) {
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    // Two edits can arrive before the next recomposition, so [value] alone can't tell whether the number changed.
    var reported by remember(value) { mutableStateOf(value) }
    val interactions = remember { MutableInteractionSource() }
    if (replaceOnTap) LaunchedEffect(interactions) {
        // A tap focuses the field and places the cursor in one go. Both interactions arrive after that.
        interactions.interactions.collect {
            if (it is FocusInteraction.Focus || it is PressInteraction.Release) {
                field = TextFieldValue(field.text, TextRange(0, field.text.length))
            }
        }
    }
    OutlinedTextField(
        value = field.copy(text = value),
        onValueChange = { typed ->
            val number = typed.text.filter { it in '0'..'9' }.take(maxDigits)
            field = typed.copy(text = number)
            if (number != reported) {
                reported = number
                onChange(number)
            }
        },
        // Small even while the field is empty, because the fields side by side are too narrow for a full-size label.
        label = { Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
        interactionSource = interactions,
        modifier = modifier,
    )
}
