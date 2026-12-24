package com.heykay.snapkeymap.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Looks3
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.heykay.snapkeymap.DeviceAction
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnapScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    titleLeadingContent: (@Composable () -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        // TalkBack says the pane's title when the page opens.
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).semantics { paneTitle = title },
        bottomBar = bottomBar,
        topBar = {
            TopAppBar(
                title = {
                    if (titleLeadingContent == null) {
                        Text(title, modifier = Modifier.semantics { heading() })
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            titleLeadingContent()
                            Text(title, modifier = Modifier.weight(1f).semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        },
        content = content,
    )
}

fun gestureIcon(gesture: Gesture): ImageVector = when (gesture) {
    Gesture.SINGLE -> Icons.Rounded.TouchApp
    Gesture.DOUBLE -> Icons.Rounded.Repeat
    Gesture.TRIPLE -> Icons.Rounded.Looks3
    Gesture.LONG -> Icons.Rounded.Timer
    Gesture.TAP_HOLD -> Icons.Rounded.Timer
}

fun actionIcon(action: SnapAction): ImageVector = when (action) {
    SnapAction.NoAction -> Icons.Rounded.Block
    is SnapAction.OpenApp -> Icons.Rounded.Apps
    is SnapAction.OpenShortcut -> Icons.Rounded.Bolt
    is SnapAction.OpenLink -> Icons.Rounded.Link
    is SnapAction.CallContact -> Icons.Rounded.Call
    is SnapAction.Ringer -> Icons.Rounded.Vibration
    is SnapAction.Timer -> Icons.Rounded.HourglassBottom
    is SnapAction.TaskerTask -> Icons.Rounded.SmartToy
    is SnapAction.SendBroadcast -> Icons.Rounded.Campaign
    is SnapAction.Flashlight -> Icons.Rounded.FlashlightOn
    is SnapAction.Device -> when (action.action) {
        DeviceAction.FLASHLIGHT -> Icons.Rounded.FlashlightOn
        DeviceAction.DO_NOT_DISTURB -> Icons.Rounded.DoNotDisturbOn
        DeviceAction.STOPWATCH -> Icons.Rounded.Timer
        DeviceAction.WIFI -> Icons.Rounded.Wifi
        DeviceAction.BLUETOOTH -> Icons.Rounded.Bluetooth
        DeviceAction.MOBILE_DATA -> Icons.Rounded.SignalCellularAlt
        DeviceAction.AUTO_ROTATE -> Icons.Rounded.ScreenRotation
        DeviceAction.LOCATION -> Icons.Rounded.LocationOn
        DeviceAction.AIRPLANE_MODE -> Icons.Rounded.AirplanemodeActive
        DeviceAction.SCREENSHOT -> Icons.Rounded.Screenshot
        DeviceAction.CIRCLE_TO_SEARCH -> Icons.Rounded.ImageSearch
        DeviceAction.LOCK_SCREEN -> Icons.Rounded.Lock
        DeviceAction.NOTIFICATIONS -> Icons.Rounded.Notifications
        DeviceAction.QUICK_SETTINGS -> Icons.Rounded.Tune
        DeviceAction.RECENT_APPS -> Icons.Rounded.Dashboard
        DeviceAction.HOME -> Icons.Rounded.Home
        DeviceAction.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
        DeviceAction.POWER_MENU -> Icons.Rounded.PowerSettingsNew
        DeviceAction.PLAY_PAUSE -> Icons.Rounded.PlayArrow
        DeviceAction.NEXT_TRACK -> Icons.Rounded.SkipNext
        DeviceAction.PREVIOUS_TRACK -> Icons.Rounded.SkipPrevious
        DeviceAction.MEDIA_VOLUME_UP -> Icons.AutoMirrored.Rounded.VolumeUp
        DeviceAction.MEDIA_VOLUME_DOWN -> Icons.AutoMirrored.Rounded.VolumeDown
        DeviceAction.MEDIA_MUTE -> Icons.AutoMirrored.Rounded.VolumeOff
        DeviceAction.VOLUME_PANEL -> Icons.AutoMirrored.Rounded.VolumeUp
        DeviceAction.CAMERA -> Icons.Rounded.PhotoCamera
        DeviceAction.VIDEO_CAMERA -> Icons.Rounded.Videocam
        DeviceAction.ASSISTANT -> Icons.Rounded.Mic
        DeviceAction.WIFI_PANEL -> Icons.Rounded.Wifi
        DeviceAction.BLUETOOTH_SETTINGS -> Icons.Rounded.Bluetooth
        DeviceAction.NFC_PANEL -> Icons.Rounded.Nfc
        DeviceAction.INTERNET_PANEL -> Icons.Rounded.Wifi
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
    )
}

/** The card that groups settings rows and content blocks, in one tone on every screen. */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        content = content,
    )
}

/** A name that the user or another app chose, so it can be of any length. The app's own text must wrap instead. */
@Composable
internal fun NameText(name: String) = Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis)

/** A row in a [SettingsCard] that opens a page, a dialog or a system screen. [summary] shows its current value. */
@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    summary: String? = null,
    summaryMaxLines: Int = Int.MAX_VALUE,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, contentDescription = null) },
        supportingContent = if (summary == null) null else {
            { Text(summary, maxLines = summaryMaxLines, overflow = TextOverflow.Ellipsis) }
        },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
    )
}

/** A text button whose label lines up with the text above it. Material pads text button labels by 12 dp. */
@Composable
fun CardTextButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = modifier.offset(x = (-12).dp)) { Text(text) }
}

/** A tinted card with an icon, a title and some text, for tips and status messages. */
@Composable
fun NoteCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    actions: (@Composable () -> Unit)? = null,
) {
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium)
                if (actions != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        actions()
                    }
                }
            }
        }
    }
}

/**
 * TalkBack speaks [message] when it appears or changes. Only a live region that is already on screen is spoken, and one
 * without a height doesn't count, so this takes 1 dp while [message] is null. [gap] is the space above the message.
 */
@Composable
internal fun SpokenMessage(message: String?, gap: Dp, content: @Composable (String) -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 1.dp).clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            if (message != null) contentDescription = message
        },
    ) {
        if (message != null) Box(Modifier.padding(top = gap)) { content(message) }
    }
}

/** True when the phone's text is so large that things side by side need a line each. */
@Composable
internal fun hasLargeText(): Boolean = LocalDensity.current.fontScale >= 1.3f

class DialogAction(val label: String, val onClick: () -> Unit)

/**
 * The app's one dialog shape: at most two text buttons, [dismiss] before [confirm].
 * [body] and [content] share one scrolling column, so the title and buttons stay pinned.
 */
@Composable
fun SnapDialog(
    onDismissRequest: () -> Unit,
    confirm: DialogAction,
    dismiss: DialogAction? = null,
    confirmEnabled: Boolean = true,
    title: String? = null,
    body: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { TextButton(onClick = confirm.onClick, enabled = confirmEnabled) { Text(confirm.label) } },
        dismissButton = if (dismiss == null) null else { { TextButton(onClick = dismiss.onClick) { Text(dismiss.label) } } },
        title = if (title == null) null else { { Text(title) } },
        text = dialogText(body, content),
    )
}

/**
 * [SnapDialog] for a text field. The keyboard covers an [AlertDialog]'s pinned buttons in landscape,
 * so here the dialog stays above the keyboard and the title, [content] and buttons scroll together.
 */
@Composable
fun SnapInputDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirm: DialogAction,
    dismiss: DialogAction,
    confirmEnabled: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    // The window fills the screen so the keyboard's insets reach the content. The platform then
    // treats every tap as inside the dialog, so the scrim dismisses taps outside the card itself.
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize()) {
            Spacer(Modifier.fillMaxSize().pointerInput(onDismissRequest) { detectTapGestures { onDismissRequest() } })
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
                Surface(
                    modifier = Modifier.widthIn(min = 280.dp, max = 560.dp).semantics { paneTitle = title },
                    shape = AlertDialogDefaults.shape,
                    color = AlertDialogDefaults.containerColor,
                    tonalElevation = AlertDialogDefaults.TonalElevation,
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = AlertDialogDefaults.titleContentColor,
                            modifier = Modifier.padding(bottom = 16.dp),
                        )
                        CompositionLocalProvider(
                            LocalContentColor provides AlertDialogDefaults.textContentColor,
                            LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                        ) { content() }
                        Row(
                            Modifier.align(Alignment.End).padding(top = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(onClick = dismiss.onClick) { Text(dismiss.label) }
                            TextButton(onClick = confirm.onClick, enabled = confirmEnabled) { Text(confirm.label) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * [SnapDialog] with its [actions] stacked top to bottom above [dismiss]. Only for the Play Store fee
 * pop-up, whose two support links can't share one confirm button.
 */
@Composable
fun SnapStackedDialog(
    onDismissRequest: () -> Unit,
    title: String,
    body: String,
    actions: List<DialogAction>,
    dismiss: DialogAction,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                (actions + dismiss).forEach { TextButton(onClick = it.onClick) { Text(it.label) } }
            }
        },
        title = { Text(title) },
        text = dialogText(body, null),
    )
}

private fun dialogText(body: String?, content: (@Composable ColumnScope.() -> Unit)?): (@Composable () -> Unit)? =
    if (body == null && content == null) null else {
        {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (body != null) Text(body)
                if (content != null) content()
            }
        }
    }

/** A "Don't ask again" checkbox whose label toggles it too. */
@Composable
fun DontAskAgainCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Checkbox)
            .minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text("Don't ask again")
    }
}

internal fun openFailureMessage(action: String?, scheme: String?): String =
    if (action == Intent.ACTION_VIEW && (scheme == "http" || scheme == "https")) {
        "Couldn't open the link. Install or turn on a web browser."
    } else {
        "Couldn't open that screen on this phone"
    }

fun Context.openSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, openFailureMessage(intent.action, intent.scheme), Toast.LENGTH_SHORT).show()
    } catch (e: SecurityException) {
        Toast.makeText(this, openFailureMessage(intent.action, intent.scheme), Toast.LENGTH_SHORT).show()
    }
}

fun Context.openPhoneSettings() = openSafely(
    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
)

fun Context.openAccessibilitySettings() = openSafely(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

fun Context.openAppInfo() =
    openSafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

@SuppressLint("BatteryLife")
fun Context.requestBackgroundOperation() =
    openSafely(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))

fun Context.copyText(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("SnapKey Map", text))
    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
}

fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    openSafely(Intent.createChooser(send, null))
}
