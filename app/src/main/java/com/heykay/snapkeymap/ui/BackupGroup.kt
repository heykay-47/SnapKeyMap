package com.heykay.snapkeymap.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SettingsBackup
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.actionSummary
import com.heykay.snapkeymap.fittedToThisPhone
import com.heykay.snapkeymap.profileSummary
import com.heykay.snapkeymap.texts
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Don't put this in a lazy list: scrolled away, it would lose the file picker's answer. */
@Composable
internal fun BackupGroup() {
    val context = LocalContext.current
    var showBackupWarning by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<SettingsBackup?>(null) }
    val backupFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) writeBackup(context, uri, SnapEngine.store.config.value)
    }
    // The picked file survives rotation; the parsed backup is read from it again if the dialog was showing.
    var restoreUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val restoreFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) restoreUri = uri
    }
    var showChooseAgain by rememberSaveable { mutableStateOf(false) }
    val chooseRestoreFile = {
        try {
            restoreFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.no_file_picker, Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(restoreUri) {
        val uri = restoreUri ?: return@LaunchedEffect
        val file = withContext(Dispatchers.IO) {
            val read = readBackup { context.contentResolver.openInputStream(uri) }
            if (read is BackupFile.Ready) BackupFile.Ready(read.backup.fittedToThisPhone(context)) else read
        }
        when (file) {
            is BackupFile.Ready -> pendingRestore = file.backup
            is BackupFile.Invalid -> {
                restoreUri = null
                Toast.makeText(context, file.message, Toast.LENGTH_LONG).show()
            }
            BackupFile.NoAccess -> {
                restoreUri = null
                showChooseAgain = true
            }
        }
    }

    SectionHeader(stringResource(R.string.settings_backup))
    SettingsCard {
        SettingsRow(Icons.Rounded.Save, stringResource(R.string.back_up_settings)) { showBackupWarning = true }
        HorizontalDivider()
        SettingsRow(Icons.Rounded.Restore, stringResource(R.string.restore_settings), onClick = chooseRestoreFile)
    }

    if (showBackupWarning) {
        SnapDialog(
            onDismissRequest = { showBackupWarning = false },
            title = stringResource(R.string.back_up_title),
            body = stringResource(R.string.back_up_body),
            confirm = DialogAction(stringResource(R.string.back_up)) {
                showBackupWarning = false
                try {
                    backupFile.launch("snapkeymap-backup-${LocalDate.now()}.json")
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, R.string.no_file_picker, Toast.LENGTH_SHORT).show()
                }
            },
            dismiss = DialogAction(stringResource(R.string.cancel)) { showBackupWarning = false },
        )
    }
    pendingRestore?.let { backup ->
        val close = {
            pendingRestore = null
            restoreUri = null
        }
        SnapDialog(
            onDismissRequest = close,
            title = stringResource(R.string.restore_title),
            body = stringResource(R.string.restore_body),
            content = {
                (backup.profileSummary(context.texts, context::phoneTime) + backup.actionSummary(context.texts)).forEach { (title, action) ->
                    Column {
                        Text(title, style = MaterialTheme.typography.labelLarge)
                        Text(action, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirm = DialogAction(stringResource(R.string.restore)) {
                SnapEngine.store.update { backup.applyTo(it) }
                close()
                Toast.makeText(context, R.string.restored, Toast.LENGTH_SHORT).show()
            },
            dismiss = DialogAction(stringResource(R.string.cancel), close),
        )
    }
    if (showChooseAgain) SnapDialog(
        onDismissRequest = { showChooseAgain = false },
        title = stringResource(R.string.choose_backup_again_title),
        body = stringResource(R.string.choose_backup_again_body),
        confirm = DialogAction(stringResource(R.string.choose_file)) {
            showChooseAgain = false
            chooseRestoreFile()
        },
        dismiss = DialogAction(stringResource(R.string.cancel)) { showChooseAgain = false },
    )
}
