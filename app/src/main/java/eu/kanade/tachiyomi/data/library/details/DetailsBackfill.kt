package eu.kanade.tachiyomi.data.library.details

import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat

/** How many titles with missing details one library update loads. */
const val DETAILS_PER_UPDATE = 25

/**
 * Picks which titles with missing details a library update loads, and remembers the ones that failed so they queue
 * behind the rest instead of taking the same places every time.
 */
class DetailsBackfill(private val failed: Preference<String>) {

    constructor(preferenceStore: PreferenceStore, isAnime: Boolean) : this(
        preferenceStore.getString(
            Preference.appStateKey("details_failed_" + if (isAnime) "anime" else "manga"),
            "",
        ),
    )

    /** Never-failed titles first, then the failed ones, the longest ago first. */
    fun <T> pick(missing: List<T>, id: (T) -> Long): List<T> {
        val order = failedIds()
        return missing.sortedBy { order.indexOf(id(it)) }.take(DETAILS_PER_UPDATE)
    }

    /** Runs [load]. A failure is logged and remembered, not thrown: it isn't a failed update. */
    suspend fun load(id: Long, load: suspend () -> Unit) {
        try {
            load()
            remember(id, failedNow = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logcat(LogPriority.WARN, e) { "Could not load the details of entry $id" }
            remember(id, failedNow = true)
        }
    }

    private fun failedIds(): List<Long> = failed.get().split(',').mapNotNull { it.toLongOrNull() }

    // Sources are loaded in parallel
    @Synchronized
    private fun remember(id: Long, failedNow: Boolean) {
        val others = failedIds() - id
        failed.set((if (failedNow) others + id else others).joinToString(","))
    }
}
