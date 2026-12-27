package tachiyomi.domain.entries.anime.model

import tachiyomi.domain.related.SeriesTitle
import tachiyomi.domain.related.TitleMatcher

data class AnimeRelationGroup(
    val name: String,
    val anime: List<Anime>,
) {
    /**
     * Whether the source suggests these entries rather than relating them to the anime. Sources
     * name their groups freely, so this goes by the usual names: "Recommendations", "Similar"…
     */
    val isRecommendation: Boolean
        get() = RECOMMENDATION_NAMES.containsMatchIn(name)

    /** A plain "Related" list: the source says nothing about order, and it is often its suggestions. */
    val isGeneric: Boolean
        get() = name.trim().equals("Related", ignoreCase = true)

    /**
     * The entries that belong in the watch order. A [isGeneric] group only gives the ones of the same series
     * as [currentTitles], or that a provider lists under [knownTitles]. The rest are recommendations.
     */
    fun orderEntries(currentTitles: List<String>, knownTitles: List<String> = emptyList()): List<Anime> = when {
        isRecommendation -> emptyList()

        !isGeneric -> anime

        else -> anime.filter { entry ->
            currentTitles.any { SeriesTitle.isSameSeries(it, entry.title) } ||
                knownTitles.any { TitleMatcher.isSameTitle(it, entry.title) }
        }
    }

    private companion object {
        val RECOMMENDATION_NAMES =
            Regex("""recom|similar|you may|might like|también te|te puede""", RegexOption.IGNORE_CASE)
    }
}
