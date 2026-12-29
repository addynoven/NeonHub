package tachiyomi.domain.home

import kotlin.random.Random

/** The order of the For you rows: the stronger first, shuffled a little, kinds and extensions taking turns. */
object ForYouMix {

    private const val RECENT_SOURCES = 2
    private const val SHUFFLE_FROM = 0.6
    private const val SHUFFLE_RANGE = 0.8

    /**
     * The same input and [seed] always give the same order.
     *
     * @param placed the rows already above these, which the first ones should not repeat.
     */
    fun order(
        candidates: List<ForYouCandidate>,
        seed: Long,
        placed: List<ForYouCandidate> = emptyList(),
    ): List<ForYouCandidate> {
        // Strengths of different kinds do not compare, so each is measured against the best of its kind
        val best = candidates.groupBy { it.kind }.mapValues { (_, list) -> list.maxOf { it.strength } }
        val pool = candidates
            .map { candidate ->
                val top = best.getValue(candidate.kind)
                val share = if (top > 0) candidate.strength / top else 1.0
                val shuffle = SHUFFLE_FROM + SHUFFLE_RANGE * Random(seed * 31 + candidate.key.hashCode()).nextDouble()
                candidate to share * shuffle
            }
            .sortedByDescending { it.second }
            .mapTo(ArrayList()) { it.first }

        val recent = ArrayDeque(placed.takeLast(RECENT_SOURCES).map { it.source })
        var kind = placed.lastOrNull()?.kind
        val ordered = ArrayList<ForYouCandidate>(pool.size)
        while (pool.isNotEmpty()) {
            var index = pool.indexOfFirst { it.kind != kind && it.source !in recent }
            if (index < 0) index = pool.indexOfFirst { it.kind != kind && it.source != recent.lastOrNull() }
            if (index < 0) index = pool.indexOfFirst { it.kind != kind }
            val next = pool.removeAt(index.coerceAtLeast(0))
            ordered += next
            kind = next.kind
            recent.addLast(next.source)
            if (recent.size > RECENT_SOURCES) recent.removeFirst()
        }
        return ordered
    }
}
