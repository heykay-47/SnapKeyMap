package com.heykay.snapkeymap.ui

import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.backupToJson
import java.io.FileNotFoundException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadBackupTest {
    @Test fun readsABackup() {
        val file = readBackup { backupToJson(Config(holdMs = 800)).byteInputStream() }
        assertEquals(800L, (file as BackupFile.Ready).backup.holdMs)
    }

    @Test fun lostAccessAsksForTheFileAgain() {
        assertEquals(BackupFile.NoAccess, readBackup { throw SecurityException("Permission Denial") })
        assertEquals(BackupFile.NoAccess, readBackup { throw FileNotFoundException("gone") })
    }

    @Test fun aFileThatOpensButCannotBeUsedSaysWhy() {
        assertEquals(
            BackupFile.Invalid("The backup must have an integer format version."),
            readBackup { "{}".byteInputStream() },
        )
        assertEquals(
            BackupFile.Invalid("The backup file is too large. Choose a file smaller than 1 MB."),
            readBackup { ByteArray(1024 * 1024 + 1).inputStream() },
        )
    }

    @Test fun otherReadFailuresAreReported() {
        val failed = BackupFile.Invalid("Couldn't read the backup file")
        assertEquals(failed, readBackup { throw IOException("network") })
        assertEquals(failed, readBackup { null })
    }
}
