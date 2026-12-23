package com.heykay.snapkeymap.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import com.heykay.snapkeymap.BackupResult
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SettingsBackup
import com.heykay.snapkeymap.backupToJson
import com.heykay.snapkeymap.parseBackup
import java.io.FileNotFoundException
import java.io.InputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_BACKUP_BYTES = 1024 * 1024

/** Belongs to the app, not a screen, so rotating the phone can't cancel a write or lose its result. */
private val backupWrites = CoroutineScope(SupervisorJob() + Dispatchers.Main)

internal fun writeBackup(context: Context, uri: Uri, config: Config) {
    val app = context.applicationContext
    backupWrites.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val output = checkNotNull(app.contentResolver.openOutputStream(uri, "wt"))
                output.bufferedWriter(Charsets.UTF_8).use { it.write(backupToJson(config)) }
            }
        }
        Toast.makeText(app, if (result.isSuccess) R.string.backed_up else R.string.back_up_failed, Toast.LENGTH_SHORT).show()
    }
}

internal sealed interface BackupFile {
    data class Ready(val backup: SettingsBackup) : BackupFile
    data class Invalid(val message: String) : BackupFile
    /** The app can't open the file, for example because Android ended its access. Only choosing it again helps. */
    data object NoAccess : BackupFile
}

internal fun readBackup(open: () -> InputStream?): BackupFile = try {
    val text = checkNotNull(open()).use { stream ->
        val bytes = ByteArray(MAX_BACKUP_BYTES + 1)
        var size = 0
        while (size < bytes.size) {
            val count = stream.read(bytes, size, bytes.size - size)
            if (count < 0) break
            size += count
        }
        require(size <= MAX_BACKUP_BYTES) { "The backup file is too large. Choose a file smaller than 1 MB." }
        String(bytes, 0, size, Charsets.UTF_8)
    }
    when (val parsed = parseBackup(text)) {
        is BackupResult.Ok -> BackupFile.Ready(parsed.backup)
        is BackupResult.Error -> BackupFile.Invalid(parsed.message)
    }
} catch (_: SecurityException) {
    BackupFile.NoAccess
} catch (_: FileNotFoundException) {
    BackupFile.NoAccess
} catch (error: Exception) {
    BackupFile.Invalid((error as? IllegalArgumentException)?.message ?: "Couldn't read the backup file")
}
