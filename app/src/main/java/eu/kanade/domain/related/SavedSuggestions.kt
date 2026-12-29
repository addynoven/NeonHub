package eu.kanade.domain.related

import tachiyomi.data.home.HomeSourceSuggestion
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga

/*
 * What an extension suggested, as stored rows and back. SourceSuggestionsCache holds it in memory; these rows keep
 * it across a restart, for the same time, and are what the Home page reads.
 */

private const val TIER_SOURCE = "source"
private const val TIER_GENRE = "genre"

internal fun SyncMangaRelatedTitles.Outcome.toRows(expiresAt: Long): List<HomeSourceSuggestion> {
    fun row(tier: String, keyword: String, it: Manga) =
        HomeSourceSuggestion(tier, keyword, it.source, it.url, it.title, it.thumbnailUrl, expiresAt)
    return sourceSuggestions.flatMap { (keyword, list) -> list.map { row(TIER_SOURCE, keyword, it) } } +
        genreSuggestions.map { row(TIER_GENRE, "", it) }
}

internal fun List<HomeSourceSuggestion>.toMangaOutcome(): SyncMangaRelatedTitles.Outcome {
    fun manga(it: HomeSourceSuggestion) =
        Manga.create().copy(source = it.source, url = it.url, ogTitle = it.title, thumbnailUrl = it.coverUrl)
    return SyncMangaRelatedTitles.Outcome(
        sourceSuggestions = filter { it.tier == TIER_SOURCE }.groupBy { it.keyword }
            .map { (keyword, rows) -> keyword to rows.map(::manga) },
        genreSuggestions = filter { it.tier == TIER_GENRE }.map(::manga),
    )
}

internal fun SyncAnimeRelatedTitles.Outcome.toRows(expiresAt: Long): List<HomeSourceSuggestion> {
    fun row(tier: String, keyword: String, it: Anime) =
        HomeSourceSuggestion(tier, keyword, it.source, it.url, it.title, it.thumbnailUrl, expiresAt)
    return sourceSuggestions.flatMap { (keyword, list) -> list.map { row(TIER_SOURCE, keyword, it) } } +
        genreSuggestions.map { row(TIER_GENRE, "", it) }
}

internal fun List<HomeSourceSuggestion>.toAnimeOutcome(): SyncAnimeRelatedTitles.Outcome {
    fun anime(it: HomeSourceSuggestion) =
        Anime.create().copy(source = it.source, url = it.url, ogTitle = it.title, thumbnailUrl = it.coverUrl)
    return SyncAnimeRelatedTitles.Outcome(
        sourceSuggestions = filter { it.tier == TIER_SOURCE }.groupBy { it.keyword }
            .map { (keyword, rows) -> keyword to rows.map(::anime) },
        genreSuggestions = filter { it.tier == TIER_GENRE }.map(::anime),
    )
}
