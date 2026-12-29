package tachiyomi.domain.home

/** The people of one title the user read. */
data class ReadCredits(val source: Long, val author: String?, val artist: String?, val readAt: Long)

/** Someone the user read several titles of, in one extension. */
data class PersonCandidate(val source: Long, val name: String, val titleCount: Int, val isWriter: Boolean)

/** How a person is looked for in an extension. */
enum class AuthorSearchMode { AUTHOR_FILTER, ARTIST_FILTER, TEXT }

object AuthorRule {

    const val MIN_TITLES = 3
    const val MAX_AUTOMATIC_ROWS = 2

    /** How many results of a text search are checked. */
    private const val CHECKED_RESULTS = 10

    private val SEPARATORS = Regex("[,;&]")
    private val NOT_LETTERS = Regex("[^\\p{L}\\p{N}]+")
    private val PLACEHOLDERS by lazy {
        listOf("unknown", "n/a", "na", "various", "various artists", "anonymous", "updating")
            .mapTo(HashSet(), ::normalizeName)
    }

    /** Names compare without case, punctuation or word order ("Oda Eiichiro" is "Eiichiro Oda"). */
    fun normalizeName(name: String): String =
        name.lowercase().split(NOT_LETTERS).filter { it.isNotEmpty() }.sorted().joinToString(" ")

    fun names(field: String?): List<String> = field.orEmpty()
        .split(SEPARATORS)
        .map { it.trim() }
        .filter { normalizeName(it).let { key -> key.length > 1 && key !in PLACEHOLDERS } }

    /**
     * Everyone with [minTitles] or more read titles in one extension: writers first, then artists, each by how
     * many titles, then by how recently.
     */
    fun candidates(read: List<ReadCredits>, minTitles: Int = MIN_TITLES): List<PersonCandidate> {
        class Count(var name: String, var titles: Int = 0, var writer: Boolean = false, var lastRead: Long = 0)

        val counts = LinkedHashMap<Pair<Long, String>, Count>()
        read.forEach { credits ->
            val writers = names(credits.author)
            val writerKeys = writers.mapTo(HashSet(), ::normalizeName)
            // One title counts once per person, also when they wrote and drew it
            (writers + names(credits.artist)).distinctBy(::normalizeName).forEach { name ->
                val key = normalizeName(name)
                val count = counts.getOrPut(credits.source to key) { Count(name) }
                count.titles++
                if (key in writerKeys) count.writer = true
                count.lastRead = maxOf(count.lastRead, credits.readAt)
            }
        }
        return counts.entries
            .filter { it.value.titles >= minTitles }
            .sortedWith(
                compareByDescending<Map.Entry<Pair<Long, String>, Count>> { it.value.writer }
                    .thenByDescending { it.value.titles }
                    .thenByDescending { it.value.lastRead },
            )
            .map { (key, count) -> PersonCandidate(key.first, count.name, count.titles, count.writer) }
    }

    /** The extension's author and artist filters when it has them, otherwise a text search. */
    fun searchModes(hasAuthorFilter: Boolean, hasArtistFilter: Boolean): List<AuthorSearchMode> = listOfNotNull(
        AuthorSearchMode.AUTHOR_FILTER.takeIf { hasAuthorFilter },
        AuthorSearchMode.ARTIST_FILTER.takeIf { hasArtistFilter },
    ).ifEmpty { listOf(AuthorSearchMode.TEXT) }

    /**
     * Runs the searches in turn and keeps the first that finds something by the person. An empty list means there
     * is no row.
     *
     * @param creditsOf the author and artist of a result, from the result or from details already stored; `null`
     * when nothing is known.
     */
    suspend fun <T> search(
        person: String,
        modes: List<AuthorSearchMode>,
        run: suspend (AuthorSearchMode) -> List<T>,
        titleOf: (T) -> String,
        creditsOf: (T) -> List<String>?,
    ): List<T> {
        for (mode in modes) {
            val results = run(mode)
            val kept = if (mode == AuthorSearchMode.TEXT) verified(person, results, titleOf, creditsOf) else results
            if (kept.isNotEmpty()) return kept
        }
        return emptyList()
    }

    /**
     * A text search proves nothing by itself. The results are believed when at least one of the first few is known
     * to be by [person] and none is known to be by someone else; a mixed answer keeps only the known ones.
     */
    private fun <T> verified(
        person: String,
        results: List<T>,
        titleOf: (T) -> String,
        creditsOf: (T) -> List<String>?,
    ): List<T> {
        val wanted = normalizeName(person)
        fun isByPerson(result: T): Boolean? = creditsOf(result)
            ?.flatMap(::names)
            ?.takeIf { it.isNotEmpty() }
            ?.any { normalizeName(it) == wanted }

        val checked = results.take(CHECKED_RESULTS).map(::isByPerson)
        if (checked.none { it == true }) return emptyList()
        if (checked.any { it == false }) return results.filter { isByPerson(it) == true }
        // A title that merely has the name in it was found by its title, not by who made it
        return results.filter { result ->
            isByPerson(result) ?: (wanted !in normalizeName(titleOf(result)))
        }
    }
}
