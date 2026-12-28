package eu.kanade.tachiyomi.data.sync.service

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupMergedEntry
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import io.kotest.matchers.shouldBe
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

@Execution(ExecutionMode.CONCURRENT)
class SyncExtrasTest {

    private val a = BackupSavedSearch(name = "a", source = 1)
    private val b = BackupSavedSearch(name = "b", source = 1)

    private val local = Backup(
        backupSavedSearches = listOf(a),
        backupFeeds = listOf(BackupFeed(source = 2), BackupFeed(source = 1, savedSearch = a)),
        backupMergedEntries = listOf(BackupMergedEntry(primaryUrl = "p", url = "x")),
    )
    private val remote = Backup(
        backupSavedSearches = listOf(b, a),
        backupFeeds = listOf(BackupFeed(source = 1, savedSearch = a), BackupFeed(source = 3)),
    )

    @Test
    fun `merge keeps both sides once, local order first`() {
        val merged = Backup().withMergedExtras(local, remote)

        merged.backupSavedSearches shouldBe listOf(a, b)
        merged.backupFeeds shouldBe local.backupFeeds + BackupFeed(source = 3)
        merged.backupMergedEntries shouldBe local.backupMergedEntries
    }

    @Test
    fun `an older remote without the new lists loses nothing`() {
        val merged = Backup().withMergedExtras(local, Backup())

        merged.backupFeeds shouldBe local.backupFeeds
        merged.hasExtrasMissingFrom(local) shouldBe false
    }

    @Test
    fun `only items missing on this device need a restore`() {
        remote.hasExtrasMissingFrom(local) shouldBe true
        local.hasExtrasMissingFrom(local) shouldBe false
    }

    @Test
    fun `new fields survive encoding and old backups still decode`() {
        val bytes = ProtoBuf.encodeToByteArray(Backup.serializer(), local)
        ProtoBuf.decodeFromByteArray(Backup.serializer(), bytes) shouldBe local

        val old = ProtoBuf.decodeFromByteArray(Backup.serializer(), byteArrayOf())
        old.backupSavedSearches shouldBe emptyList()
        old.backupFeeds shouldBe emptyList()
    }
}
