// The tracker rule follows Neko's ShouldUpdateMangaUseCase (Apache-2.0), made stricter: see [isFinishedOnTracker].
package tachiyomi.domain.library.service

import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_TRACKER_COMPLETED
import tachiyomi.domain.track.anime.model.AnimeTrack
import tachiyomi.domain.track.manga.model.MangaTrack

/** Whether a tracker's status number means "Completed". The numbers differ per tracker, the app knows them. */
fun interface TrackerCompletion {
    fun isCompleted(trackerId: Long, status: Long): Boolean
}

/** The anime that at least one of their trackers calls completed. */
fun TrackerCompletion.completedAnimeIds(tracks: List<AnimeTrack>): Set<Long> =
    tracks.filter { isCompleted(it.trackerId, it.status) }.mapTo(HashSet()) { it.animeId }

/** The manga that at least one of their trackers calls completed. */
fun TrackerCompletion.completedMangaIds(tracks: List<MangaTrack>): Set<Long> =
    tracks.filter { isCompleted(it.trackerId, it.status) }.mapTo(HashSet()) { it.mangaId }

/**
 * Whether the library update leaves an entry out because it's done: a tracker says completed AND everything in the
 * app is seen or read, so an episode or chapter the user hasn't had yet is never hidden. An entry with nothing in
 * it doesn't count as all seen.
 */
fun isFinishedOnTracker(
    restrictions: Set<String>,
    completedOnTracker: Boolean,
    unviewedCount: Long,
    totalCount: Long,
): Boolean = ENTRY_TRACKER_COMPLETED in restrictions && completedOnTracker && totalCount > 0L && unviewedCount == 0L
