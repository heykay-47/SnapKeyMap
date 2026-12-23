package com.heykay.snapkeymap.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

@Composable
internal fun GestureRow(
    gesture: Gesture,
    action: SnapAction,
    available: Boolean,
    unlockedOnly: Boolean,
    onUnlockedOnlyChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onTry: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val packageName = (action as? SnapAction.OpenApp)?.packageName
    val missingApp = remember(packageName, resumes) {
        packageName != null && context.packageManager.getLaunchIntentForPackage(packageName) == null
    }
    val label = if (missingApp) stringResource(R.string.app_not_installed) else action.label(context.texts)
    val spokenLabel = if (missingApp) label else action.spokenLabel(context.texts)
    ListItem(
        modifier = Modifier.clickable(enabled = available, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(gestureIcon(gesture), contentDescription = null) },
        headlineContent = { Text(stringResource(gesture.title)) },
        supportingContent = {
            if (available) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(actionIcon(action), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        label,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { contentDescription = spokenLabel },
                    )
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
                    if (action != SnapAction.NoAction) {
                        if (onTry != null) {
                            IconButton(onClick = onTry) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.try_gesture, stringResource(gesture.title)))
                            }
                        }
                        IconToggleButton(checked = unlockedOnly, onCheckedChange = onUnlockedOnlyChange) {
                            Icon(
                                if (unlockedOnly) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = stringResource(R.string.only_when_unlocked),
                                tint = if (unlockedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
        },
    )
}

@Composable
internal fun UnlockHintDialog(onDismiss: () -> Unit) {
    SnapDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.only_when_unlocked),
        body = stringResource(R.string.only_when_unlocked_body),
        confirm = DialogAction(stringResource(R.string.ok), onDismiss),
    )
}
