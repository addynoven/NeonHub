package tachiyomi.domain.entries

// KMK -->
/** Library entries whose title contains [title], or is contained in it, as Komikku lists possible duplicates. */
object SimilarTitles {
    // Shorter titles are contained in far too many others
    private const val MIN_LENGTH = 4

    fun <T> find(title: String, entries: List<T>, titleOf: (T) -> String): List<T> {
        val wanted = title.trim().lowercase()
        return entries.filter {
            val other = titleOf(it).trim().lowercase()
            other == wanted ||
                (wanted.length >= MIN_LENGTH && other.length >= MIN_LENGTH && (wanted in other || other in wanted))
        }
    }
}
// KMK <--
