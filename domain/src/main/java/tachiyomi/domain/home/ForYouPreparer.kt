package tachiyomi.domain.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where prepared rows are kept. */
interface ForYouCache {
    suspend fun rows(): List<ForYouSaved>
    suspend fun save(rows: List<ForYouSaved>)
}

/** Where the covers of a row come from. */
interface ForYouFetcher {

    /** Whether the row can be made without sending anything. */
    suspend fun isFree(candidate: ForYouCandidate): Boolean

    /** The covers, `null` when this extension cannot make the search. Throws when the request fails. */
    suspend fun fetch(candidate: ForYouCandidate): List<ForYouCard>?
}

/**
 * Prepares rows ahead of the user. One per screen: the requests of a visit and the extensions that failed in it are
 * counted here. Cancel it to stop; nothing runs on its own.
 */
class ForYouPreparer(
    private val cache: ForYouCache,
    private val fetcher: ForYouFetcher,
    private val isOnline: () -> Boolean,
    private val now: () -> Long,
    /** The "For you" switch: off means nothing is sent. */
    private val isEnabled: () -> Boolean = { true },
) {

    private val mutex = Mutex()
    private var requests = 0
    private val failed = HashSet<String>()

    fun newVisit() {
        requests = 0
        failed.clear()
    }

    private class Job(val candidate: ForYouCandidate, val old: ForYouSaved?, val free: Boolean)

    /** Requests that must wait for each other: one extension, or the recommendation services. */
    private val ForYouCandidate.lane: String
        get() = if (kind == ForYouKind.BECAUSE) "services" else "$isAnime $source"

    /**
     * Prepares until [ForYouLimits.AHEAD] finished rows wait below the last one seen, then replaces old rows that are
     * not on screen.
     *
     * @param lastSeen the index, among the shown rows, of the furthest one the user has seen; -1 for none.
     * @param shown the keys of the rows that would be shown of these.
     */
    suspend fun prepare(
        candidates: List<ForYouCandidate>,
        hidden: Set<String>,
        seed: Long,
        lastSeen: () -> Int,
        onScreen: () -> Set<String>,
        shown: suspend (List<ForYouSaved>) -> List<String>,
    ) = mutex.withLock {
        val byKey = candidates.associateBy { it.key }
        while (isEnabled()) {
            val saved = cache.rows()
            val batch = nextBatch(candidates, byKey, hidden, seed, saved, lastSeen(), onScreen(), shown)
            if (batch.isEmpty()) break
            if (!run(batch, saved, onScreen)) break
        }
    }

    private suspend fun nextBatch(
        candidates: List<ForYouCandidate>,
        byKey: Map<String, ForYouCandidate>,
        hidden: Set<String>,
        seed: Long,
        saved: List<ForYouSaved>,
        lastSeen: Int,
        onScreen: Set<String>,
        shown: suspend (List<ForYouSaved>) -> List<String>,
    ): List<Job> {
        val time = now()
        val cached = saved.associateBy { it.key }
        val allowed = ForYouLimits.VISIT_REQUESTS + ForYouLimits.REQUESTS_PER_ROW_SEEN * (lastSeen + 1)
        val online = isOnline()
        val missing = ForYouLimits.AHEAD - (shown(saved).size - (lastSeen + 1))

        var pending = emptyList<ForYouCandidate>()
        if (missing > 0) {
            val waiting = candidates.filter { candidate ->
                val row = cached[candidate.key]
                candidate.key !in hidden && (row == null || (row.position == null && time >= row.retryAt))
            }
            val placed = saved.filter { it.position != null }.sortedBy { it.position }.mapNotNull { byKey[it.key] }
            pending = ForYouMix.order(waiting, seed, placed)
        }
        val batch = pick(pending.map { it to null }, minOf(missing, ForYouLimits.MAX_AT_ONCE), allowed, online)
        if (batch.isNotEmpty()) return batch

        val old = saved
            .filter { it.position != null && time - it.preparedAt >= ForYouLimits.MAX_AGE && time >= it.retryAt }
            .filter { it.key !in onScreen && it.key !in hidden }
            .sortedBy { it.position }
            .mapNotNull { row -> byKey[row.key]?.takeIf { it.kind != ForYouKind.HALFWAY }?.let { it to row } }
        return pick(old, ForYouLimits.MAX_AT_ONCE, allowed, online)
    }

    /** The first of [from] that can go together: each of its own lane, and of another kind when there is one. */
    private suspend fun pick(
        from: List<Pair<ForYouCandidate, ForYouSaved?>>,
        count: Int,
        allowed: Int,
        online: Boolean,
    ): List<Job> {
        val batch = mutableListOf<Job>()
        var asking = 0
        val usable = from.filter { it.first.lane !in failed }
        for ((candidate, old) in usable) {
            if (batch.size >= count) break
            if (batch.any { it.candidate.lane == candidate.lane }) continue
            val previous = batch.lastOrNull()?.candidate?.kind
            if (candidate.kind == previous && usable.any { it.first.kind != previous }) continue
            val free = candidate.kind == ForYouKind.HALFWAY || fetcher.isFree(candidate)
            if (!free && (!online || requests + asking >= allowed)) continue
            if (!free) asking++
            batch += Job(candidate, old, free)
        }
        return batch
    }

    /** @return `false` to stop, when the internet went away. */
    private suspend fun run(batch: List<Job>, saved: List<ForYouSaved>, onScreen: () -> Set<String>): Boolean {
        requests += batch.count { !it.free }
        val results = coroutineScope {
            batch.map { job ->
                async {
                    try {
                        Result.success(
                            if (job.candidate.kind == ForYouKind.HALFWAY) {
                                emptyList()
                            } else {
                                fetcher.fetch(job.candidate)
                            },
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        Result.failure(e)
                    }
                }
            }.awaitAll()
        }

        var next = saved.mapNotNull { it.position }.maxOrNull()?.plus(1) ?: 0
        val changed = mutableListOf<ForYouSaved>()
        var online = true
        batch.zip(results).forEach { (job, result) ->
            val key = job.candidate.key
            val time = now()
            result.fold(
                onSuccess = { found ->
                    val cards = found.orEmpty().take(ForYouLimits.MAX_CARDS)
                    val enough = job.candidate.kind == ForYouKind.HALFWAY || cards.size >= ForYouLimits.MIN_CARDS
                    changed += when {
                        // It came into view meanwhile: replaced another time
                        job.old != null && key in onScreen() -> return@fold

                        job.old != null && enough -> job.old.copy(preparedAt = time, retryAt = 0, cards = cards)

                        // Nothing new: the old one stays for another while
                        job.old != null -> job.old.copy(preparedAt = time)

                        enough -> ForYouSaved(key, next++, time, cards = cards)

                        else -> ForYouSaved(key, null, time, retryAt = time + ForYouLimits.EMPTY_RETRY)
                    }
                },
                onFailure = {
                    // No internet says nothing about the candidate or the extension
                    if (!isOnline()) {
                        online = false
                    } else {
                        failed += job.candidate.lane
                        val retryAt = time + ForYouLimits.FAILED_RETRY
                        changed += job.old?.copy(retryAt = retryAt) ?: ForYouSaved(key, null, time, retryAt)
                    }
                },
            )
        }
        if (changed.isNotEmpty()) cache.save(changed)
        return online
    }

    /** A new order for the rows that are ready. Nothing is asked for again. */
    suspend fun reorder(candidates: List<ForYouCandidate>, seed: Long) = mutex.withLock {
        newVisit()
        val ready = cache.rows().filter { it.position != null }.associateBy { it.key }
        val ordered = ForYouMix.order(candidates.filter { it.key in ready }, seed)
        val gone = ready.keys - ordered.mapTo(HashSet()) { it.key }
        cache.save(
            (
                ordered.map {
                    it.key
                } + gone
                ).mapIndexed { index, key -> ready.getValue(key).copy(position = index.toLong()) },
        )
    }
}
