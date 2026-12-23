package com.heykay.snapkeymap.ui

import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MobileOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.ActionPlace
import com.heykay.snapkeymap.ActionRunner
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.DeviceAction
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.RingerMode
import com.heykay.snapkeymap.Section
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.actionAt
import com.heykay.snapkeymap.actionsOf
import com.heykay.snapkeymap.canRunTaskerTasks
import com.heykay.snapkeymap.canUseNativeSilent
import com.heykay.snapkeymap.editRingerPreset
import com.heykay.snapkeymap.opensOwnPackage
import com.heykay.snapkeymap.sameInEveryProfile
import com.heykay.snapkeymap.texts
import com.heykay.snapkeymap.usedRingerPresets
import com.heykay.snapkeymap.withAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class AppEntry(val label: String, val component: ComponentName) {
    val packageName: String get() = component.packageName
}

internal fun loadActivities(pm: PackageManager, intent: Intent, exclude: String): List<AppEntry> =
    pm.queryIntentActivities(intent, 0)
        .map { AppEntry(it.loadLabel(pm).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name)) }
        .filter { it.packageName != exclude }
        .sortedBy { it.label.lowercase() }

internal fun loadLauncherApps(pm: PackageManager, exclude: String): List<AppEntry> =
    loadActivities(pm, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), exclude)
        .distinctBy { it.packageName }

/** [text], and that it holds for every Profile when there are several. */
@Composable
internal fun inEveryProfile(text: String, config: Config): String =
    if (config.profiles.size == 1) text else text + " " + stringResource(R.string.in_every_profile)

/** Sets what [gesture] does in [place]. A Profile's page also links to the Gesture's other places and its Vibration. */
@Composable
internal fun ActionPickerScreen(
    gesture: Gesture,
    place: ActionPlace,
    onPickIn: (ActionPlace) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val texts = context.texts
    val pm = context.packageManager
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    // Null when the place has no action of its own, so the gesture does there what it does otherwise.
    val current = config.actionAt(gesture, place)
    val normalPage = place is ActionPlace.InProfile
    val ruleApp = (place as? ActionPlace.App)?.packageName
    var query by rememberSaveable { mutableStateOf("") }
    var showLinkDialog by rememberSaveable { mutableStateOf(false) }
    var showShortcuts by rememberSaveable { mutableStateOf(false) }
    var showRingerDialog by rememberSaveable { mutableStateOf(false) }
    var showTimerDialog by rememberSaveable { mutableStateOf(false) }
    var showFlashlightDialog by rememberSaveable { mutableStateOf(false) }
    val torch by ActionRunner.torch.collectAsStateWithLifecycle()
    val torchLevels = torch?.levels
    var showTaskerDialog by rememberSaveable { mutableStateOf(false) }
    var broadcastDraft by rememberSaveable(stateSaver = BroadcastDraftSaver) { mutableStateOf<BroadcastDraft?>(null) }
    var showDndDialog by rememberSaveable { mutableStateOf(false) }
    var leaveNextPick by rememberSaveable { mutableStateOf(false) }
    var showVibrationSheet by rememberSaveable { mutableStateOf(false) }

    // Read again when the user returns, because they may have installed or removed an app. The old list stays until then.
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val apps by produceState<List<AppEntry>?>(null, resumes) {
        value = withContext(Dispatchers.IO) {
            loadLauncherApps(pm, context.packageName)
        }
    }
    val shortcutApps by produceState<List<AppEntry>?>(null, resumes) {
        value = withContext(Dispatchers.IO) {
            loadActivities(pm, Intent(Intent.ACTION_CREATE_SHORTCUT), context.packageName)
        }
    }

    fun choose(action: SnapAction?) {
        SnapEngine.store.update { it.withAction(gesture, action, place) }
        val needsDnd = action is SnapAction.Ringer && RingerMode.SILENT in action.modes && !canUseNativeSilent() ||
            action == SnapAction.Device(DeviceAction.DO_NOT_DISTURB)
        if (needsDnd && !context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted) {
            showDndDialog = true
        } else if (action is SnapAction.TaskerTask && !context.canRunTaskerTasks()) {
            showTaskerDialog = true
        } else onDone()
    }
    val pickTaskerTask = rememberTaskerPicker(::choose)

    val shortcutResult = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode != Activity.RESULT_OK || data == null) return@rememberLauncherForActivityResult
        @Suppress("DEPRECATION")
        val shortcut = IntentCompat.getParcelableExtra(data, Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
        if (shortcut == null) {
            Toast.makeText(context, "That app's shortcuts can't be used here", Toast.LENGTH_LONG).show()
        } else if (isDirectDial(shortcut.action)) {
            Toast.makeText(context, "Direct-dial shortcuts aren't supported. Use Call a contact… instead.", Toast.LENGTH_LONG).show()
        } else if (opensOwnPackage(shortcut.toUri(Intent.URI_INTENT_SCHEME))) {
            Toast.makeText(context, R.string.own_shortcut_unsupported, Toast.LENGTH_LONG).show()
        } else {
            @Suppress("DEPRECATION")
            val name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME) ?: "Shortcut"
            choose(SnapAction.OpenShortcut(shortcut.toUri(Intent.URI_INTENT_SCHEME), name))
        }
    }

    val contactResult = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        val contact = runCatching {
            uri?.let {
                context.contentResolver.query(it, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val number = cursor.getString(cursor.getColumnIndexOrThrow(Phone.NUMBER))?.trim()
                    val name = cursor.getString(cursor.getColumnIndexOrThrow(Phone.DISPLAY_NAME))?.trim()
                    if (number.isNullOrBlank()) null else SnapAction.CallContact(number, name?.takeIf { it.isNotBlank() } ?: number)
                }
            }
        }.getOrNull()
        if (contact == null) {
            Toast.makeText(context, "Couldn't read that contact's phone number", Toast.LENGTH_LONG).show()
        } else {
            choose(contact)
        }
    }

    val search = query.trim()
    fun matches(text: String) = search.isEmpty() || text.contains(search, ignoreCase = true)
    // Opening the app that is already in front does nothing. Go to home screen leaves it.
    val filteredApps = remember(apps, search) { apps?.filter { it.packageName != ruleApp && matches(it.label) } }
    val actionsBySection = remember(search) {
        Section.entries.associateWith { section ->
            DeviceAction.entries.filter { it.section == section && it.isFoundBy(search, texts) }
        }
    }

    val title = when (place) {
        is ActionPlace.InProfile -> gesture.title
        ActionPlace.LockScreen -> R.string.on_lock_screen
        ActionPlace.ScreenOff -> R.string.with_screen_off
        is ActionPlace.App -> R.string.in_this_app
    }
    // Empty while the app's name loads. The row is there from the start, or it would appear above what is on screen.
    val intro = when (place) {
        is ActionPlace.InProfile -> config.profiles.takeIf { it.size > 1 }?.firstOrNull { it.id == place.id }?.let {
            stringResource(R.string.in_profile_intro, stringResource(gesture.title), it.name)
        }
        ActionPlace.LockScreen ->
            inEveryProfile(stringResource(R.string.lock_screen_intro, stringResource(gesture.title)), config)
        ActionPlace.ScreenOff ->
            inEveryProfile(stringResource(R.string.screen_off_intro, stringResource(gesture.title)), config)
        is ActionPlace.App -> rememberRuleApps(setOf(place.packageName))?.single()?.let {
            inEveryProfile(stringResource(R.string.in_this_app_intro, stringResource(gesture.title), it.shownName), config)
        }.orEmpty()
    }
    // Remembered here, so the list is where it was after the user chose an app for a broadcast.
    val listState = rememberLazyListState()
    val choosingFor = broadcastDraft?.takeIf { it.choosingApp }
    if (choosingFor != null) {
        BroadcastAppScreen(
            onDone = { broadcastDraft = choosingFor.copy(choosingApp = false) },
            onPick = { broadcastDraft = choosingFor.copy(app = it, choosingApp = false) },
        )
        return
    }
    SnapScaffold(title = stringResource(title), onBack = onDone) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding(),
            contentPadding = padding,
        ) {
            if (intro != null) {
                item(key = "place") {
                    Text(
                        intro,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            if (current != null && current != SnapAction.NoAction) {
                item(key = "current") {
                    PickRow(
                        icon = { VectorIcon(actionIcon(current)) },
                        title = "Current",
                        subtitle = current.label(texts),
                        subtitleDescription = current.spokenLabel(texts),
                        selected = true,
                        role = Role.Button,
                    ) { onDone() }
                }
            }
            if (normalPage) {
                item(key = "lock-screen") {
                    val locked = config.actionAt(gesture, ActionPlace.LockScreen)
                    LinkRow(
                        icon = Icons.Rounded.Lock,
                        title = stringResource(R.string.on_lock_screen),
                        summary = locked?.label(texts) ?: stringResource(R.string.same_action),
                        spokenSummary = locked?.spokenLabel(texts),
                        onClick = { onPickIn(ActionPlace.LockScreen) },
                    )
                }
                item(key = "screen-off") {
                    val screenOff = config.actionAt(gesture, ActionPlace.ScreenOff)
                    LinkRow(
                        icon = Icons.Rounded.MobileOff,
                        title = stringResource(R.string.with_screen_off),
                        summary = screenOff?.label(texts) ?: stringResource(R.string.same_as_screen_on),
                        spokenSummary = screenOff?.spokenLabel(texts),
                        onClick = { onPickIn(ActionPlace.ScreenOff) },
                    )
                }
            }
            if (normalPage && config.actionsOf(gesture).isNotEmpty()) {
                item(key = "vibration") {
                    LinkRow(
                        icon = Icons.Rounded.Vibration,
                        title = stringResource(R.string.vibration),
                        summary = vibrationSummary(config, gesture, texts),
                    ) { showVibrationSheet = true }
                }
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search actions and apps") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            val same = if (place == ActionPlace.ScreenOff) R.string.same_as_screen_on else R.string.same_action
            if (!normalPage && matches(texts.get(same))) {
                item(key = "same") {
                    val normal = config.sameInEveryProfile(gesture)
                    // With the screen on, a locked phone runs the Lock-screen action.
                    val locked = config.actionAt(gesture, ActionPlace.LockScreen)
                        ?.takeIf { place == ActionPlace.ScreenOff && it != normal }
                    PickRow(
                        icon = { VectorIcon(if (normal == null) Icons.Rounded.Layers else actionIcon(normal)) },
                        title = stringResource(same),
                        subtitle = listOfNotNull(
                            normal?.label(texts) ?: stringResource(R.string.depends_on_profile),
                            locked?.let { stringResource(R.string.lock_screen_line, it.label(texts)) },
                        ).joinToString("\n"),
                        subtitleDescription = listOfNotNull(
                            normal?.spokenLabel(texts) ?: stringResource(R.string.depends_on_profile),
                            locked?.let { stringResource(R.string.lock_screen_line, it.spokenLabel(texts)) },
                        ).joinToString(". "),
                        subtitleLines = 4,
                        selected = current == null,
                    ) { choose(null) }
                }
            }
            if (matches("Do nothing")) {
                item {
                    PickRow(
                        icon = { VectorIcon(Icons.Rounded.Block) },
                        title = "Do nothing",
                        selected = current == SnapAction.NoAction,
                    ) { choose(SnapAction.NoAction) }
                }
            }
            Section.entries.forEach { section ->
                val actions = actionsBySection.getValue(section)
                val showRinger = section == Section.PHONE && matches("Ringer mode, Ring, Vibrate, Silent")
                val showTimer = section == Section.PHONE && matches(texts.get(R.string.timer_search))
                if (actions.isNotEmpty() || showRinger || showTimer) {
                    item { SectionHeader(stringResource(section.title), Modifier.padding(horizontal = 16.dp)) }
                    if (section == Section.SWITCHES) item(key = "switches") {
                        Text(
                            stringResource(R.string.switches_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    if (showRinger) item {
                        PickRow(
                            icon = { VectorIcon(actionIcon(SnapAction.Ringer(RingerMode.entries.toList()))) },
                            title = "Ringer mode",
                            subtitle = (current as? SnapAction.Ringer)?.label(texts) ?: "Choose which modes to cycle through",
                            subtitleDescription = (current as? SnapAction.Ringer)?.spokenLabel(texts),
                            selected = current is SnapAction.Ringer,
                            role = Role.Button,
                        ) { showRingerDialog = true }
                    }
                    items(actions, key = { "device:" + it.name }) { device ->
                        val action = SnapAction.Device(device)
                        val isFlashlight = device == DeviceAction.FLASHLIGHT
                        val selected = current == action || isFlashlight && current is SnapAction.Flashlight
                        val hasBrightness = isFlashlight && torchLevels != null
                        PickRow(
                            icon = { VectorIcon(actionIcon(action)) },
                            title = stringResource(device.label),
                            subtitle = when (device) {
                                DeviceAction.FLASHLIGHT -> when {
                                    !hasBrightness -> null
                                    selected -> brightnessText((current as? SnapAction.Flashlight)?.percent)
                                    else -> stringResource(R.string.flashlight_pick_description)
                                }
                                DeviceAction.STOPWATCH -> stringResource(R.string.stopwatch_description)
                                DeviceAction.WIFI -> stringResource(R.string.wifi_description)
                                DeviceAction.AIRPLANE_MODE -> stringResource(R.string.airplane_mode_description)
                                else -> null
                            },
                            selected = selected,
                            role = if (hasBrightness) Role.Button else Role.RadioButton,
                        ) { if (hasBrightness) showFlashlightDialog = true else choose(action) }
                    }
                    if (showTimer) item {
                        val timer = current as? SnapAction.Timer
                        PickRow(
                            icon = { VectorIcon(actionIcon(SnapAction.Timer(60))) },
                            title = stringResource(R.string.timer_pick),
                            subtitle = timer?.label(texts) ?: stringResource(R.string.timer_description),
                            selected = timer != null,
                            role = Role.Button,
                        ) { showTimerDialog = true }
                    }
                }
            }

            val showCall = matches("Call a contact, dialer, phone number")
            val showLink = matches("Open a link, website, URL, deep link")
            val showShortcut = matches("App shortcut, Tasker")
            val showTasker = matches(texts.get(R.string.tasker_search))
            val showBroadcast = matches(texts.get(R.string.broadcast_search))
            if (showCall || showLink || showShortcut || showTasker || showBroadcast) {
                item { SectionHeader("More", Modifier.padding(horizontal = 16.dp)) }
                if (showCall) item {
                    PickRow(
                        icon = { VectorIcon(Icons.Rounded.Call) },
                        title = "Call a contact…",
                        subtitle = (current as? SnapAction.CallContact)?.label(texts) ?: "Open the dialer with their number filled in",
                        selected = current is SnapAction.CallContact,
                        role = Role.Button,
                    ) {
                        try {
                            contactResult.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI))
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(context, "No contact picker is available", Toast.LENGTH_SHORT).show()
                        } catch (e: SecurityException) {
                            Toast.makeText(context, "Couldn't open the contact picker", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                if (showLink) item {
                    PickRow(
                        icon = { VectorIcon(Icons.Rounded.Link) },
                        title = "Open a link…",
                        subtitle = (current as? SnapAction.OpenLink)?.url
                            ?: "A website, or a deep link like a WhatsApp chat or Spotify playlist",
                        selected = current is SnapAction.OpenLink,
                        role = Role.Button,
                    ) { showLinkDialog = true }
                }
                if (showTasker) item {
                    val task = current as? SnapAction.TaskerTask
                    PickRow(
                        icon = { VectorIcon(actionIcon(SnapAction.TaskerTask("Tasker"))) },
                        title = stringResource(R.string.tasker_pick),
                        subtitle = task?.task ?: stringResource(R.string.tasker_description),
                        selected = task != null,
                        role = Role.Button,
                        onClick = pickTaskerTask,
                    )
                }
                if (showBroadcast) item {
                    val broadcast = current as? SnapAction.SendBroadcast
                    PickRow(
                        icon = { VectorIcon(Icons.Rounded.Campaign) },
                        title = stringResource(R.string.broadcast_pick),
                        subtitle = broadcast?.label(texts) ?: stringResource(R.string.broadcast_description),
                        selected = broadcast != null,
                        role = Role.Button,
                    ) { broadcastDraft = BroadcastDraft(broadcast) }
                }
                if (showShortcut) item {
                    PickRow(
                        icon = { VectorIcon(Icons.Rounded.Bolt) },
                        title = "App shortcut…",
                        subtitle = (current as? SnapAction.OpenShortcut)?.name
                            ?: "Directions home, a Tasker shortcut, and more",
                        selected = current is SnapAction.OpenShortcut,
                        role = Role.Button,
                        expanded = showShortcuts,
                    ) { showShortcuts = !showShortcuts }
                }
                if (showShortcut && showShortcuts) {
                    val list = shortcutApps
                    if (list == null) {
                        item { Loading() }
                    } else {
                        if (list.isEmpty()) {
                            item {
                                Text(
                                    "None of your apps offer shortcuts.",
                                    modifier = Modifier.padding(horizontal = 72.dp, vertical = 8.dp),
                                )
                            }
                        }
                        items(list, key = { "shortcut:" + it.component.flattenToString() }) { entry ->
                            PickRow(
                                icon = { AppIcon(entry.component) },
                                title = entry.label,
                                selected = false,
                                role = Role.Button,
                                indent = true,
                            ) {
                                try {
                                    shortcutResult.launch(Intent(Intent.ACTION_CREATE_SHORTCUT).setComponent(entry.component))
                                } catch (e: ActivityNotFoundException) {
                                    Toast.makeText(context, "Couldn't open ${entry.label}", Toast.LENGTH_SHORT).show()
                                } catch (e: SecurityException) {
                                    Toast.makeText(context, "Couldn't open ${entry.label}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Open an app", Modifier.padding(horizontal = 16.dp)) }
            val currentApp = current as? SnapAction.OpenApp
            // On the lock screen no app is in front, and in an App rule it is always that app. So a press never leaves
            // the app picked there.
            val leaveWhenInFront = normalPage && (currentApp?.leaveWhenInFront ?: leaveNextPick)
            if (normalPage) item(key = "open-or-leave") {
                ListItem(
                    modifier = Modifier.toggleable(value = leaveWhenInFront, role = Role.Switch) { on ->
                        if (currentApp == null) leaveNextPick = on
                        else SnapEngine.store.update { it.withAction(gesture, currentApp.copy(leaveWhenInFront = on), place) }
                    },
                    headlineContent = { Text(stringResource(R.string.open_or_leave_title)) },
                    supportingContent = { Text(stringResource(R.string.open_or_leave_description)) },
                    trailingContent = { Switch(checked = leaveWhenInFront, onCheckedChange = null) },
                )
            }
            val appList = filteredApps
            if (appList == null) {
                item { Loading() }
            } else {
                items(appList, key = { "app:" + it.packageName }) { entry ->
                    PickRow(
                        icon = { AppIcon(entry.component) },
                        title = entry.label,
                        selected = current is SnapAction.OpenApp && current.packageName == entry.packageName,
                    ) { choose(SnapAction.OpenApp(entry.packageName, entry.label, leaveWhenInFront)) }
                }
            }
        }
    }

    if (showLinkDialog) {
        LinkDialog(
            initial = (current as? SnapAction.OpenLink)?.url ?: "https://",
            onDismiss = { showLinkDialog = false },
            onConfirm = { url ->
                showLinkDialog = false
                choose(SnapAction.OpenLink(url))
            },
        )
    }
    broadcastDraft?.let { draft ->
        BroadcastDialog(
            draft = draft,
            onChange = { broadcastDraft = it },
            onDismiss = { broadcastDraft = null },
            onConfirm = { broadcast ->
                broadcastDraft = null
                choose(broadcast)
            },
        )
    }
    if (showTimerDialog) {
        TimerDialog(
            initial = (current as? SnapAction.Timer)?.seconds,
            onDismiss = { showTimerDialog = false },
            onConfirm = { seconds ->
                showTimerDialog = false
                choose(SnapAction.Timer(seconds))
            },
        )
    }
    if (showFlashlightDialog && torchLevels != null) {
        FlashlightDialog(
            levels = torchLevels,
            initial = (current as? SnapAction.Flashlight)?.percent,
            onDismiss = { showFlashlightDialog = false },
            onConfirm = { percent ->
                showFlashlightDialog = false
                choose(percent?.let(SnapAction::Flashlight) ?: SnapAction.Device(DeviceAction.FLASHLIGHT))
            },
        )
    }
    if (showRingerDialog) {
        RingerSheet(
            presets = config.ringerPresets,
            selected = (current as? SnapAction.Ringer)?.modes,
            assigned = config.usedRingerPresets(),
            onPick = { modes ->
                showRingerDialog = false
                choose(SnapAction.Ringer(modes))
            },
            onSave = { old, modes ->
                SnapEngine.store.update {
                    if (old == null) it.copy(ringerPresets = it.ringerPresets + listOf(modes)) else it.editRingerPreset(old, modes)
                }
            },
            onDelete = { modes ->
                SnapEngine.store.update { it.copy(ringerPresets = it.ringerPresets - listOf(modes).toSet()) }
            },
            onDismiss = { showRingerDialog = false },
        )
    }
    if (showTaskerDialog) TaskerAccessDialog(onDone)
    if (showDndDialog) DndAccessDialog(onDone, forSilent = current is SnapAction.Ringer)
    if (showVibrationSheet && config.actionsOf(gesture).isNotEmpty()) VibrationSheet(gesture, onDismiss = { showVibrationSheet = false })
}

/** A row above the choices that opens another part of the Gesture's settings. */
@Composable
private fun LinkRow(icon: ImageVector, title: String, summary: String, spokenSummary: String? = null, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        leadingContent = { VectorIcon(icon) },
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                summary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = if (spokenSummary == null) Modifier
                else Modifier.semantics { contentDescription = spokenSummary },
            )
        },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
    )
}

@Composable
private fun PickRow(
    icon: @Composable () -> Unit,
    title: String,
    selected: Boolean,
    subtitle: String? = null,
    subtitleDescription: String? = null,
    subtitleLines: Int = 2,
    role: Role = Role.RadioButton,
    expanded: Boolean? = null,
    indent: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = if (role == Role.RadioButton) {
        Modifier.selectable(selected = selected, role = role, onClick = onClick)
    } else {
        // A row that opens something else isn't a choice itself, but still says whether it's in use.
        Modifier.clickable(role = role, onClick = onClick).semantics {
            val states = listOfNotNull(
                "Selected".takeIf { selected },
                expanded?.let { if (it) "Expanded" else "Collapsed" },
            )
            if (states.isNotEmpty()) stateDescription = states.joinToString(", ")
        }
    }
    ListItem(
        modifier = interaction.padding(start = if (indent) 40.dp else 0.dp),
        leadingContent = icon,
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) {
            {
                Text(
                    subtitle,
                    maxLines = subtitleLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (subtitleDescription == null) Modifier
                    else Modifier.semantics { contentDescription = subtitleDescription },
                )
            }
        } else {
            null
        },
        trailingContent = if (selected) {
            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        } else {
            null
        },
    )
}

@Composable
private fun VectorIcon(icon: ImageVector) {
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null) }
}

@Composable
internal fun Loading() {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

/** A direct-dial shortcut needs CALL_PHONE, which the app doesn't hold, so it would fail on every press. */
internal fun isDirectDial(shortcutAction: String?): Boolean = shortcutAction == Intent.ACTION_CALL

// Sized in bytes: the SnapKey Map service keeps the process, and this cache, alive.
private val iconCache = object : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

@Composable
internal fun AppIcon(component: ComponentName) {
    val pm = LocalContext.current.packageManager
    val sizePx = with(LocalDensity.current) { 40.dp.roundToPx() }
    val key = "${component.flattenToString()}:$sizePx"
    val icon by produceState<ImageBitmap?>(iconCache.get(key), key) {
        value = iconCache.get(key)
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching { pm.getActivityIcon(component).toBitmap(sizePx, sizePx).asImageBitmap() }
                    .getOrNull()
                    ?.also { iconCache.put(key, it) }
            }
        }
    }
    Box(Modifier.size(40.dp)) {
        icon?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
private fun LinkDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    SnapInputDialog(
        onDismissRequest = onDismiss,
        title = "Open a link",
        confirm = DialogAction("Save") { onConfirm(text.trim()) },
        confirmEnabled = SnapAction.OpenLink.isLink(text),
        dismiss = DialogAction("Cancel", onDismiss),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Link") },
            supportingText = { Text("For example spotify: or\nsms:+15551234567?body=On my way") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
    }
}
