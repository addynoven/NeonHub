package tachiyomi.domain.home

/** Which titles get a "because you read" row, and what each row may still show. */
object BecauseRows {

    const val MAX_ROWS = 5

    /**
     * The titles to try, best first: what was read or watched, newest first, then what the library says was read or
     * watched without history (as after a tracker import), by tracker score and then finish date. Only titles with
     * something saved to offer.
     *
     * @param visible the titles outside the secret categories.
     */
    fun seeds(visible: List<HomeTitle>): List<HomeTitle> {
        val (recent, rest) = visible.filter { it.hasRelated }.partition { it.lastRead > 0 }
        val imported = rest.filter { it.favorite && it.started }
        return recent.sortedByDescending { it.lastRead } +
            imported.sortedWith(compareByDescending<HomeTitle> { it.score }.thenByDescending { it.finishDate })
    }

    /** One row for a series: two titles of one franchise would offer the same things. */
    class Series {
        private val own = mutableSetOf<String>()
        private val related = mutableSetOf<String>()

        /**
         * Takes a title's series, `false` when an earlier title already has it.
         *
         * @param keys what the title itself goes by.
         * @param family what the titles of its franchise go by.
         */
        fun take(keys: Collection<String>, family: Collection<String>): Boolean {
            if (keys.any { it in related } || family.any { it in own }) return false
            own.addAll(keys)
            related.addAll(keys)
            related.addAll(family)
            return true
        }
    }

    /** What is already on the page, so that a title shows once, in the first row that has it. */
    class Shown<T>(private val keys: (T) -> List<String>) {
        private val seen = mutableSetOf<String>()

        /** [row] without what is already shown. Only the first [visible] that stay count as shown. */
        fun add(row: List<T>, visible: Int = Int.MAX_VALUE): List<T> {
            val inRow = mutableSetOf<String>()
            val left = row.filter { item ->
                val names = keys(item)
                names.none { it in seen || it in inRow }.also { inRow.addAll(names) }
            }
            left.take(visible).forEach { seen.addAll(keys(it)) }
            return left
        }
    }
}
