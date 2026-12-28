package eu.kanade.domain.entries.anime.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.anime.interactor.AddAnimeTracks
import eu.kanade.domain.track.auto.AutoTrackQueue
import eu.kanade.tachiyomi.animesource.model.FetchType
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.toAnimeUpdate
import tachiyomi.domain.items.episode.interactor.SetAnimeDefaultEpisodeFlags
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import java.time.Instant

/**
 * Puts an anime in the library: categories, default episode flags, enhanced trackers, the favorite flag, and then
 * the details and episode (or season) list from the source so the entry is not empty until the next library
 * update. Browse and bulk add both go through here.
 */
@Inject
class AddAnimeToLibrary(
    private val sourceManager: AnimeSourceManager,
    private val setAnimeCategories: SetAnimeCategories,
    private val setAnimeDefaultEpisodeFlags: SetAnimeDefaultEpisodeFlags,
    private val addTracks: AddAnimeTracks,
    private val updateAnime: UpdateAnime,
    private val getAnime: GetAnime,
    private val libraryPreferences: LibraryPreferences,
    private val updateAnimeFromRemote: UpdateAnimeFromRemote,
    private val autoTrackQueue: AutoTrackQueue,
) {

    /** @param categoryIds the categories to put it in, or null to leave them as they are. */
    suspend fun await(anime: Anime, categoryIds: List<Long>? = null) {
        if (categoryIds != null) {
            setAnimeCategories.await(anime.id, categoryIds.filter { it != 0L })
        }
        setAnimeDefaultEpisodeFlags.await(anime)
        addTracks.bindEnhancedTrackers(anime, sourceManager.getOrStub(anime.source))
        val added = anime.copy(favorite = true, dateAdded = Instant.now().toEpochMilli())
        updateAnime.await(added.toAnimeUpdate())
        autoTrackQueue.anime(anime.id)
        fetchFromSource(added)
    }

    /** A failing source must not undo the add, so errors are logged and the entry stays in the library. */
    private suspend fun fetchFromSource(anime: Anime) {
        val source = sourceManager.getOrStub(anime.source)
        if (source is StubAnimeSource) return
        // KMK -->
        val fetchDetails = libraryPreferences.fetchMetadataOnAdd.get()
        val fetchEpisodes = libraryPreferences.fetchChaptersOnAdd.get()
        if (!fetchDetails && !fetchEpisodes) return
        // KMK <--
        try {
            val local = getAnime.await(anime.id) ?: anime
            when (local.fetchType) {
                FetchType.Episodes -> updateAnimeFromRemote.awaitEpisodesUpdate(
                    source = source,
                    anime = local,
                    fetchDetails = fetchDetails,
                    fetchEpisodes = fetchEpisodes,
                ).getOrThrow()

                FetchType.Seasons -> updateAnimeFromRemote.awaitSeasonsUpdate(
                    source = source,
                    anime = local,
                    fetchDetails = fetchDetails,
                    fetchSeasons = fetchEpisodes,
                ).getOrThrow()
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Could not fetch episodes for ${anime.title} after adding it" }
        }
    }
}
