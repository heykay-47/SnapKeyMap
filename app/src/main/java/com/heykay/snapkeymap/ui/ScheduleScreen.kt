package com.heykay.snapkeymap.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.isPm
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.ProfileSchedule
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.withScheduleOn

/** Which Profile takes over, and when. */
@Composable
internal fun ScheduleScreen(onDone: () -> Unit) {
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val schedule = config.schedule?.takeIf { it.enabled }
    val phoneTime = rememberPhoneTime()
    var pickStart by rememberSaveable { mutableStateOf(false) }
    var pickEnd by rememberSaveable { mutableStateOf(false) }
    fun change(edit: (ProfileSchedule) -> ProfileSchedule) =
        SnapEngine.store.update { it.copy(schedule = it.schedule?.let(edit)) }

    SnapScaffold(title = stringResource(R.string.profile_schedule), onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(padding)),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.schedule_about), style = MaterialTheme.typography.bodyMedium)
            SettingsCard {
                ListItem(
                    modifier = Modifier.toggleable(value = schedule != null, role = Role.Switch) { on ->
                        SnapEngine.store.update { it.withScheduleOn(on) }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.schedule_use)) },
                    trailingContent = { Switch(checked = schedule != null, onCheckedChange = null) },
                )
            }
            if (schedule != null) {
                if (schedule.profileId != config.activeProfileId) ScheduleNote(config)
                else Text(
                    stringResource(R.string.schedule_changes_nothing, config.activeProfile.name),
                    style = MaterialTheme.typography.bodyMedium,
                )
                SectionHeader(stringResource(R.string.schedule_times))
                SettingsCard {
                    SettingsRow(
                        Icons.Rounded.Schedule, stringResource(R.string.schedule_start), phoneTime(schedule.startMinute),
                    ) { pickStart = true }
                    HorizontalDivider()
                    val end = phoneTime(schedule.endMinute)
                    SettingsRow(
                        Icons.Rounded.Schedule,
                        stringResource(R.string.schedule_end),
                        when {
                            schedule.endMinute > schedule.startMinute -> end
                            schedule.endMinute == schedule.startMinute -> stringResource(R.string.schedule_end_all_day, end)
                            else -> stringResource(R.string.schedule_end_next_day, end)
                        },
                    ) { pickEnd = true }
                }
                SectionHeader(stringResource(R.string.schedule_profile))
                SettingsCard(Modifier.selectableGroup()) {
                    config.profiles.forEach { profile ->
                        val chosen = profile.id == schedule.profileId
                        ListItem(
                            modifier = Modifier.selectable(selected = chosen, role = Role.RadioButton) {
                                change { it.copy(profileId = profile.id) }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { RadioButton(selected = chosen, onClick = null) },
                            headlineContent = { Text(profile.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }
        }
    }
    if (schedule != null && pickStart) TimeDialog(
        schedule.startMinute, stringResource(R.string.schedule_start), onDismiss = { pickStart = false },
    ) { minute ->
        pickStart = false
        change { it.copy(startMinute = minute) }
    }
    if (schedule != null && pickEnd) TimeDialog(
        schedule.endMinute, stringResource(R.string.schedule_end), onDismiss = { pickEnd = false },
    ) { minute ->
        pickEnd = false
        change { it.copy(endMinute = minute) }
    }
}

/** The typed time as a minute of the day, or null if there is no such time. [pm] is null with a 24-hour clock. */
internal fun typedMinuteOfDay(hour: String, minute: String, pm: Boolean?): Int? {
    val typedHour = hour.toIntOrNull() ?: return null
    val typedMinute = minute.toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    val hourOfDay = when {
        pm == null -> typedHour.takeIf { it in 0..23 }
        typedHour in 1..12 -> typedHour % 12 + if (pm) 12 else 0
        else -> null
    } ?: return null
    return hourOfDay * 60 + typedMinute
}

private fun twoDigits(number: Int): String = "$number".padStart(2, '0')

/**
 * Material's clock, or two number fields where the clock doesn't fit or the user prefers them.
 * The picker state always holds the last valid time, and Save uses it. The typed texts are null until the user types.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initialMinute: Int, title: String, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(initialMinute / 60, initialMinute % 60)
    var typing by rememberSaveable { mutableStateOf(false) }
    var typedHour by rememberSaveable { mutableStateOf<String?>(null) }
    var typedMinute by rememberSaveable { mutableStateOf<String?>(null) }
    val clockFits = LocalConfiguration.current.screenHeightDp.dp >= TimePickerDialogDefaults.MinHeightForTimePicker
    val showFields = typing || !clockFits
    // The clock can change the time, so the fields start from it again afterwards.
    LaunchedEffect(showFields) {
        if (!showFields) {
            typedHour = null
            typedMinute = null
        }
    }
    val confirm = { onConfirm(state.hour * 60 + state.minute) }
    val modeToggle = @Composable {
        IconButton(onClick = { typing = !typing }) {
            Icon(
                if (typing) Icons.Outlined.Schedule else Icons.Outlined.Keyboard,
                stringResource(if (typing) R.string.schedule_use_clock else R.string.schedule_type_time),
            )
        }
    }
    // TimePickerDialog doesn't scroll, so in landscape the keyboard would cover its buttons.
    if (showFields) {
        val shownHour = if (state.is24hour) state.hour else (state.hour + 11) % 12 + 1
        val hour = typedHour ?: twoDigits(shownHour)
        val minute = typedMinute ?: twoDigits(state.minute)
        val pm = if (state.is24hour) null else state.isPm
        fun type(newHour: String, newMinute: String) {
            typedHour = newHour
            typedMinute = newMinute
            typedMinuteOfDay(newHour, newMinute, pm)?.let {
                state.hour = it / 60
                state.minute = it % 60
            }
        }
        SnapInputDialog(
            onDismissRequest = onDismiss,
            title = title,
            confirm = DialogAction(stringResource(R.string.save), confirm),
            dismiss = DialogAction(stringResource(R.string.cancel), onDismiss),
            confirmEnabled = typedMinuteOfDay(hour, minute, pm) != null,
        ) {
            val hourFocus = remember { FocusRequester() }
            val fields: @Composable (Modifier) -> Unit = { field ->
                NumberField(
                    stringResource(if (state.is24hour) R.string.schedule_hour_24 else R.string.schedule_hour_12),
                    hour, field.focusRequester(hourFocus), maxDigits = 2, imeAction = ImeAction.Next, replaceOnTap = true,
                ) { type(it, minute) }
                NumberField(
                    stringResource(R.string.schedule_minute),
                    minute, field, maxDigits = 2, imeAction = ImeAction.Done, replaceOnTap = true,
                ) { type(hour, it) }
            }
            if (hasLargeText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { fields(Modifier.fillMaxWidth()) }
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { fields(Modifier.weight(1f)) }
            LaunchedEffect(Unit) { hourFocus.requestFocus() }
            if (pm != null) Row(Modifier.padding(top = 8.dp).selectableGroup()) {
                listOf(false to R.string.schedule_am, true to R.string.schedule_pm).forEach { (choice, label) ->
                    Row(
                        Modifier
                            .selectable(selected = pm == choice, role = Role.RadioButton) {
                                state.hour = state.hour % 12 + if (choice) 12 else 0
                            }
                            .heightIn(min = 48.dp)
                            .padding(end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = pm == choice, onClick = null)
                        Text(stringResource(label))
                    }
                }
            }
            if (clockFits) modeToggle()
        }
    } else TimePickerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title, Modifier.padding(bottom = 20.dp), style = MaterialTheme.typography.labelMedium)
        },
        modeToggleButton = modeToggle,
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = { TextButton(onClick = confirm) { Text(stringResource(R.string.save)) } },
    ) {
        TimePicker(state)
    }
}
