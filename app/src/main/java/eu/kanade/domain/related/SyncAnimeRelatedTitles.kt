package eu.kanade.domain.related

import dev.zacsweers.metro.Inject
import eu.kanade.domain.entries.anime.interactor.SyncRelatedAnimeWithSource
import eu.kanade.domain.entries.anime.model.toDomainAnime
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.domain.source.anime.interactor.GetAnimeIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.data.related.AnilistRelatedProvider
import eu.kanade.tachiyomi.data.related.JikanRelatedProvider
import eu.kanade.tachiyomi.data.related.KitsuRelatedProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.entries.anime.interactor.GetRelatedAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.related.RelatedCachePolicy
import tachiyomi.domain.related.SimilarPlan
import tachiyomi.domain.related.model.RelatedEntryType
import tachiyomi.domain.related.model.RelatedQuery
import tachiyomi.domain.related.model.RelatedWant
import tachiyomi.domain.related.repository.AnimeRelatedTitlesRepository
import tachiyomi.domain.related.service.RelatedProvider
import tachiyomi.domain.related.service.RelatedTitlesOrchestrator
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import java.time.Instant

/**
 * Fills the "Watch order" and "Recommendations" of an anime (see [RelatedTitlesOrchestrator]): the extension's own
 * list first, then the keyword and genre searches in the same source, throttled per source by
 * [RelatedProviderSetup.sourceGate], and the providers (AniList, Jikan, Kitsu) on their own hosts in parallel. What the
 * providers said is cached in the database, what the source found in memory, both re-run on demand.
 */
@Inject
class SyncAnimeRelatedTitles(
    private val repository: AnimeRelatedTitlesRepository,
    private val getAnimeTracks: GetAnimeTracks,
    private val getRelatedAnime: GetRelatedAnime,
    private val syncRelatedAnimeWithSource: SyncRelatedAnimeWithSource,
    private val sourcePreferences: SourcePreferences,
    private val anilist: AnilistRelatedProvider,
    private val jikan: JikanRelatedProvider,
    private val kitsu: KitsuRelatedProvider,
    private val homeStore: HomeStore,
    private val getAnimeIncognitoState: GetAnimeIncognitoState,
) {

    /**
     * Source entries the extension and the keyword search found, as (keyword, entries). The keyword
     * is empty for the source website's own suggestions.
     */
    class Outcome(
        val sourceSuggestions: List<Pair<String, List<Anime>>>,
        /** What the extension's genre filter found, in the order the source listed it. */
        val genreSuggestions: List<Anime> = emptyList(),
        /** Whether the text filter searches (see [similarSearch]) are part of it. */
        val similarAsked: Boolean = false,
        /** Whether the tags were among them: an extension may still be loading its list of them. */
        val tagsAsked: Boolean = false,
        /** A search failed this time. Not saved: after a restart it is asked again. */
        val similarFailed: Boolean = false,
    )

    /** The providers in the order they are asked, the ones the user turned off left out. MangaUpdates has no anime. */
    private fun providers(): List<RelatedProvider> = buildList {
        if (sourcePreferences.relatedUseAnilist.get()) add(anilist)
        if (sourcePreferences.relatedUseJikan.get()) add(jikan)
        if (sourcePreferences.relatedUseKitsu.get()) add(kitsu)
    }

    suspend fun await(anime: Anime, source: AnimeSource, forceRefresh: Boolean = false): Outcome {
        val sections = RelatedWant(
            order = sourcePreferences.sourceRelations.get(),
            recommendations = sourcePreferences.sourceRecommendations.get(),
        )
        if (!sections.any) return Outcome(emptyList())

        // Tier 1, the extension's typed relations. Cached by their own sync (a week).
        try {
            syncRelatedAnimeWithSource.await(anime, forceRefresh)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "Failed to fetch related anime from the source" }
        }
        val groups = getRelatedAnime.subscribe(anime.id).first()
        val typedRecommendations = groups.flatMap { group ->
            group.anime - group.orderEntries(listOf(anime.title, anime.ogTitle)).toSet()
        }

        val catalogue = source.takeIf { it !is StubAnimeSource } as? AnimeCatalogueSource
        val plan = similarPlan(catalogue, anime)
        var similarAsked = false
        var similarFailed = false
        val asksTags = plan.any { it.asksTags }
        // What the source searches found before: kept when they are asked again and the website gives nothing.
        val previous = RelatedProviderSetup.animeSuggestions.get(anime.id) ?: saved(anime.id)
        // Sent again only on a refresh, or for the text filter searches that are still missing.
        val cached = previous?.takeIf { !forceRefresh && it.isUpToDate(plan) }
        // The tiers run side by side, so they add to these at the same time.
        val sourceSuggestions = java.util.Collections.synchronizedList(mutableListOf<Pair<String, List<Anime>>>())
        val genreSuggestions = java.util.Collections.synchronizedList(mutableListOf<Anime>())
        // The extension's own list goes first: the keyword and genre searches wait for it, so one source never gets
        // all of them at once.
        val extensionDone = CompletableDeferred<Unit>()

        val query = RelatedQuery(
            entryId = anime.id,
            type = RelatedEntryType.ANIME,
            title = anime.title,
            trackerIds = RelatedProviderSetup.trackerIds(
                getAnimeTracks.await(anime.id).map { it.trackerId to it.remoteId },
            ),
            coverUrl = anime.thumbnailUrl,
        )

        val request = RelatedTitlesOrchestrator.Request<Anime>(
            query = query,
            now = Instant.now().toEpochMilli(),
            forceRefresh = forceRefresh,
            sections = sections,
            // A plain "Related" list gives no order, so the providers are still asked.
            extensionHasOrder = groups.any { !it.isRecommendation && !it.isGeneric },
            extensionRecommendations = {
                try {
                    // The source website's own suggestions, not the keyword job.
                    if (cached == null && catalogue?.supportsRelatedAnimes == true && !catalogue.disableRelatedAnimes) {
                        val list = RelatedProviderSetup.sourceGate.run(catalogue.id) {
                            catalogue.fetchRelatedAnimeList(anime.toSAnime())
                        }
                        if (list.isNotEmpty()) sourceSuggestions += "" to list.map { it.toDomainAnime(catalogue.id) }
                    }
                    typedRecommendations + sourceSuggestions.flatMap { it.second }
                } finally {
                    if (plan.isNotEmpty() && sourceSuggestions.isEmpty()) {
                        sourceSuggestions += previous?.sourceSuggestions.orEmpty()
                    }
                    extensionDone.complete(Unit)
                }
            },
            keywordSearch = (
                keywordSearch(catalogue, anime, extensionDone) { sourceSuggestions += it }
                    ?: similarSearch(catalogue, plan, extensionDone) { found, complete ->
                        sourceSuggestions += found
                        similarAsked = complete
                        similarFailed = !complete
                    }
                ).takeIf { cached == null },
            genreSearch = genreSearch(catalogue, anime, extensionDone) { genreSuggestions += it }
                .takeIf { cached == null },
        )

        try {
            val result = RelatedTitlesOrchestrator<Anime>(providers(), repository, RelatedProviderSetup.breaker)
                .run(request)
            if (cached != null) return cached
            val outcome = Outcome(sourceSuggestions.toList(), genreSuggestions.toList(), similarAsked, similarAsked && asksTags, similarFailed)
            if (outcome.sourceSuggestions.isNotEmpty() || outcome.genreSuggestions.isNotEmpty()) {
                RelatedProviderSetup.animeSuggestions.put(
                    anime.id,
                    outcome,
                    RelatedCachePolicy.ttlMillis(result.titles),
                )
                // Incognito leaves nothing behind
                if (!getAnimeIncognitoState.await(anime.source)) {
                    homeStore.saveSuggestions(
                        true,
                        anime.id,
                        outcome.toRows(System.currentTimeMillis() + RelatedCachePolicy.ttlMillis(result.titles)),
                    )
                }
            }
            return outcome
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "Failed to fetch related titles" }
        }
        return cached ?: Outcome(sourceSuggestions.toList(), genreSuggestions.toList())
    }

    /** What the searches found before the app was closed, put back in memory. */
    private suspend fun saved(entryId: Long): Outcome? {
        val rows = homeStore.suggestions(true, entryId)
        val timeLeft = (rows.firstOrNull()?.expiresAt ?: return null) - System.currentTimeMillis()
        if (timeLeft <= 0) return null
        return rows.toAnimeOutcome().also { RelatedProviderSetup.animeSuggestions.put(entryId, it, timeLeft) }
    }

    /**
     * A list saved before the text filter searches existed is asked once more, and so is one without the tags once
     * the extension has them. A list whose search failed is kept while the app runs.
     */
    private fun Outcome.isUpToDate(plan: List<SimilarPlan.Request>): Boolean {
        if (plan.isEmpty()) return true
        if (!similarAsked) return similarFailed
        return tagsAsked || plan.none { it.asksTags }
    }

    /** The requests for an extension that switches the word search off, none for every other. */
    private suspend fun similarPlan(catalogue: AnimeCatalogueSource?, anime: Anime): List<SimilarPlan.Request> {
        if (catalogue == null || !sourcePreferences.relatedAnimes.get()) return emptyList()
        if (catalogue.disableRelatedAnimes || !catalogue.disableRelatedAnimesBySearch) return emptyList()
        val filters = filtersOrNull { catalogue.getFilterList().textFilters().map { it.name } }.orEmpty()
        return SimilarPlan.requests(
            filters,
            anime.artist,
            anime.author,
            anime.genre.orEmpty(),
            homeStore.tagCounts(true, catalogue.id),
            canTick = { tags ->
                filtersOrNull { GenreFilterMapper.apply(catalogue.getFilterList(), tags) > 0 } == true
            },
        )
    }

    /** The extension's own text filters, after its own list, see [SimilarPlan]. */
    private fun similarSearch(
        catalogue: AnimeCatalogueSource?,
        plan: List<SimilarPlan.Request>,
        extensionDone: Deferred<Unit>,
        onFound: (List<Pair<String, List<Anime>>>, complete: Boolean) -> Unit,
    ): (suspend () -> List<Anime>)? {
        if (catalogue == null || plan.isEmpty()) return null
        return {
            extensionDone.await()
            val (found, complete) = runSimilar(catalogue.id, plan) { request ->
                val filters = if (request is SimilarPlan.Request.Quoted) {
                    AnimeFilterList()
                } else {
                    catalogue.getFilterList().fill(request)
                }
                catalogue.getSearchAnime(1, request.query, filters).animes
            }
            // No keyword: these follow the website's own suggestions, in this order.
            val suggestions = found.map { list -> "" to list.map { it.toDomainAnime(catalogue.id) } }
            onFound(suggestions, complete)
            suggestions.flatMap { it.second }
        }
    }

    private fun keywordSearch(
        catalogue: AnimeCatalogueSource?,
        anime: Anime,
        extensionDone: Deferred<Unit>,
        onFound: (List<Pair<String, List<Anime>>>) -> Unit,
    ): (suspend () -> List<Anime>)? {
        if (catalogue == null || !sourcePreferences.relatedAnimes.get()) return null
        if (catalogue.disableRelatedAnimes || catalogue.disableRelatedAnimesBySearch) return null
        return {
            extensionDone.await()
            val found = collect(catalogue, anime) { source, sAnime, push ->
                source.getRelatedAnimeListBySearch(
                    sAnime,
                    pushResults = push,
                    maxKeywords = KEYWORD_LIMIT,
                    originalTitle = anime.ogTitle,
                    throttle = { search -> RelatedProviderSetup.sourceGate.run(source.id, search) },
                )
            }
            onFound(found)
            found.flatMap { it.second }
        }
    }

    /**
     * Tier 3: a browse of the same source filtered by the entry's genres, with the extension's own genre filter.
     * `null` (the tier is skipped) when the entry has no genres, the extension is not searchable, or turned the
     * related search off. Finding no usable genre filter, a failure or a timeout just give nothing.
     */
    private fun genreSearch(
        catalogue: AnimeCatalogueSource?,
        anime: Anime,
        extensionDone: Deferred<Unit>,
        onFound: (List<Anime>) -> Unit,
    ): (suspend () -> List<Anime>)? {
        if (catalogue == null || !sourcePreferences.relatedAnimes.get()) return null
        if (catalogue.disableRelatedAnimes || catalogue.disableRelatedAnimesBySearch) return null
        val genres = anime.genre.orEmpty()
        if (genres.isEmpty()) return null
        return {
            extensionDone.await()
            val filters = try {
                catalogue.getFilterList()
            } catch (_: LinkageError) {
                AnimeFilterList()
            } catch (_: AbstractMethodError) {
                AnimeFilterList()
            }
            if (GenreFilterMapper.apply(filters, genres) == 0) {
                emptyList()
            } else {
                val found = withTimeoutOrNull(GENRE_TIMEOUT_MS) {
                    RelatedProviderSetup.sourceGate.run(catalogue.id) {
                        catalogue.getSearchAnime(1, "", filters).animes
                    }
                }.orEmpty()
                    .take(GENRE_RESULT_CAP)
                    .map { it.toDomainAnime(catalogue.id) }
                onFound(found)
                found
            }
        }
    }

    private suspend fun collect(
        catalogue: AnimeCatalogueSource,
        anime: Anime,
        run: suspend (
            AnimeCatalogueSource,
            SAnime,
            suspend (Pair<String, List<SAnime>>, Boolean) -> Unit,
        ) -> Unit,
    ): List<Pair<String, List<Anime>>> {
        val found = mutableListOf<Pair<String, List<SAnime>>>()
        run(catalogue, anime.toSAnime()) { pair, _ -> synchronized(found) { found += pair } }
        return found.map { (keyword, list) -> keyword to list.map { it.toDomainAnime(catalogue.id) } }
    }

    private companion object {
        /** Besides the title and the original title: the longest words, so a long title is not 10 requests. */
        const val KEYWORD_LIMIT = 4
        const val GENRE_TIMEOUT_MS = 8_000L
        const val GENRE_RESULT_CAP = 20
    }
}
