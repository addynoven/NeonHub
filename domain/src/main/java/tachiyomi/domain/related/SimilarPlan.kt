package tachiyomi.domain.related

import tachiyomi.domain.home.AuthorRule

/**
 * What to ask an extension that switches the word search off for: the entry's artist or group, then its most
 * telling tags, with the extension's own filters. At most 3 requests. The only plain search is for a quoted name,
 * when no filter takes one.
 */
object SimilarPlan {

    sealed interface Request {
        /** Put [value] in the text filter called [filter], with nothing else filled in. */
        data class Filled(val filter: String, val value: String) : Request

        /** Turn [tags] on among the extension's tick boxes and selects, the most telling ones first. */
        data class Ticked(val tags: List<String>) : Request

        /** A plain search for [name] in quotes. */
        data class Quoted(val name: String) : Request

        val asksTags: Boolean
            get() = this is Ticked || (this is Filled && TAGS.containsMatchIn(filter))
    }

    private const val MAX_TAGS = 2

    private val ARTIST = Regex("artist|illustrator|artiste", RegexOption.IGNORE_CASE)
    private val GROUP = Regex("group|circle|grupo|cercle", RegexOption.IGNORE_CASE)
    private val AUTHOR = Regex("author|writer|autor|auteur", RegexOption.IGNORE_CASE)
    private val TAGS = Regex("\\btags?\\b|genre|g[eé]nero|categor", RegexOption.IGNORE_CASE)

    /**
     * @param filters the names of the extension's text filters.
     * @param tagCounts how many stored titles of this extension have each tag, lowercased: the rarer the tag, the
     * more it tells. Tags with the same count keep the entry's order.
     * @param canTick whether the extension has a box or choice for any of these tags.
     */
    fun requests(
        filters: List<String>,
        artist: String?,
        author: String?,
        tags: List<String>,
        tagCounts: Map<String, Int> = emptyMap(),
        canTick: (List<String>) -> Boolean = { false },
    ): List<Request> {
        fun filter(pattern: Regex) =
            filters.firstOrNull { pattern.containsMatchIn(it) && !it.contains("exclu", ignoreCase = true) }
        val artists = AuthorRule.names(artist)
        val writers = AuthorRule.names(author)

        val byArtist = filter(ARTIST)?.let { name ->
            (artists.firstOrNull() ?: writers.firstOrNull())?.let { Request.Filled(name, it) }
        }
        // A group that is only the artist's name again would find nothing new.
        val byGroup = filter(GROUP)?.let { name ->
            (writers.firstOrNull() ?: artists.firstOrNull().takeIf { byArtist == null })
                ?.takeIf { it.lowercase() != byArtist?.value?.lowercase() }
                ?.let { Request.Filled(name, it) }
        }
        val byAuthor = filter(AUTHOR)?.takeIf { byArtist == null && byGroup == null }?.let { name ->
            (writers.firstOrNull() ?: artists.firstOrNull())?.let { Request.Filled(name, it) }
        }
        val byName = (artists.firstOrNull() ?: writers.firstOrNull())
            ?.takeIf { byArtist == null && byGroup == null && byAuthor == null }
            ?.let { Request.Quoted(it) }
        val rarest = tags.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { tagCounts[it.lowercase()] ?: 0 }
        val byTags = when {
            rarest.isEmpty() -> null
            else -> filter(TAGS)?.let { Request.Filled(it, rarest.take(MAX_TAGS).joinToString(", ")) }
                ?: Request.Ticked(rarest).takeIf { canTick(rarest) }
        }
        return listOfNotNull(byArtist, byGroup, byAuthor, byName, byTags)
    }
}
