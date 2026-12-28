package tachiyomi.domain.home

import tachiyomi.domain.related.TitleMatcher
import tachiyomi.domain.related.model.RelatedKind

/** The small label on a "because you read" cover; recommendations have none. */
enum class BecauseLabel { SEQUEL, PREQUEL, SIDE_STORY, ADAPTATION }

/**
 * One title related to the entry the row is about, from what is already saved.
 */
data class BecauseCandidate<T>(
    val item: T,
    val title: String,
    val kind: RelatedKind,
    /** The names services know this title by, each "service:id". A shared one means the same work. */
    val ids: Set<String> = emptySet(),
    /** A manga and an anime of one name are two works. */
    val isAnime: Boolean = false,
)

data class BecauseItem<T>(val item: T, val label: BecauseLabel?)

object BecauseMix {

    /**
     * The next sequel not yet read or watched first, then prequels and side stories, then adaptations, then
     * recommendations. Later sequels are left out until the one before is done.
     *
     * @param candidates in the order they are saved; sequels in reading or watch order.
     * @param isDone whether the user already read or watched this one.
     * @param isExcluded whether it may not be shown, e.g. it is in the library.
     * @param entryTitle the title the row is about, never listed itself. Neither is anything sharing a name or an
     * id with the [RelatedKind.CURRENT] candidate, which is that same title as the service knows it. Names are only
     * ever compared as equal or not.
     */
    fun <T> mix(
        entryTitle: String,
        candidates: List<BecauseCandidate<T>>,
        isDone: (BecauseCandidate<T>) -> Boolean,
        isExcluded: (BecauseCandidate<T>) -> Boolean,
        limit: Int,
        entryIsAnime: Boolean = false,
        entryIds: Set<String> = emptySet(),
    ): List<BecauseItem<T>> {
        // Every name and id the entry itself goes by
        val seen = candidates.filter { it.kind == RelatedKind.CURRENT }.flatMapTo(HashSet()) { keys(it) }
        seen.addAll(keys(entryIsAnime, entryTitle, entryIds))
        val usable = candidates.filter { candidate ->
            candidate.kind != RelatedKind.CURRENT && keys(candidate).none { it in seen }
        }
        // The first sequel not done is the next one, even when it cannot be shown (it may be in the library)
        val nextSequel = usable.firstOrNull { it.kind == RelatedKind.SEQUEL && !isDone(it) }
        val ordered = listOfNotNull(nextSequel) +
            usable.filter { tierOf(it.kind) == TIER_SIDE } +
            usable.filter { tierOf(it.kind) == TIER_ADAPTATION } +
            usable.filter { tierOf(it.kind) == TIER_RECOMMENDATION }

        // Copies of one work: the first in this order stays, and it has the most telling label
        return ordered
            .filter { candidate ->
                val keys = keys(candidate)
                keys.none { it in seen }.also { seen.addAll(keys) }
            }
            .filterNot { isDone(it) || isExcluded(it) }
            .take(limit)
            .map { BecauseItem(it.item, labelOf(it.kind)) }
    }

    private fun keys(candidate: BecauseCandidate<*>): List<String> =
        keys(candidate.isAnime, candidate.title, candidate.ids)

    /** Every key one work goes by, for comparing across rows. */
    fun keys(isAnime: Boolean, title: String, ids: Set<String>): List<String> =
        listOf("$isAnime ${TitleMatcher.normalize(title)}") + ids.map { "$isAnime id $it" }

    private const val TIER_SEQUEL = 0
    private const val TIER_SIDE = 1
    private const val TIER_ADAPTATION = 2
    private const val TIER_RECOMMENDATION = 3

    private fun tierOf(kind: RelatedKind): Int = when (kind) {
        RelatedKind.SEQUEL -> TIER_SEQUEL

        RelatedKind.PREQUEL, RelatedKind.PARENT, RelatedKind.SIDE_STORY, RelatedKind.SPIN_OFF,
        RelatedKind.ALTERNATIVE, RelatedKind.SUMMARY, RelatedKind.OTHER, RelatedKind.CURRENT,
        -> TIER_SIDE

        RelatedKind.ADAPTATION, RelatedKind.SOURCE -> TIER_ADAPTATION

        RelatedKind.RECOMMENDATION -> TIER_RECOMMENDATION
    }

    private fun labelOf(kind: RelatedKind): BecauseLabel? = when (kind) {
        RelatedKind.SEQUEL -> BecauseLabel.SEQUEL
        RelatedKind.PREQUEL -> BecauseLabel.PREQUEL
        RelatedKind.ADAPTATION, RelatedKind.SOURCE -> BecauseLabel.ADAPTATION
        RelatedKind.RECOMMENDATION, RelatedKind.CURRENT -> null
        else -> BecauseLabel.SIDE_STORY
    }

    /** The kind behind a relation name an extension gives, e.g. "Sequel" or "Side story". */
    fun kindOfRelationName(name: String): RelatedKind {
        val lower = name.lowercase()
        return when {
            "sequel" in lower -> RelatedKind.SEQUEL
            "prequel" in lower -> RelatedKind.PREQUEL
            "adapt" in lower || "source" in lower -> RelatedKind.ADAPTATION
            "recommend" in lower || "similar" in lower || "related" in lower -> RelatedKind.RECOMMENDATION
            else -> RelatedKind.SIDE_STORY
        }
    }
}
