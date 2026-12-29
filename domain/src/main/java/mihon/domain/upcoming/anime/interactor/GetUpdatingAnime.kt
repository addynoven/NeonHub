package mihon.domain.upcoming.anime.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.animesource.model.AnimeUpdateStrategy
import eu.kanade.tachiyomi.animesource.model.SAnime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import mihon.domain.upcoming.UpdatingCandidate
import mihon.domain.upcoming.anime.model.UpcomingAnime
import mihon.domain.upcoming.updatingEntryIds
import tachiyomi.domain.entries.anime.interactor.GetLibraryAnime
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.TrackerCompletion
import tachiyomi.domain.library.service.completedAnimeIds
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import kotlin.time.Clock
import kotlin.time.Instant

// KMK -->

/** Komikku's "To be updated": the library anime the next library update will check, by their next update. */
@Inject
class GetUpdatingAnime(
    private val getLibraryAnime: GetLibraryAnime,
    private val libraryPreferences: LibraryPreferences,
    private val getTracks: GetAnimeTracks,
    private val trackerCompletion: TrackerCompletion,
) {

    suspend fun await(): List<UpcomingAnime> {
        val timeZone = TimeZone.currentSystemDefault()
        val todayStart = Clock.System.todayIn(timeZone).atStartOfDayIn(timeZone).toEpochMilliseconds()
        val library = getLibraryAnime.await()
        val completed = trackerCompletion.completedAnimeIds(getTracks.await())
        val ids = updatingEntryIds(
            candidates = library.map {
                UpdatingCandidate(
                    entryId = it.anime.id,
                    categoryId = it.category,
                    alwaysUpdate = it.anime.updateStrategy == AnimeUpdateStrategy.ALWAYS_UPDATE,
                    completed = it.anime.status.toInt() == SAnime.COMPLETED,
                    unviewedCount = it.unseenCount,
                    totalCount = it.totalCount,
                    started = it.hasStarted,
                    nextUpdate = it.anime.nextUpdate,
                    completedOnTracker = it.anime.id in completed,
                )
            },
            includedCategories = libraryPreferences.animeUpdateCategories.get().map { it.toLong() }.toSet(),
            excludedCategories = libraryPreferences.animeUpdateCategoriesExclude.get().map { it.toLong() }.toSet(),
            restrictions = libraryPreferences.autoUpdateMangaRestrictions.get(),
            todayStart = todayStart,
        )
        return library
            .map { it.anime }
            .distinctBy { it.id }
            .filter { it.id in ids && it.nextUpdate > 0L }
            .sortedWith(compareBy({ it.nextUpdate }, { it.title }))
            .map {
                val date = Instant.fromEpochMilliseconds(it.nextUpdate).toLocalDateTime(timeZone).date
                UpcomingAnime(it, date, episodeNumber = null)
            }
    }
}
// KMK <--
