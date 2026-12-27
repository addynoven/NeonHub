package eu.kanade.tachiyomi.data.backup

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.models.BackupMergedEntry
import eu.kanade.tachiyomi.data.library.MergedEntryStore
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.GetAnimeByUrlAndSourceId
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.model.Manga

/**
 * Carries merged entries through a backup. Database ids change on restore, so each side of a merge is
 * written as its source and url and looked up again afterwards.
 */
@Inject
class MergeBackup(
    private val context: Context,
    private val getManga: GetManga,
    private val getMangaByUrlAndSourceId: GetMangaByUrlAndSourceId,
    private val getAnime: GetAnime,
    private val getAnimeByUrlAndSourceId: GetAnimeByUrlAndSourceId,
) {

    /** Manga merged into another entry: they must be in the backup even when not in the library. */
    suspend fun mergedManga(): List<Manga> = secondaryIds(isManga = true).mapNotNull { getManga.await(it) }

    suspend fun mergedAnime(): List<Anime> = secondaryIds(isManga = false).mapNotNull { getAnime.await(it) }

    suspend fun create(): List<BackupMergedEntry> =
        MergedEntryStore.all(context).flatMap { (key, secondaries) ->
            val isManga = key.startsWith("manga:")
            val primary = locate(isManga, key.substringAfter(':').toLong()) ?: return@flatMap emptyList()
            secondaries.mapNotNull { id ->
                val (source, url) = locate(isManga, id) ?: return@mapNotNull null
                BackupMergedEntry(isManga, primary.first, primary.second, source, url)
            }
        }

    /** Call after the entries themselves have been restored. */
    suspend fun restore(merges: List<BackupMergedEntry>) {
        merges.forEach {
            val primary = find(it.isManga, it.primaryUrl, it.primarySource) ?: return@forEach
            val secondary = find(it.isManga, it.url, it.source) ?: return@forEach
            MergedEntryStore.addMerge(context, it.isManga, primary, secondary)
        }
    }

    private fun secondaryIds(isManga: Boolean): List<Long> {
        val prefix = if (isManga) "manga:" else "anime:"
        return MergedEntryStore.all(context).filterKeys { it.startsWith(prefix) }.values.flatten().distinct()
    }

    private suspend fun locate(isManga: Boolean, id: Long): Pair<Long, String>? = if (isManga) {
        getManga.await(id)?.let { it.source to it.url }
    } else {
        getAnime.await(id)?.let { it.source to it.url }
    }

    private suspend fun find(isManga: Boolean, url: String, source: Long): Long? = if (isManga) {
        getMangaByUrlAndSourceId.await(url, source)?.id
    } else {
        getAnimeByUrlAndSourceId.await(url, source)?.id
    }
}
