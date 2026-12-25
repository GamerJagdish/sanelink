package com.sanelink.app.ui.screens

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import com.sanelink.app.core.backup.SaneLinkBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the backup dialogs keep while Android recreates the screen (theme change, rotation). */
class BackupSaverTest {

    private fun <T> Saver<T, String>.saved(value: T): String? = with(SaverScope { true }) { save(value) }

    @Test
    fun `pasted text survives unless it could overflow the saved state`() {
        val kept = "x".repeat(MAX_SAVED_BACKUP_TEXT)
        assertEquals(kept, BackupTextSaver.saved(kept)?.let(BackupTextSaver::restore))
        assertNull(BackupTextSaver.saved(kept + "x"))
    }

    @Test
    fun `a backup waiting for an answer survives unless it is too big`() {
        val backup = SaneLinkBackup(exportedAt = 5, disabledProviders = setOf("amazon", "youtube"))
        assertEquals(backup, PendingBackupSaver.saved(backup)?.let(PendingBackupSaver::restore))
        assertNull(PendingBackupSaver.saved(null))
        val huge = backup.copy(disabledProviders = List(20_000) { "provider$it" }.toSet())
        assertNull(PendingBackupSaver.saved(huge))
    }
}
