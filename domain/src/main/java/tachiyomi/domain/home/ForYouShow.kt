package tachiyomi.domain.home

import tachiyomi.domain.related.TitleMatcher

private fun nameKey(isAnime: Boolean, title: String): String? =
    TitleMatcher.normalize(DisplayTitle.of(title)).takeIf { it.isNotEmpty() }?.let { "$isAnime name $it" }

/** A title by its extension and address, and by its cleaned-up name: several extensions carry one work. */
private fun keys(isAnime: Boolean, title: String, source: Long?, url: String?): List<String> = listOfNotNull(
    nameKey(isAnime, title),
    if (source != null && url != null) "$isAnime url $source $url" else null,
)

private fun ForYouCard.keys() = keys(isAnime, title, source, url)

/** What the history and library say may not be shown, and the titles left halfway. Built once per change. */
class ForYouFacts(titles: List<HomeTitle>, now: Long) {

    internal val secret: Set<String>

    /** Everything read, watched or in the library. */
    internal val taken: Set<String>

    internal val halfway: List<ForYouCard>

    init {
        fun keysOf(title: HomeTitle) = keys(title.isAnime, title.title, title.source, title.url)
        secret = titles.filter { it.secret }.flatMapTo(HashSet(), ::keysOf)
        taken = titles.filter { it.favorite || it.lastRead > 0 || it.started || it.completed }
            .flatMapTo(HashSet(), ::keysOf)
        halfway = titles.filter { !it.secret && ForYouCandidates.isHalfway(it, now) }
            .sortedByDescending { it.lastRead }
            .map {
                ForYouCard(
                    it.title,
                    it.isAnime,
                    it.coverUrl,
                    source = it.source,
                    url = it.url,
                    entryId = it.id,
                    genres = it.genres,
                )
            }
    }
}

/** What the top part of Home already shows: the keys of its rows and all their covers. */
class ForYouTop(val keys: Set<String> = emptySet(), val cards: List<ForYouCard> = emptyList())

object ForYouShow {

    /**
     * The saved rows as they may be shown now. Everything that can change after preparing is checked here.
     *
     * @param candidates what the history points to today; a saved row without one has lost its reason.
     * @param allows whether the adult and NSFW switches and the extension lists let a cover be shown.
     */
    suspend fun rows(
        saved: List<ForYouSaved>,
        candidates: List<ForYouCandidate>,
        facts: ForYouFacts,
        hidden: Set<String>,
        top: ForYouTop,
        allows: suspend (ForYouCard) -> Boolean,
    ): List<ForYouRow> {
        val byKey = candidates.associateBy { it.key }
        val seen = top.cards.flatMapTo(HashSet()) { it.keys() }
        return saved.filter { it.position != null }
            .sortedBy { it.position }
            .mapNotNull { row ->
                val candidate = byKey[row.key] ?: return@mapNotNull null
                if (row.key in hidden || candidate.topKey in top.keys) return@mapNotNull null
                val halfway = candidate.kind == ForYouKind.HALFWAY

                val inRow = HashSet<String>()
                val left = mutableListOf<ForYouCard>()
                for (card in if (halfway) facts.halfway else row.cards) {
                    if (left.size == ForYouLimits.MAX_CARDS) break
                    val keys = card.keys()
                    if (keys.any { it in seen || it in inRow || it in facts.secret }) continue
                    if (!halfway && keys.any { it in facts.taken }) continue
                    if (!allows(card)) continue
                    inRow.addAll(keys)
                    left += card
                }
                if (left.size < ForYouLimits.MIN_CARDS) return@mapNotNull null
                seen.addAll(inRow)
                ForYouRow(candidate, left)
            }
    }
}

object ForYouStable {

    /**
     * Keeps a row from appearing above what the user is looking at: of the rows not in [previous], only those from
     * [lastSeen] on are let in.
     */
    fun merge(previous: List<String>, lastSeen: String?, rows: List<ForYouRow>): List<ForYouRow> {
        if (lastSeen == null) return rows
        val known = previous.toHashSet()
        val keys = rows.map { it.key }
        // The last one seen may be gone: then the nearest one above it that is left
        val anchor = previous.take(previous.indexOf(lastSeen) + 1)
            .asReversed()
            .firstNotNullOfOrNull { key -> keys.indexOf(key).takeIf { it >= 0 } }
            ?: return rows
        return rows.filterIndexed { index, row -> index > anchor || row.key in known }
    }
}
