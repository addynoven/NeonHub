package tachiyomi.domain.home

/**
 * One chapter or episode of the reading or watching history.
 *
 * @property entryId the manga or anime.
 * @property itemId the chapter or episode.
 * @property finished whether it is read or seen to the end.
 */
data class HistoryItem(
    val isAnime: Boolean,
    val entryId: Long,
    val itemId: Long,
    val readAt: Long,
    val finished: Boolean,
)

/** What the banner opens: [history] is the title's last history, [itemId] what to resume or start. */
data class ContinueTarget(val history: HistoryItem, val itemId: Long, val isNext: Boolean)

object ContinueChoice {

    /** How many titles are looked at for something left to read before the banner gives up. */
    private const val MAX_TITLES = 20

    /**
     * The last thing read or watched. An unfinished chapter or episode is resumed; a finished one gives the next of
     * the same title, and a title with nothing left gives way to the one before it.
     *
     * @param nextAfter the chapter or episode after a finished one, `null` when there is none.
     */
    suspend fun choose(history: List<HistoryItem>, nextAfter: suspend (HistoryItem) -> Long?): ContinueTarget? {
        val latestPerTitle = history
            .sortedByDescending { it.readAt }
            .distinctBy { it.isAnime to it.entryId }
            .take(MAX_TITLES)
        for (item in latestPerTitle) {
            if (!item.finished) return ContinueTarget(item, item.itemId, isNext = false)
            val next = nextAfter(item)
            if (next != null) return ContinueTarget(item, next, isNext = true)
        }
        return null
    }

    /** Minutes left of an episode, rounded up; `null` when there is no real progress to show. */
    fun minutesLeft(secondMillis: Long, totalMillis: Long): Long? {
        if (secondMillis <= 0 || totalMillis <= secondMillis) return null
        return (totalMillis - secondMillis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE
    }

    private const val MILLIS_PER_MINUTE = 60_000L
}
