package mihon.domain.upcoming

import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_HAS_UNVIEWED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_VIEWED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_OUTSIDE_RELEASE_PERIOD
import tachiyomi.domain.library.service.isFinishedOnTracker

// KMK -->

/** What Komikku's "To be updated" list needs to know about one library entry in one of its categories. */
data class UpdatingCandidate(
    val entryId: Long,
    val categoryId: Long,
    val alwaysUpdate: Boolean,
    val completed: Boolean,
    val unviewedCount: Long,
    val totalCount: Long,
    val started: Boolean,
    val nextUpdate: Long,
    val completedOnTracker: Boolean = false,
)

/**
 * The ids of the entries the library update is going to check: those in the update categories that pass the update
 * restrictions.
 *
 * @param todayStart the start of today in milliseconds.
 */
fun updatingEntryIds(
    candidates: List<UpdatingCandidate>,
    includedCategories: Set<Long>,
    excludedCategories: Set<Long>,
    restrictions: Set<String>,
    todayStart: Long,
): Set<Long> {
    val excludedIds = candidates.filter { it.categoryId in excludedCategories }.map { it.entryId }.toSet()
    return candidates
        .filter { includedCategories.isEmpty() || it.categoryId in includedCategories }
        .filterNot { it.entryId in excludedIds }
        .filter {
            when {
                !it.alwaysUpdate -> false
                ENTRY_NON_COMPLETED in restrictions && it.completed -> false
                isFinishedOnTracker(restrictions, it.completedOnTracker, it.unviewedCount, it.totalCount) -> false
                ENTRY_HAS_UNVIEWED in restrictions && it.unviewedCount != 0L -> false
                ENTRY_NON_VIEWED in restrictions && it.totalCount > 0L && !it.started -> false
                ENTRY_OUTSIDE_RELEASE_PERIOD in restrictions && it.nextUpdate < todayStart -> false
                else -> true
            }
        }
        .map { it.entryId }
        .toSet()
}
// KMK <--
