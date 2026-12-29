package tachiyomi.domain.home

/**
 * One chapter or episode of the reading or watching history.
 *
 * @property entryId the manga or anime.
 * @property itemId the chapter or episode.
 * @property finished whether it is read or seen to the end, and not left partway when done again.
 */
data class HistoryItem(
    val isAnime: Boolean,
    val entryId: Long,
    val itemId: Long,
    val readAt: Long,
    val finished: Boolean,
)

/** What the banner shows: [history] is the last one, [itemId] what a tap resumes or starts. */
data class ContinueTarget(
    val history: HistoryItem,
    val itemId: Long,
    val isNext: Boolean,
    /** Read or seen to the end with nothing after it: a tap opens the title's page. */
    val isFinished: Boolean = false,
)

object ContinueChoice {

    /**
     * The last thing read or watched, whatever its state; an older title never takes its place. An unfinished chapter
     * or episode is resumed, a finished one gives the next of the same title, and with no next it stays as finished.
     *
     * @param nextAfter the chapter or episode after a finished one, `null` when there is none.
     */
    suspend fun choose(history: List<HistoryItem>, nextAfter: suspend (HistoryItem) -> Long?): ContinueTarget? {
        val last = history.maxByOrNull { it.readAt } ?: return null
        if (!last.finished) return ContinueTarget(last, last.itemId, isNext = false)
        val next = nextAfter(last)
        return ContinueTarget(last, next ?: last.itemId, isNext = next != null, isFinished = next == null)
    }

    /**
     * Whether a seen episode was watched again and left partway: the position is past the start and short of
     * [seenFraction], the point at which the player marks an episode seen.
     */
    fun leftPartway(secondMillis: Long, totalMillis: Long, seenFraction: Float): Boolean =
        secondMillis > 0 && totalMillis > 0 && secondMillis < totalMillis * seenFraction

    /** Minutes left of an episode, rounded up; `null` when there is no real progress to show. */
    fun minutesLeft(secondMillis: Long, totalMillis: Long): Long? {
        if (secondMillis <= 0 || totalMillis <= secondMillis) return null
        return (totalMillis - secondMillis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE
    }

    private const val MILLIS_PER_MINUTE = 60_000L
}
