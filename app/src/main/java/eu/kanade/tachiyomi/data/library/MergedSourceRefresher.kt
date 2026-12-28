package eu.kanade.tachiyomi.data.library

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.domain.items.chapter.model.toSChapter
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import logcat.LogPriority
import mihon.domain.items.chapter.interactor.FilterChaptersForDownload
import mihon.domain.items.episode.interactor.FilterEpisodesForDownload
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import kotlin.coroutines.cancellation.CancellationException

// KMK -->
/**
 * Fetches new chapters and episodes of the sources merged into an entry, honouring [MergedSourceSettings].
 * A source that fails is skipped. New items are downloaded when the primary entry's settings ask for it.
 */
@Inject
class MergedSourceRefresher(
    private val context: Context,
    private val getManga: GetManga,
    private val getAnime: GetAnime,
    private val mangaSourceManager: MangaSourceManager,
    private val animeSourceManager: AnimeSourceManager,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val syncChaptersWithSource: SyncChaptersWithSource,
    private val updateAnimeFromRemote: UpdateAnimeFromRemote,
    private val filterChaptersForDownload: FilterChaptersForDownload,
    private val filterEpisodesForDownload: FilterEpisodesForDownload,
    private val mangaDownloadManager: MangaDownloadManager,
    private val animeDownloadManager: AnimeDownloadManager,
) {

    /** [skipFavorites] for the library update, which checks those on their own. */
    suspend fun refreshManga(primary: Manga, download: Boolean, skipFavorites: Boolean = false) {
        forEachSource(isManga = true, primary.id) { id, flags ->
            val manga = getManga.await(id) ?: return@forEachSource
            if (skipFavorites && manga.favorite) return@forEachSource
            val source = mangaSourceManager.get(manga.source) ?: return@forEachSource
            val update = source.getMangaUpdate(
                manga = manga.toSManga(),
                chapters = getChaptersByMangaId.await(id).map { it.toSChapter() },
                fetchDetails = false,
                fetchChapters = true,
            )
            val added = syncChaptersWithSource.await(update.chapters, manga, source)
            if (download && flags and MergedSourceSettings.NO_DOWNLOADS == 0 && added.isNotEmpty()) {
                val wanted = filterChaptersForDownload.await(primary, added)
                if (wanted.isNotEmpty()) mangaDownloadManager.downloadChapters(manga, wanted)
            }
        }
    }

    suspend fun refreshAnime(primary: Anime, download: Boolean, skipFavorites: Boolean = false) {
        forEachSource(isManga = false, primary.id) { id, flags ->
            val anime = getAnime.await(id) ?: return@forEachSource
            if (skipFavorites && anime.favorite) return@forEachSource
            val source = animeSourceManager.get(anime.source) ?: return@forEachSource
            val added = updateAnimeFromRemote.awaitEpisodesUpdate(
                source = source,
                anime = anime,
                fetchDetails = false,
                fetchEpisodes = true,
            ).getOrThrow().newEpisodes
            if (download && flags and MergedSourceSettings.NO_DOWNLOADS == 0 && added.isNotEmpty()) {
                val wanted = filterEpisodesForDownload.await(primary, added)
                if (wanted.isNotEmpty()) animeDownloadManager.downloadEpisodes(anime, wanted)
            }
        }
    }

    private suspend fun forEachSource(isManga: Boolean, primaryId: Long, refresh: suspend (Long, Int) -> Unit) {
        val ids = MergedEntryStore.getMergedIds(context, isManga, primaryId)
        if (ids.isEmpty()) return
        ids.forEach { id ->
            val flags = MergedSourceSettings.flags(context, isManga, primaryId, id)
            if (flags and MergedSourceSettings.NO_UPDATES != 0) return@forEach
            try {
                refresh(id, flags)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                logcat(LogPriority.WARN, e) { "Failed to refresh merged entry $id" }
            }
        }
        MergedSourceSettings.notifyRefreshed()
    }
}
// KMK <--
