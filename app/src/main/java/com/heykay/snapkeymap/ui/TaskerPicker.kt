package com.heykay.snapkeymap.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.heykay.snapkeymap.PICK_TASK_ACTION
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.RUN_TASKS_PERMISSION
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.canAskForTaskerPermission
import com.heykay.snapkeymap.canRunTaskerTasks
import com.heykay.snapkeymap.taskerPackage

/** Returns a function that opens Tasker's own task picker. Backing out of it changes nothing. */
@Composable
internal fun rememberTaskerPicker(onPick: (SnapAction.TaskerTask) -> Unit): () -> Unit {
    val context = LocalContext.current
    fun show(@StringRes text: Int) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = SnapAction.TaskerTask.named(result.data?.dataString)
        if (task != null) onPick(task)
        else if (result.resultCode == Activity.RESULT_OK) show(R.string.tasker_pick_empty)
    }
    return {
        val tasker = context.taskerPackage()
        if (tasker == null) {
            show(R.string.tasker_not_installed)
        } else try {
            launcher.launch(Intent(PICK_TASK_ACTION).setPackage(tasker))
        } catch (_: ActivityNotFoundException) {
            show(R.string.tasker_pick_failed)
        } catch (_: SecurityException) {
            show(R.string.tasker_pick_failed)
        }
    }
}

/**
 * Asks Android to let SnapKey Map run Tasker's tasks, and closes itself once it may. With [onDontAskAgainChange], this
 * is the access prompt an action opens.
 */
@Composable
internal fun TaskerAccessDialog(
    onDone: () -> Unit,
    dontAskAgain: Boolean = false,
    onDontAskAgainChange: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val canAsk = remember { context.canAskForTaskerPermission() }
    var useSettings by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // After a second refusal Android answers no without showing its prompt.
        useSettings = !granted && activity?.shouldShowRequestPermissionRationale(RUN_TASKS_PERMISSION) != true
    }
    val granted by rememberAccessChecks(read = { context.canRunTaskerTasks() }, needsPoll = { false })

    LaunchedEffect(granted) {
        if (granted) {
            onDontAskAgainChange?.invoke(false)
            onDone()
        }
    }

    SnapDialog(
        onDismissRequest = onDone,
        title = stringResource(R.string.tasker_access_title),
        body = stringResource(
            when {
                !canAsk -> R.string.tasker_access_reinstall
                useSettings -> R.string.tasker_access_settings
                else -> R.string.tasker_access_body
            },
        ),
        confirm = when {
            !canAsk -> DialogAction(stringResource(R.string.ok), onDone)
            useSettings -> DialogAction(stringResource(R.string.tasker_access_app_info)) { context.openAppInfo() }
            else -> DialogAction(stringResource(R.string.tasker_access_allow)) { request.launch(RUN_TASKS_PERMISSION) }
        },
        dismiss = if (canAsk) DialogAction(stringResource(R.string.not_now), onDone) else null,
    ) {
        if (onDontAskAgainChange != null) DontAskAgainCheckbox(dontAskAgain, onDontAskAgainChange)
    }
}
