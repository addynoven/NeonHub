package eu.kanade.tachiyomi.ui.home.rows

import dev.zacsweers.metro.Inject
import eu.kanade.domain.related.RelatedProviderSetup
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.data.related.AnilistRelatedProvider
import eu.kanade.tachiyomi.data.related.JikanRelatedProvider
import eu.kanade.tachiyomi.data.related.KitsuRelatedProvider
import eu.kanade.tachiyomi.data.related.MangaUpdatesRelatedProvider
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import kotlinx.coroutines.delay
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.home.ForYouCandidate
import tachiyomi.domain.home.ForYouCard
import tachiyomi.domain.home.ForYouFetcher
import tachiyomi.domain.home.ForYouKind
import tachiyomi.domain.home.HomeIndex
import tachiyomi.domain.home.HomeTitle
import tachiyomi.domain.related.model.RelatedEntryType
import tachiyomi.domain.related.model.RelatedQuery
import tachiyomi.domain.related.model.RelatedWant
import tachiyomi.domain.related.repository.AnimeRelatedTitlesRepository
import tachiyomi.domain.related.repository.MangaRelatedTitlesRepository
import tachiyomi.domain.related.service.RelatedProvider
import tachiyomi.domain.related.service.RelatedTitlesOrchestrator
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

/**
 * Gets the covers of a "For you" row: people and genres from the extension, through the source gate, and similar
 * titles from what entry pages saved, asking the related titles services first for a title never opened.
 */
@Inject
class ForYouCatalog(
    private val sources: HomeSources,
    private val loader: HomeLoader,
    private val store: HomeStore,
    private val related: ForYouRelated,
) : ForYouFetcher {

    /** Every stored title, as of the last build. */
    @Volatile
    var titles: List<HomeTitle> = emptyList()

    override suspend fun isFree(candidate: ForYouCandidate): Boolean =
        candidate.kind == ForYouKind.BECAUSE && related.isSaved(candidate.seed!!)

    override suspend fun fetch(candidate: ForYouCandidate): List<ForYouCard>? {
        val seed = candidate.seed
        if (seed != null) {
            related.fetch(seed)
            return loader.similar(seed, HomeIndex(titles))
        }
        val source = sources.get(candidate.source) ?: return null
        val found = if (candidate.kind == ForYouKind.GENRE) {
            sources.byGenres(source, candidate.names) ?: return null
        } else {
            sources.searchPerson(source, candidate.names.first(), store.titles())
        }
        return found.map {
            ForYouCard(
                title = it.item.title,
                isAnime = candidate.isAnime,
                coverUrl = it.item.coverUrl,
                source = source.id,
                url = it.item.url,
                genres = it.genres,
            )
        }
    }
}

/** The related titles of a title whose page was never opened, saved where the page would save them. */
@Inject
class ForYouRelated(
    private val mangaRepository: MangaRelatedTitlesRepository,
    private val animeRepository: AnimeRelatedTitlesRepository,
    private val getMangaTracks: GetMangaTracks,
    private val getAnimeTracks: GetAnimeTracks,
    private val sourcePreferences: SourcePreferences,
    private val uiPreferences: UiPreferences,
    private val anilist: AnilistRelatedProvider,
    private val jikan: JikanRelatedProvider,
    private val kitsu: KitsuRelatedProvider,
    private val mangaUpdates: MangaUpdatesRelatedProvider,
) {

    /** Whether [fetch] would send nothing. */
    suspend fun isSaved(seed: HomeTitle): Boolean {
        if (seed.hasRelated || !sourcePreferences.sourceRecommendations.get()) return true
        val expiresAt = repository(seed).getExpiresAt(seed.id) ?: return false
        return System.currentTimeMillis() < expiresAt
    }

    /** Throws when no service answered. */
    suspend fun fetch(seed: HomeTitle) {
        if (isSaved(seed)) return
        val providers = providers(seed.isAnime)
        if (providers.isEmpty()) return
        val asked = uiPreferences.homeForYouSeedKey(seed.isAnime, seed.id)
        uiPreferences.homeForYouFetched.set(uiPreferences.homeForYouFetched.get() + asked)
        val repository = repository(seed)
        val tracks = if (seed.isAnime) {
            getAnimeTracks.await(seed.id).map { it.trackerId to it.remoteId }
        } else {
            getMangaTracks.await(seed.id).map { it.trackerId to it.remoteId }
        }
        val query = RelatedQuery(
            entryId = seed.id,
            type = when {
                seed.isAnime -> RelatedEntryType.ANIME
                LnReaderNovelSource.isLnReaderId(seed.source) -> RelatedEntryType.NOVEL
                else -> RelatedEntryType.MANGA
            },
            title = seed.title,
            trackerIds = RelatedProviderSetup.trackerIds(tracks),
            coverUrl = seed.coverUrl,
        )
        // The same sections as the entry page, so that what it finds cached is complete
        val sections = RelatedWant(order = sourcePreferences.sourceRelations.get(), recommendations = true)
        RelatedTitlesOrchestrator<Unit>(providers, repository, RelatedProviderSetup.breaker).run(
            RelatedTitlesOrchestrator.Request(
                query = query,
                now = System.currentTimeMillis(),
                sections = sections,
                extensionHasOrder = false,
                extensionRecommendations = { emptyList() },
                keywordSearch = null,
            ),
        )
        delay(PAUSE)
        if (repository.getExpiresAt(seed.id) == null) throw IOException("No related titles service answered")
    }

    private fun repository(seed: HomeTitle) = if (seed.isAnime) animeRepository else mangaRepository

    private fun providers(isAnime: Boolean): List<RelatedProvider> = buildList {
        if (sourcePreferences.relatedUseAnilist.get()) add(anilist)
        if (sourcePreferences.relatedUseJikan.get()) add(jikan)
        if (sourcePreferences.relatedUseKitsu.get()) add(kitsu)
        if (!isAnime && sourcePreferences.relatedUseMangaUpdates.get()) add(mangaUpdates)
    }

    private companion object {
        /** The services limit requests. */
        val PAUSE = 300.milliseconds
    }
}
