package tachiyomi.domain.related.service

import tachiyomi.domain.related.model.RelatedMedia

/** A recommended title and how many of the chosen entries it was recommended for. */
data class RankedRecommendation(val media: RelatedMedia, val count: Int)

/**
 * Merges the recommendations of several entries into one list, most recommended first. Adapted from Anikku's
 * RecommendationSearchHelper (which counts how often each title shows up), on this app's providers.
 */
object BatchRecommendations {

    /**
     * @param perEntry the recommendations found for each chosen entry, in the order the provider gave them.
     * @param hiddenTitles titles to leave out (the chosen entries and, when asked, the library), any case.
     * Titles are compared by their letters and digits only, so the same work from two providers counts once.
     */
    fun rank(perEntry: List<List<RelatedMedia>>, hiddenTitles: Collection<String>): List<RankedRecommendation> {
        val hidden = hiddenTitles.map(::normalize).filter { it.isNotEmpty() }.toSet()
        val byTitle = linkedMapOf<String, Pair<RelatedMedia, Int>>()
        for (recommendations in perEntry) {
            // One entry counts a title once, even when two providers or two slots of one provider name it.
            val seen = mutableSetOf<String>()
            for (media in recommendations) {
                val key = normalize(media.title)
                if (key.isEmpty() || key in hidden || !seen.add(key)) continue
                val current = byTitle[key]
                byTitle[key] = if (current == null) media to 1 else best(current.first, media) to current.second + 1
            }
        }
        return byTitle.values
            .map { (media, count) -> RankedRecommendation(media, count) }
            .sortedWith(
                compareByDescending<RankedRecommendation> { it.count }
                    .thenByDescending { it.media.score ?: -1 },
            )
    }

    /** The same title seen twice: keep the one with a cover and a score. */
    private fun best(a: RelatedMedia, b: RelatedMedia): RelatedMedia {
        return if ((a.coverUrl == null && b.coverUrl != null) || (a.score == null && b.score != null)) b else a
    }

    internal fun normalize(title: String): String = title.lowercase().filter { it.isLetterOrDigit() }
}
