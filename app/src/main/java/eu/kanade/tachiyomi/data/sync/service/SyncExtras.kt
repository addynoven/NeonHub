package eu.kanade.tachiyomi.data.sync.service

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupHomeRow

private fun BackupFeed.key() = Triple(source, global, savedSearch)

private fun BackupHomeRow.key() = listOf(type, source, savedSearch, person)

/**
 * Sync merge of the lists that are not tied to a single entry: a union, so that nothing on either side is lost.
 * The local copy wins where both have the same item, and local order comes first. Deletions do not travel.
 */
fun Backup.withMergedExtras(local: Backup?, remote: Backup?): Backup {
    fun <T, K> union(list: (Backup) -> List<T>, key: (T) -> K): List<T> =
        (local?.let(list).orEmpty() + remote?.let(list).orEmpty()).distinctBy(key)

    return copy(
        backupMangaExtensionStore = union(Backup::backupMangaExtensionStore) { it.indexUrl },
        backupAnimeExtensionStore = union(Backup::backupAnimeExtensionStore) { it.indexUrl },
        backupCustomButton = union(Backup::backupCustomButton) { it.name },
        backupMergedEntries = union(Backup::backupMergedEntries) { it },
        backupSavedSearches = union(Backup::backupSavedSearches) { it },
        backupFeeds = union(Backup::backupFeeds) { it.key() },
        backupHomeRows = union(Backup::backupHomeRows) { it.key() },
    )
}

/** Whether this backup has any such item that [other] lacks, meaning there is something to restore. */
fun Backup.hasExtrasMissingFrom(other: Backup): Boolean {
    fun <T, K> missing(list: (Backup) -> List<T>, key: (T) -> K): Boolean {
        val have = list(other).mapTo(HashSet(), key)
        return list(this).any { key(it) !in have }
    }

    return missing(Backup::backupMangaExtensionStore) { it.indexUrl } ||
        missing(Backup::backupAnimeExtensionStore) { it.indexUrl } ||
        missing(Backup::backupCustomButton) { it.name } ||
        missing(Backup::backupMergedEntries) { it } ||
        missing(Backup::backupSavedSearches) { it } ||
        missing(Backup::backupFeeds) { it.key() } ||
        missing(Backup::backupHomeRows) { it.key() }
}
