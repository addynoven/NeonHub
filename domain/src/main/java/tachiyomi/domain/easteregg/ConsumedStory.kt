package tachiyomi.domain.easteregg

import tachiyomi.domain.related.TitleMatcher
import tachiyomi.domain.related.model.RelatedFamily

/** A title the user has watched or read, with one title it is linked to by "adaptation" or "based on". */
data class ConsumedStory(
    val title: String,
    val linkedTitle: String,
    val linkedFormat: String?,
)

/** Whether one story was both watched as an anime and read as a manga or novel, in either link direction. */
fun hasStoryInBothForms(watched: List<ConsumedStory>, read: List<ConsumedStory>): Boolean {
    val watchedLinks = watched.filterNot { RelatedFamily.isAnimeFormat(it.linkedFormat) }
    val readLinks = read.filter { RelatedFamily.isAnimeFormat(it.linkedFormat) }
    return watchedLinks.any { link -> read.any { isMatch(link.linkedTitle, it.title) } } ||
        readLinks.any { link -> watched.any { isMatch(link.linkedTitle, it.title) } }
}

private fun isMatch(a: String, b: String) = TitleMatcher.similarity(a, b) >= TitleMatcher.DEFAULT_THRESHOLD
