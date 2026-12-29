package tachiyomi.domain.home

/** The kinds of row in the "For you" part of Home. */
enum class ForYouKind { AUTHOR, ARTIST, GENRE, BECAUSE, HALFWAY }

/**
 * A row that could be prepared, from the reading history alone.
 *
 * @property topKey the [HomeRowKeys] key the same row has in the top part of Home.
 * @property names the person of an author row, the genres of a genre row.
 * @property seed the title a "because you read" row is about.
 * @property readCount titles of the person or genre, chapters of the seed.
 * @property strength how much and how recently this was read, to order the rows by.
 */
data class ForYouCandidate(
    val kind: ForYouKind,
    val isAnime: Boolean,
    val source: Long,
    val topKey: String,
    val names: List<String> = emptyList(),
    val seed: HomeTitle? = null,
    val readCount: Int = 0,
    val strength: Double = 0.0,
) {
    val key: String = "${if (isAnime) "anime" else "manga"}|$topKey"
}

/** A cover of a For you row, with what is needed to decide at show time whether it may be shown. */
data class ForYouCard(
    val title: String,
    val isAnime: Boolean,
    val coverUrl: String?,
    val source: Long? = null,
    val url: String? = null,
    val entryId: Long? = null,
    /** A service calls it adult. */
    val adult: Boolean = false,
    val genres: List<String> = emptyList(),
    val label: BecauseLabel? = null,
)

/**
 * A row as it is saved.
 *
 * @property position its place in the list; `null` for one that failed or found too little.
 * @property retryAt when a row without a place may be asked for again.
 */
data class ForYouSaved(
    val key: String,
    val position: Long?,
    val preparedAt: Long,
    val retryAt: Long = 0,
    val cards: List<ForYouCard> = emptyList(),
)

/** A finished row, ready to be shown. */
data class ForYouRow(val candidate: ForYouCandidate, val cards: List<ForYouCard>) {
    val key: String get() = candidate.key
}

object ForYouLimits {
    const val MIN_CARDS = 4
    const val MAX_CARDS = 30

    /** Finished rows kept ahead of the last one on screen. */
    const val AHEAD = 5

    /** Requests of one visit before the user scrolls; each row scrolled past allows more. */
    const val VISIT_REQUESTS = 8
    const val REQUESTS_PER_ROW_SEEN = 2

    const val MAX_AT_ONCE = 2

    /** The wait before each batch past the visit's limit. */
    const val PAUSE_BEYOND_LIMIT = 1_000L

    private const val DAY = 24 * 60 * 60 * 1000L
    const val MAX_AGE = 7 * DAY
    const val EMPTY_RETRY = 30 * DAY
    const val FAILED_RETRY = DAY
}
