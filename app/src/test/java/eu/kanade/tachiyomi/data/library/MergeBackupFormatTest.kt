package eu.kanade.tachiyomi.data.library

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupMergedEntry
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MergeBackupFormatTest {

    @Test
    fun `merges survive the backup format`() {
        val merges = listOf(BackupMergedEntry(false, 1, "/a", 2, "/b"))
        val bytes = ProtoBuf.encodeToByteArray(
            Backup.serializer(),
            Backup(isLegacy = false, backupMergedEntries = merges),
        )

        assertEquals(merges, ProtoBuf.decodeFromByteArray(Backup.serializer(), bytes).backupMergedEntries)
    }
}
