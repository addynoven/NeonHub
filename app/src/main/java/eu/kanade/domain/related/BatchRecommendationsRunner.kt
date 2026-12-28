package eu.kanade.domain.related

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.related.AnilistRelatedProvider
import eu.kanade.tachiyomi.data.related.JikanRelatedProvider
import eu.kanade.tachiyomi.data.related.KitsuRelatedProvider
import eu.kanade.tachiyomi.data.related.MangaUpdatesRelatedProvider
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.GetLibraryAnime
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.related.model.RelatedEntryType
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedQuery
import tachiyomi.domain.related.model.RelatedWant
import tachiyomi.domain.related.repository.AnimeRelatedTitlesRepository
import tachiyomi.domain.related.repository.MangaRelatedTitlesRepository
import tachiyomi.domain.related.service.BatchRecommendations
import tachiyomi.domain.related.service.RankedRecommendation
import tachiyomi.domain.related.service.RelatedProvider
import tachiyomi.domain.related.service.RelatedProviderChain
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds

/**
 * Asks the recommendation providers (AniList, Jikan, Kitsu, MangaUpdates; whichever the user left on) about each of
 * the chosen entries, one after the other with a pause between them, and merges the answers: a title recommended for
 * several of the entries ranks higher. Adapted from Anikku's RecommendationSearchHelper. The providers need no key.
 * The chosen entries can be anime, manga or novels; they are all of one kind.
 */
@Inject
class BatchRecommendationsRunner(
    private val getManga: GetManga,
    private val getAnime: GetAnime,
    private val getMangaTracks: GetMangaTracks,
    private val getAnimeTracks: GetAnimeTracks,
    private val getLibraryManga: GetLibraryManga,
    private val getLibraryAnime: GetLibraryAnime,
    private val mangaRepository: MangaRelatedTitlesRepository,
    private val animeRepository: AnimeRelatedTitlesRepository,
    private val sourcePreferences: SourcePreferences,
    private val anilist: AnilistRelatedProvider,
    private val jikan: JikanRelatedProvider,
    private val kitsu: KitsuRelatedProvider,
    private val mangaUpdates: MangaUpdatesRelatedProvider,
) {

    sealed interface Progress {
        data class Running(val current: Int, val total: Int, val title: String) : Progress
        data class Done(val results: List<RankedRecommendation>) : Progress
    }

    /** @param onProgress called before each entry and once with the final list. */
    suspend fun run(anime: Boolean, ids: List<Long>, hideLibrary: Boolean, onProgress: (Progress) -> Unit) {
        val providers = providers(anime)
        val titles = mutableListOf<String>()
        val perEntry = mutableListOf<List<RelatedMedia>>()
        ids.forEachIndexed { index, id ->
            val query = query(anime, id) ?: return@forEachIndexed
            titles += query.allTitles
            onProgress(Progress.Running(index + 1, ids.size, query.title))
            try {
                val store = if (anime) animeRepository else mangaRepository
                val found = RelatedProviderChain(providers, store, RelatedProviderSetup.breaker)
                    .fetch(query, Instant.now().toEpochMilli(), RelatedWant(order = false, recommendations = true))
                perEntry.add(found?.recommendations.orEmpty())
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logcat(LogPriority.WARN, e) { "Batch recommendations failed for ${query.title}" }
            }
            // The services limit requests: slow down as more entries are asked about.
            delay((PAUSE + index * PAUSE_STEP).milliseconds)
        }
        val hidden = if (hideLibrary) {
            titles + if (anime) {
                getLibraryAnime.await().map { it.anime.title }
            } else {
                getLibraryManga.await().map { it.manga.title }
            }
        } else {
            titles
        }
        onProgress(Progress.Done(BatchRecommendations.rank(perEntry, hidden)))
    }

    private suspend fun query(anime: Boolean, id: Long): RelatedQuery? {
        return if (anime) {
            val entry = getAnime.await(id) ?: return null
            RelatedQuery(
                entryId = entry.id,
                type = RelatedEntryType.ANIME,
                title = entry.title,
                trackerIds = RelatedProviderSetup.trackerIds(
                    getAnimeTracks.await(id).map {
                        it.trackerId to it.remoteId
                    },
                ),
                coverUrl = entry.thumbnailUrl,
            )
        } else {
            val entry = getManga.await(id) ?: return null
            RelatedQuery(
                entryId = entry.id,
                type = if (LnReaderNovelSource.isLnReaderId(
                        entry.source,
                    )
                ) {
                    RelatedEntryType.NOVEL
                } else {
                    RelatedEntryType.MANGA
                },
                title = entry.title,
                trackerIds = RelatedProviderSetup.trackerIds(
                    getMangaTracks.await(id).map {
                        it.trackerId to it.remoteId
                    },
                ),
                coverUrl = entry.thumbnailUrl,
            )
        }
    }

    private fun providers(anime: Boolean): List<RelatedProvider> = buildList {
        if (sourcePreferences.relatedUseAnilist.get()) add(anilist)
        if (sourcePreferences.relatedUseJikan.get()) add(jikan)
        if (sourcePreferences.relatedUseKitsu.get()) add(kitsu)
        if (!anime && sourcePreferences.relatedUseMangaUpdates.get()) add(mangaUpdates)
    }

    private companion object {
        const val PAUSE = 300L
        const val PAUSE_STEP = 20L
    }
}
