package eu.kanade.tachiyomi.data.library.details

import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.tachiyomi.animesource.model.FetchType
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.source.local.entries.anime.isLocal
import tachiyomi.source.local.entries.manga.isLocal

/** Whether a library update should ask for this title's details. */
suspend fun Manga.lacksDetails(sources: MangaSourceManager): Boolean =
    !initialized && !isLocal() && sources.getOrStub(source) !is StubMangaSource

fun Anime.lacksDetails(sources: AnimeSourceManager): Boolean =
    !initialized && !isLocal() && sources.getOrStub(source) !is StubAnimeSource

/** Asks the source for the details only, the chapter list is left as it is. */
suspend fun loadDetails(manga: Manga, sources: MangaSourceManager, updateManga: UpdateManga) {
    val update = sources.getOrStub(manga.source)
        .getMangaUpdate(manga.toSManga(), emptyList(), fetchDetails = true, fetchChapters = false)
    check(updateManga.awaitUpdateFromSource(manga, update.manga, manualFetch = false))
}

suspend fun loadDetails(anime: Anime, sources: AnimeSourceManager, updateAnime: UpdateAnime) {
    val source = sources.getOrStub(anime.source)
    val remote = when (anime.fetchType) {
        FetchType.Episodes ->
            source.getAnimeEpisodeUpdate(anime.toSAnime(), emptyList(), fetchDetails = true, fetchEpisodes = false)
                .anime

        FetchType.Seasons ->
            source.getAnimeSeasonUpdate(anime.toSAnime(), emptyList(), fetchDetails = true, fetchSeasons = false)
                .anime
    }
    check(updateAnime.awaitUpdateFromSource(anime, remote, manualFetch = false))
}
