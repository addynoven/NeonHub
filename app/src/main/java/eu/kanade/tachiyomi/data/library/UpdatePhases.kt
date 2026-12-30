package eu.kanade.tachiyomi.data.library

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

/**
 * Whether a count has nothing left to count. Work that still runs then shows as a moving bar with a
 * short text: a bar never stands at 100%.
 */
fun isCountFinished(done: Int, total: Int): Boolean = total > 0 && done >= total

/** What a library update is busy with. */
enum class LibraryUpdatePhase {
    /** Checking titles for new episodes or chapters. */
    CHECKING,

    /** Every title is checked; loading the details of titles that never had them. */
    DETAILS,

    /** Nothing left to count. */
    FINISHING,
}

/**
 * The two phases of a library update. Sources run [parallelSources] at a time, each one checking its
 * titles and then loading the details it lacks, so one source can load details while another still
 * checks.
 *
 * @param report called once every check is done, then after each loaded entry, with the count of the
 * details. Never called while checks are left: the checking bar stays until then.
 * @param onChecked announces what the checks found, as soon as the last one is done and without
 * waiting for the details. Runs once, and to its end even if the update is cancelled meanwhile.
 */
suspend fun <S, C, D> runUpdatePhases(
    checks: Map<S, List<C>>,
    details: Map<S, List<D>>,
    parallelSources: Int,
    check: suspend (C) -> Unit,
    loadDetails: suspend (D) -> Unit,
    report: (phase: LibraryUpdatePhase, done: Int, total: Int) -> Unit,
    onChecked: suspend () -> Unit,
) = coroutineScope {
    val total = details.values.sumOf { it.size }
    val lock = Any()
    var done = 0
    var checked = false

    // Always called inside the lock, so an older count is never reported last
    fun reportDetails() {
        val phase = if (done < total) LibraryUpdatePhase.DETAILS else LibraryUpdatePhase.FINISHING
        report(phase, done, total)
    }

    suspend fun allChecked() {
        synchronized(lock) {
            checked = true
            reportDetails()
        }
        withContext(NonCancellable) { onChecked() }
    }

    val sourcesLeft = AtomicInteger(checks.count { it.value.isNotEmpty() })
    if (sourcesLeft.get() == 0) allChecked()

    val semaphore = Semaphore(parallelSources)
    (checks.keys + details.keys)
        .sortedByDescending { checks[it]?.size ?: 0 }
        .map { source ->
            async {
                semaphore.withPermit {
                    val toCheck = checks[source].orEmpty()
                    toCheck.forEach {
                        ensureActive()
                        check(it)
                    }
                    if (toCheck.isNotEmpty() && sourcesLeft.decrementAndGet() == 0) allChecked()

                    details[source].orEmpty().forEach {
                        ensureActive()
                        loadDetails(it)
                        synchronized(lock) {
                            done++
                            if (checked) reportDetails()
                        }
                    }
                }
            }
        }
        .awaitAll()
}
