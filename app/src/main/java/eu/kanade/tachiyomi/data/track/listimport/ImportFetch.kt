package eu.kanade.tachiyomi.data.track.listimport

import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.source.MangaSource
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga

// An imported title gets its details along with its list, as one added from Browse does. The list is needed either
// way, the progress from the tracker is marked on it.

suspend fun fetchImportedManga(
    manga: Manga,
    source: MangaSource,
    wantDetails: Boolean,
    updateManga: UpdateManga,
    syncChaptersWithSource: SyncChaptersWithSource,
) = withDetailsIfPossible(wantDetails) { details ->
    val update = source.getMangaUpdate(manga.toSManga(), emptyList(), fetchDetails = details, fetchChapters = true)
    if (details) updateManga.awaitUpdateFromSource(manga, update.manga, manualFetch = false)
    syncChaptersWithSource.await(update.chapters, manga, source, manualFetch = false)
}

suspend fun fetchImportedAnime(
    anime: Anime,
    source: AnimeSource,
    wantDetails: Boolean,
    updateAnimeFromRemote: UpdateAnimeFromRemote,
) = withDetailsIfPossible(wantDetails) { details ->
    when (anime.fetchType) {
        FetchType.Episodes -> updateAnimeFromRemote.awaitEpisodesUpdate(
            source = source,
            anime = anime,
            fetchDetails = details,
            fetchEpisodes = true,
        ).getOrThrow()

        FetchType.Seasons -> updateAnimeFromRemote.awaitSeasonsUpdate(
            source = source,
            anime = anime,
            fetchDetails = details,
            fetchSeasons = true,
        ).getOrThrow()
    }
}

/**
 * A source that can't give the details still has to give the list; the title then stays "details missing". A source
 * that can't give either doesn't stop the title from being added.
 */
private suspend fun withDetailsIfPossible(wantDetails: Boolean, fetch: suspend (details: Boolean) -> Unit) {
    for (details in if (wantDetails) listOf(true, false) else listOf(false)) {
        try {
            fetch(details)
            return
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            ListImportSession.logcat(LogPriority.WARN, e) { "Could not fetch an imported title (details: $details)" }
        }
    }
}
