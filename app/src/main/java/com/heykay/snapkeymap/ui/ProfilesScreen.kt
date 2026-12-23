package com.heykay.snapkeymap.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.MAX_PROFILES
import com.heykay.snapkeymap.MAX_PROFILE_NAME_LENGTH
import com.heykay.snapkeymap.Profile
import com.heykay.snapkeymap.ProfileWidgets
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.activeAfterDeleting
import com.heykay.snapkeymap.minuteOfDay
import com.heykay.snapkeymap.profileInUse
import com.heykay.snapkeymap.profileNameError
import com.heykay.snapkeymap.scheduleNote
import com.heykay.snapkeymap.scheduleSummary
import com.heykay.snapkeymap.texts
import com.heykay.snapkeymap.withActiveProfile
import com.heykay.snapkeymap.withNewProfile
import com.heykay.snapkeymap.withProfileName
import com.heykay.snapkeymap.withoutControls
import com.heykay.snapkeymap.withoutProfile
import java.time.ZonedDateTime
import java.util.UUID

/** Home's card with the active Profile, a menu to switch it, and what the schedule does to it. Only for several Profiles. */
@Composable
internal fun ActiveProfileCard(
    config: Config, onProfiles: () -> Unit, onProfile: (String) -> Unit, onSchedule: () -> Unit,
) {
    val now = rememberNow()
    val inUse = config.profileInUse(now.minuteOfDay)
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsCard {
        Box {
            ListItem(
                modifier = Modifier.clickable(
                    onClickLabel = stringResource(R.string.profile_switch_label), role = Role.DropdownList,
                ) { open = true },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Layers, contentDescription = null) },
                overlineContent = { Text(stringResource(R.string.active_profile)) },
                headlineContent = { Text(config.activeProfile.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                trailingContent = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) },
            )
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                config.profiles.forEach { profile ->
                    val active = profile.id == config.activeProfileId
                    DropdownMenuItem(
                        text = { Text(profile.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        onClick = {
                            open = false
                            SnapEngine.store.update { it.withActiveProfile(profile.id) }
                        },
                        modifier = Modifier.semantics { selected = active },
                        trailingIcon = if (active) {
                            { Icon(Icons.Rounded.Check, contentDescription = null) }
                        } else null,
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.profiles_manage)) },
                    onClick = {
                        open = false
                        onProfiles()
                    },
                )
            }
        }
        ScheduleNote(config, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), now) {
            if (inUse.id != config.activeProfileId) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardTextButton(stringResource(R.string.profile_edit, inUse.name)) { onProfile(inUse.id) }
                CardTextButton(stringResource(R.string.profile_schedule), onClick = onSchedule)
            }
        }
    }
}

/** What the schedule does now. TalkBack says it when it changes. Shows nothing while there is nothing to say. */
@Composable
internal fun ScheduleNote(
    config: Config, modifier: Modifier = Modifier, now: ZonedDateTime = rememberNow(), actions: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val note = config.scheduleNote(now, context.texts, context::phoneTime) ?: return
    Column(modifier) {
        Text(
            note,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        actions()
    }
}

/** All Profiles. The schedule and the choice of the active one appear with the second Profile. */
@Composable
internal fun ProfilesScreen(onDone: () -> Unit, onOpen: (String) -> Unit, onSchedule: () -> Unit) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val several = config.profiles.size > 1
    val phoneTime = rememberPhoneTime()
    val canAddWidget = remember { ProfileWidgets.canRequestAdd(context) }
    // The name in the dialog, or null when it's closed. It lives here, because adding a Profile also leaves this page,
    // and a name kept by the dialog would come back the next time.
    var newName by rememberSaveable { mutableStateOf<String?>(null) }

    SnapScaffold(title = stringResource(R.string.profiles), onBack = onDone) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(padding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "about") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profiles_about), style = MaterialTheme.typography.bodyMedium)
                    ScheduleNote(config)
                }
            }
            // Above the Profiles, so a long list doesn't hide it.
            item(key = "add") {
                if (config.profiles.size < MAX_PROFILES) SettingsCard {
                    SettingsRow(Icons.Rounded.Add, stringResource(R.string.profile_add)) { newName = "" }
                } else Text(
                    stringResource(R.string.profiles_limit, MAX_PROFILES),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (several) item(key = "schedule") {
                SettingsCard {
                    SettingsRow(
                        Icons.Rounded.Schedule,
                        stringResource(R.string.profile_schedule),
                        config.scheduleSummary(context.texts, phoneTime),
                        onClick = onSchedule,
                    )
                }
            }
            if (several && canAddWidget) item(key = "widget") {
                SettingsCard {
                    SettingsRow(
                        Icons.Rounded.Widgets, stringResource(R.string.widget_add), stringResource(R.string.widget_add_summary),
                    ) { ProfileWidgets.requestAdd(context.applicationContext) }
                }
            }
            items(config.profiles, key = { "profile:" + it.id }) { profile ->
                SettingsCard {
                    ProfileRow(profile, active = profile.id == config.activeProfileId, several) { onOpen(profile.id) }
                }
            }
        }
    }
    newName?.let { name ->
        ProfileNameDialog(
            title = R.string.profile_add,
            confirm = R.string.profile_add_confirm,
            name = name,
            onNameChange = { newName = it },
            help = stringResource(R.string.profile_add_help, config.activeProfile.name),
            error = { config.profileNameError(it) },
            onDismiss = { newName = null },
            onConfirm = {
                newName = null
                val id = UUID.randomUUID().toString()
                SnapEngine.store.update { it.withNewProfile(id, name) }
                onOpen(id)
            },
        )
    }
}

/** Opens the Profile. With several, its radio button makes it the active one. */
@Composable
private fun ProfileRow(profile: Profile, active: Boolean, several: Boolean, onClick: () -> Unit) {
    val texts = LocalContext.current.texts
    val spoken = actionLines(profile.setActions, texts, spoken = true).joinToString(". ")
    val shown = actionLines(profile.setActions, texts).joinToString(" · ")
    val activate = stringResource(R.string.profile_activate_label, profile.name)
    ListItem(
        modifier = Modifier.clickable(
            onClickLabel = stringResource(R.string.profile_open_label), role = Role.Button, onClick = onClick,
        ),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            if (several) RadioButton(
                selected = active,
                onClick = { SnapEngine.store.update { it.withActiveProfile(profile.id) } },
                modifier = Modifier.semantics { contentDescription = activate },
            ) else Icon(Icons.Rounded.Layers, contentDescription = null)
        },
        overlineContent = if (several && active) {
            { Text(stringResource(R.string.active_profile)) }
        } else null,
        headlineContent = { Text(profile.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                shown.ifEmpty { stringResource(R.string.action_do_nothing) },
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = if (spoken.isEmpty()) Modifier else Modifier.semantics { contentDescription = spoken },
            )
        },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
    )
}

private val Profile.setActions: Map<Gesture, SnapAction> get() = actions.filterValues { it != SnapAction.NoAction }

/** One Profile: its name, what each Gesture does in it, and Delete. */
@Composable
internal fun ProfileScreen(id: String, onPick: (Gesture) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    // The name in the dialog, or null when it's closed.
    var changedName by rememberSaveable { mutableStateOf<String?>(null) }
    var askDelete by rememberSaveable { mutableStateOf(false) }
    val profile = config.profiles.firstOrNull { it.id == id }
    if (profile == null) {
        LaunchedEffect(Unit) { onDone() }
        return
    }
    val active = id == config.activeProfileId
    // The settings as they are while this Profile is in use. Home shows the same for the active one.
    val shown = config.withActiveProfile(id)
    val shownHints = if (serviceOn) shown else shown.copy(appRules = emptyMap())

    SnapScaffold(title = stringResource(R.string.profile), onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding(padding)),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Here and not in the title bar, which would cut off a long name.
            Text(
                profile.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() },
            )
            if (config.profiles.size > 1) {
                if (active) Text(stringResource(R.string.profile_is_active), style = MaterialTheme.typography.bodyMedium)
                else Button(onClick = { SnapEngine.store.update { it.withActiveProfile(id) } }) {
                    Text(stringResource(R.string.profile_make_active))
                }
                ScheduleNote(config)
            }
            SettingsCard {
                SettingsRow(Icons.Rounded.Edit, stringResource(R.string.profile_rename)) { changedName = profile.name }
            }
            SectionHeader(stringResource(R.string.gestures_heading_profile, profile.name))
            GesturesCard(shown, onPick)
            shownHints.delayHints().forEach { HintText(stringResource(it)) }
            if (config.profiles.size > 1) {
                CardTextButton(stringResource(R.string.profile_delete), Modifier.heightIn(min = 48.dp)) { askDelete = true }
            } else HintText(stringResource(R.string.profile_delete_last))
        }
    }
    changedName?.let { name ->
        ProfileNameDialog(
            title = R.string.profile_rename,
            confirm = R.string.save,
            name = name,
            onNameChange = { changedName = it },
            help = null,
            error = { config.profileNameError(it, id) },
            onDismiss = { changedName = null },
            onConfirm = {
                changedName = null
                SnapEngine.store.update { it.withProfileName(id, name) }
            },
        )
    }
    if (askDelete) {
        val lost = profile.setActions
        val spoken = actionLines(lost, context.texts, spoken = true)
        SnapDialog(
            onDismissRequest = { askDelete = false },
            title = stringResource(R.string.profile_delete_title, profile.name),
            body = listOfNotNull(
                config.activeAfterDeleting(id)?.takeIf { active }
                    ?.let { stringResource(R.string.profile_delete_active, it.name) },
                if (config.schedule != null && config.withoutProfile(id).schedule == null) stringResource(R.string.profile_delete_scheduled) else null,
                if (lost.isEmpty()) stringResource(R.string.profile_delete_empty)
                else stringResource(R.string.app_rule_lost_actions, profile.name),
            ).joinToString("\n\n"),
            confirm = DialogAction(stringResource(R.string.delete)) {
                askDelete = false
                SnapEngine.store.update { it.withoutProfile(id) }
            },
            dismiss = DialogAction(stringResource(R.string.cancel)) { askDelete = false },
        ) {
            actionLines(lost, context.texts).forEachIndexed { index, line ->
                Text(line, modifier = Modifier.semantics { contentDescription = spoken[index] })
            }
        }
    }
}

/** [error] says what is wrong with a name, or null. */
@Composable
private fun ProfileNameDialog(
    @StringRes title: Int,
    @StringRes confirm: Int,
    name: String,
    onNameChange: (String) -> Unit,
    help: String?,
    error: (String) -> Int?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val problem = error(name)
    SnapInputDialog(
        onDismissRequest = onDismiss,
        title = stringResource(title),
        confirm = DialogAction(stringResource(confirm), onConfirm),
        confirmEnabled = problem == null && withoutControls(name).isNotEmpty(),
        dismiss = DialogAction(stringResource(R.string.cancel), onDismiss),
    ) {
        if (help != null) Text(help, Modifier.padding(bottom = 12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.profile_name)) },
            supportingText = if (problem == null) null else {
                { Text(stringResource(problem, MAX_PROFILE_NAME_LENGTH)) }
            },
            isError = problem != null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
