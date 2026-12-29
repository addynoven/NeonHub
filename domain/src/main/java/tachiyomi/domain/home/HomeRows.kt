package tachiyomi.domain.home

/**
 * The kinds of row on the Home page. [CONTINUE], [BECAUSE] and [AUTHOR] come from the app; the others were added
 * by the user. [TAG] is only stored to remember a dismissed tag suggestion.
 */
enum class HomeRowType {
    CONTINUE,
    BECAUSE,
    POPULAR,
    LATEST,
    SEARCH,

    /** An automatic "More by" row. */
    AUTHOR,

    /** A "More by" row the user added from the suggestions; it does not count towards the automatic limit. */
    PINNED_AUTHOR,
    TAG,

    /** Never a row of the top part: stored only to remember a hidden "For you" row, named by [HomeRowSpec.person]. */
    FOR_YOU,
    ;

    /** Whether removing this row hides it for good, rather than deleting it. */
    val isAutomatic: Boolean
        get() = this == CONTINUE || this == BECAUSE || this == AUTHOR

    val isAuthor: Boolean
        get() = this == AUTHOR || this == PINNED_AUTHOR
}

/**
 * One row of the Home page.
 *
 * @property source the extension the row searches, 0 for rows that are not of one extension.
 * @property savedSearch the saved search of a [HomeRowType.SEARCH] row.
 * @property person the author or artist of an author row, the tag of a [HomeRowType.TAG] entry, or the url of the
 * title one "because you read" row is about.
 * @property position where the user put it; `null` keeps the default place.
 */
data class HomeRowSpec(
    val key: String,
    val type: HomeRowType,
    val source: Long = 0,
    val savedSearch: Long? = null,
    val person: String? = null,
    val position: Long? = null,
    val hidden: Boolean = false,
)

object HomeRowKeys {
    const val CONTINUE = "continue"
    const val BECAUSE = "because"

    fun of(type: HomeRowType, source: Long = 0, savedSearch: Long? = null, person: String? = null): String =
        when (type) {
            HomeRowType.CONTINUE -> CONTINUE

            HomeRowType.BECAUSE -> if (person == null) BECAUSE else "$BECAUSE:$source:$person"

            HomeRowType.POPULAR -> "popular:$source"

            HomeRowType.LATEST -> "latest:$source"

            HomeRowType.SEARCH -> "search:$savedSearch"

            // Automatic and pinned rows of one person are the same row
            HomeRowType.AUTHOR, HomeRowType.PINNED_AUTHOR -> authorKey(source, person.orEmpty())

            HomeRowType.TAG -> "tag:$source:${TagScore.normalize(person.orEmpty())}"

            HomeRowType.FOR_YOU -> "foryou:$source:${person.orEmpty()}"
        }

    private fun authorKey(source: Long, person: String) = "author:$source:${AuthorRule.normalizeName(person)}"

    fun spec(type: HomeRowType, source: Long = 0, savedSearch: Long? = null, person: String? = null) =
        HomeRowSpec(of(type, source, savedSearch, person), type, source, savedSearch, person)
}

object HomeRowOrder {

    /**
     * The rows to show, top to bottom: the user's stored rows plus the automatic ones in [automatic], without the
     * hidden ones. Until the user reorders, the continue banner and "because you read" lead, the added rows follow
     * in the order they were added, and author rows come last.
     */
    fun order(automatic: List<HomeRowSpec>, stored: List<HomeRowSpec>): List<HomeRowSpec> {
        val byKey = stored.associateBy { it.key }
        val added = stored.filter {
            !it.type.isAutomatic && it.type != HomeRowType.TAG && it.type != HomeRowType.FOR_YOU
        }
        val addedKeys = added.mapTo(HashSet()) { it.key }
        val fromApp = automatic
            .filter { it.key !in addedKeys }
            .map { row -> byKey[row.key]?.let { row.copy(position = it.position, hidden = it.hidden) } ?: row }
        return (fromApp + added)
            .filterNot { it.hidden }
            .sortedBy { it.position ?: defaultPosition(it.type) }
    }

    private fun defaultPosition(type: HomeRowType): Long = when (type) {
        HomeRowType.CONTINUE -> -2
        HomeRowType.BECAUSE -> -1
        HomeRowType.AUTHOR -> Long.MAX_VALUE
        else -> 0
    }

    /**
     * Puts [extras] further down the page: the next one after each row that follows [anchor], so rows of one kind are
     * not all in a heap. What is left over goes to the end.
     */
    fun <T> spread(rows: List<T>, anchor: (T) -> Boolean, extras: List<T>): List<T> {
        val start = rows.indexOfFirst(anchor)
        if (start < 0) return rows
        val waiting = ArrayDeque(extras)
        val spread = rows.take(start + 1).toMutableList()
        rows.drop(start + 1).forEach { row ->
            spread += row
            waiting.removeFirstOrNull()?.let(spread::add)
        }
        return spread + waiting
    }

    /** [rows] in the order the user left them, with the positions to store. */
    fun positioned(rows: List<HomeRowSpec>): List<HomeRowSpec> =
        rows.mapIndexed { index, row -> row.copy(position = index.toLong()) }

    /** The position for a row added now: below everything the user placed. */
    fun nextPosition(stored: List<HomeRowSpec>): Long = (stored.mapNotNull { it.position }.maxOrNull() ?: -1) + 1
}
