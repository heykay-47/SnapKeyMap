package com.heykay.snapkeymap.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAction

/** What the user has entered so far. While [choosingApp], the list of apps shows in place of the dialog. */
internal data class BroadcastDraft(
    val text: String = "",
    val app: SnapAction.SendBroadcast.App? = null,
    val choosingApp: Boolean = false,
) {
    constructor(current: SnapAction.SendBroadcast?) : this(current?.intentAction.orEmpty(), current?.app)

    /** Null until [text] is an action that can be sent. */
    val broadcast: SnapAction.SendBroadcast? get() = SnapAction.SendBroadcast.typed(text, app)
}

internal val BroadcastDraftSaver = listSaver<BroadcastDraft?, String>(
    save = { draft ->
        if (draft == null) emptyList()
        else listOfNotNull(draft.text, draft.choosingApp.toString(), draft.app?.packageName, draft.app?.name)
    },
    restore = { saved ->
        val app = if (saved.size == 4) SnapAction.SendBroadcast.App(saved[2], saved[3]) else null
        BroadcastDraft(saved[0], app, choosingApp = saved[1].toBoolean())
    },
)

@Composable
internal fun BroadcastDialog(
    draft: BroadcastDraft,
    onChange: (BroadcastDraft) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (SnapAction.SendBroadcast) -> Unit,
) {
    val broadcast = draft.broadcast
    val invalid = broadcast == null && draft.text.isNotBlank()
    SnapInputDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.broadcast_title),
        confirm = DialogAction(stringResource(R.string.save)) { broadcast?.let(onConfirm) },
        confirmEnabled = broadcast != null,
        dismiss = DialogAction(stringResource(R.string.cancel), onDismiss),
    ) {
        Text(stringResource(R.string.broadcast_help))
        OutlinedTextField(
            value = draft.text,
            onValueChange = { onChange(draft.copy(text = it)) },
            label = { Text(stringResource(R.string.broadcast_action)) },
            supportingText = {
                Text(stringResource(if (invalid) R.string.broadcast_action_invalid else R.string.broadcast_action_help))
            },
            isError = invalid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        )
        OutlinedButton(onClick = { onChange(draft.copy(choosingApp = true)) }, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.broadcast_app, draft.app?.name ?: stringResource(R.string.broadcast_any_app)),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(stringResource(R.string.broadcast_app_help), Modifier.padding(top = 8.dp))
    }
}

/** Lists only apps with an icon. Android hides others from SnapKey Map, so it couldn't check them on a press. */
@Composable
internal fun BroadcastAppScreen(onDone: () -> Unit, onPick: (SnapAction.SendBroadcast.App?) -> Unit) {
    BackHandler(onBack = onDone)
    AppListScreen(
        title = stringResource(R.string.broadcast_choose_app),
        onDone = onDone,
        first = {
            ListItem(
                modifier = Modifier.clickable(role = Role.Button) { onPick(null) },
                leadingContent = {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Apps, contentDescription = null)
                    }
                },
                headlineContent = { Text(stringResource(R.string.broadcast_any_app)) },
                supportingContent = { Text(stringResource(R.string.broadcast_any_app_help)) },
            )
        },
    ) { app ->
        SnapAction.SendBroadcast.App.of(app.packageName, app.shownName)?.let { target ->
            RuleAppRow(app, rule = null, stringResource(R.string.broadcast_choose_app_label)) { onPick(target) }
        }
    }
}
