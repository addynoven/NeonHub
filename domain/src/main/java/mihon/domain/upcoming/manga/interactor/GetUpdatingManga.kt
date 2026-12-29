package mihon.domain.upcoming.manga.interactor

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import mihon.domain.upcoming.UpdatingCandidate
import mihon.domain.upcoming.manga.model.UpcomingManga
import mihon.domain.upcoming.updatingEntryIds
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.TrackerCompletion
import tachiyomi.domain.library.service.completedMangaIds
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import kotlin.time.Clock
import kotlin.time.Instant

// KMK -->

/** Komikku's "To be updated": the library manga the next library update will check, by their next update. */
@Inject
class GetUpdatingManga(
    private val getLibraryManga: GetLibraryManga,
    private val libraryPreferences: LibraryPreferences,
    private val getTracks: GetMangaTracks,
    private val trackerCompletion: TrackerCompletion,
) {

    suspend fun await(): List<UpcomingManga> {
        val timeZone = TimeZone.currentSystemDefault()
        val todayStart = Clock.System.todayIn(timeZone).atStartOfDayIn(timeZone).toEpochMilliseconds()
        val library = getLibraryManga.await()
        val completed = trackerCompletion.completedMangaIds(getTracks.await())
        val ids = updatingEntryIds(
            candidates = library.map {
                UpdatingCandidate(
                    entryId = it.manga.id,
                    categoryId = it.category,
                    alwaysUpdate = it.manga.updateStrategy == UpdateStrategy.ALWAYS_UPDATE,
                    completed = it.manga.status.toInt() == SManga.COMPLETED,
                    unviewedCount = it.unreadCount,
                    totalCount = it.totalChapters,
                    started = it.hasStarted,
                    nextUpdate = it.manga.nextUpdate,
                    completedOnTracker = it.manga.id in completed,
                )
            },
            includedCategories = libraryPreferences.updateCategories.get().map { it.toLong() }.toSet(),
            excludedCategories = libraryPreferences.updateCategoriesExclude.get().map { it.toLong() }.toSet(),
            restrictions = libraryPreferences.autoUpdateMangaRestrictions.get(),
            todayStart = todayStart,
        )
        return library
            .map { it.manga }
            .distinctBy { it.id }
            .filter { it.id in ids && it.nextUpdate > 0L }
            .sortedWith(compareBy({ it.nextUpdate }, { it.title }))
            .map {
                val date = Instant.fromEpochMilliseconds(it.nextUpdate).toLocalDateTime(timeZone).date
                UpcomingManga(it, date, chapterNumber = null)
            }
    }
}
// KMK <--
