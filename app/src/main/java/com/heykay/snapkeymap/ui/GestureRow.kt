package com.heykay.snapkeymap.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.texts

/**
 * [lockScreenAction] is null when the gesture does the same on the lock screen, and then the row doesn't mention it.
 * With [sameAsNormal], [action] is the normal one and the row says so. [clickLabel] is what TalkBack says a tap does.
 */
@Composable
internal fun GestureRow(
    gesture: Gesture,
    action: SnapAction,
    available: Boolean,
    lockScreenAction: SnapAction?,
    onClick: () -> Unit,
    onTry: (() -> Unit)? = null,
    sameAsNormal: Boolean = false,
    clickLabel: String? = null,
) {
    ListItem(
        modifier = Modifier.clickable(enabled = available, onClickLabel = clickLabel, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(gestureIcon(gesture), contentDescription = null) },
        headlineContent = { Text(stringResource(gesture.title)) },
        supportingContent = {
            if (available) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val normal = actionLabel(action)
                    if (sameAsNormal) {
                        ActionLine(
                            actionIcon(action),
                            stringResource(R.string.same_action_line, normal.shown),
                            stringResource(R.string.same_action_line, normal.spoken),
                        )
                    } else {
                        ActionLine(actionIcon(action), normal.shown, normal.spoken)
                    }
                    if (lockScreenAction != null) {
                        val locked = actionLabel(lockScreenAction)
                        ActionLine(
                            Icons.Rounded.Lock,
                            stringResource(R.string.lock_screen_line, locked.shown),
                            stringResource(R.string.lock_screen_line, locked.spoken),
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(stringResource(
                        if (gesture == Gesture.TRIPLE) R.string.release_not_reported else R.string.hold_not_reported,
                    ))
                }
            }
        },
        trailingContent = {
            if (available) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Try runs the action with the phone unlocked, which would show nothing about a Lock-screen action.
                    if (action != SnapAction.NoAction && onTry != null) {
                        IconButton(onClick = onTry) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.try_gesture, stringResource(gesture.title)))
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
        },
    )
}

private class ActionLabel(val shown: String, val spoken: String)

@Composable
private fun actionLabel(action: SnapAction): ActionLabel {
    val context = LocalContext.current
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val packageName = (action as? SnapAction.OpenApp)?.packageName
    val missingApp = remember(packageName, resumes) {
        packageName != null && context.packageManager.getLaunchIntentForPackage(packageName) == null
    }
    if (missingApp) return stringResource(R.string.app_not_installed).let { ActionLabel(it, it) }
    return ActionLabel(action.label(context.texts), action.spokenLabel(context.texts))
}

@Composable
private fun ActionLine(icon: ImageVector, label: String, spokenLabel: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(
            label,
            // Enough for "Lock screen: Flashlight on / off, 25%" at the largest text size.
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { contentDescription = spokenLabel },
        )
    }
}
