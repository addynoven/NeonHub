package tachiyomi.domain.library.service

/**
 * The tags the library can be sorted by, in the order the user put them. Stored as "position|tag" strings in one
 * preference. Adapted from TachiyomiSY's GetSortTag, CreateSortTag, DeleteSortTag and ReorderSortTag (via
 * Komikku/Anikku), as plain functions so manga, novels and anime share them.
 */
object SortTags {

    /** The tags in order. Entries that are not "position|tag" are dropped. */
    fun parse(stored: Set<String>): List<String> {
        return stored
            .mapNotNull {
                val index = it.indexOf('|')
                if (index == -1) return@mapNotNull null
                (it.substring(0, index).toIntOrNull() ?: return@mapNotNull null) to it.substring(index + 1)
            }
            .sortedBy { it.first }
            .map { it.second }
    }

    fun encode(tags: List<String>): Set<String> = tags.mapIndexed { index, tag -> "$index|$tag" }.toSet()

    /** Null when [tag] is blank or already in the list (ignoring case). */
    fun add(tags: List<String>, tag: String): List<String>? {
        val trimmed = tag.trim()
        if (trimmed.isEmpty() || tags.any { it.equals(trimmed, ignoreCase = true) }) return null
        return tags + trimmed
    }

    fun remove(tags: List<String>, tag: String): List<String> = tags - tag

    /** Moves [tag] to [newPosition]; the list is unchanged when [tag] is not in it. */
    fun move(tags: List<String>, tag: String, newPosition: Int): List<String> {
        val current = tags.indexOf(tag)
        if (current == -1) return tags
        val moved = tags.toMutableList()
        moved.removeAt(current)
        moved.add(newPosition.coerceIn(0, moved.size), tag)
        return moved
    }

    /**
     * Where an entry with these [genres] sorts: the position of the first listed tag it has. An entry with none
     * of the tags goes after all that have one.
     */
    fun rank(tags: List<String>, genres: List<String>?): Int {
        if (genres.isNullOrEmpty()) return Int.MAX_VALUE
        val index = tags.indexOfFirst { tag -> genres.any { it.trim().equals(tag, ignoreCase = true) } }
        return if (index == -1) Int.MAX_VALUE else index
    }
}
