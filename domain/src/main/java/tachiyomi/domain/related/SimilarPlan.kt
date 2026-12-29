package tachiyomi.domain.related

import tachiyomi.domain.home.AuthorRule

/**
 * What to ask an extension that switches the word search off for: its own text filters filled with the entry's
 * artist or group, then with its most telling tags. At most 3 requests, and never plain words.
 */
object SimilarPlan {

    /** Put [value] in the text filter called [filter], with nothing else filled in. */
    data class Request(val filter: String, val value: String)

    private const val MAX_TAGS = 2

    private val ARTIST = Regex("artist|illustrator|artiste", RegexOption.IGNORE_CASE)
    private val GROUP = Regex("group|circle|grupo|cercle", RegexOption.IGNORE_CASE)
    private val AUTHOR = Regex("author|writer|autor|auteur", RegexOption.IGNORE_CASE)
    private val TAGS = Regex("\\btags?\\b|genre|g[eé]nero|categor", RegexOption.IGNORE_CASE)

    /**
     * @param filters the names of the extension's text filters.
     * @param tagCounts how many stored titles of this extension have each tag, lowercased: the rarer the tag, the
     * more it tells. Tags with the same count keep the entry's order.
     */
    fun requests(
        filters: List<String>,
        artist: String?,
        author: String?,
        tags: List<String>,
        tagCounts: Map<String, Int> = emptyMap(),
    ): List<Request> {
        fun filter(pattern: Regex) =
            filters.firstOrNull { pattern.containsMatchIn(it) && !it.contains("exclu", ignoreCase = true) }
        val artists = AuthorRule.names(artist)
        val writers = AuthorRule.names(author)

        val byArtist = filter(ARTIST)?.let { name ->
            (artists.firstOrNull() ?: writers.firstOrNull())?.let { Request(name, it) }
        }
        // A group that is only the artist's name again would find nothing new.
        val byGroup = filter(GROUP)?.let { name ->
            (writers.firstOrNull() ?: artists.firstOrNull().takeIf { byArtist == null })
                ?.takeIf { it.lowercase() != byArtist?.value?.lowercase() }
                ?.let { Request(name, it) }
        }
        val byAuthor = filter(AUTHOR)?.takeIf { byArtist == null && byGroup == null }?.let { name ->
            (writers.firstOrNull() ?: artists.firstOrNull())?.let { Request(name, it) }
        }
        val byTags = filter(TAGS)?.let { name ->
            tags.map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .sortedBy { tagCounts[it.lowercase()] ?: 0 }
                .take(MAX_TAGS)
                .takeIf { it.isNotEmpty() }
                ?.let { Request(name, it.joinToString(", ")) }
        }
        return listOfNotNull(byArtist, byGroup, byAuthor, byTags)
    }
}
