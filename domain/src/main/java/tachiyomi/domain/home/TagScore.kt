package tachiyomi.domain.home

/** A tag the user reads more of than the extension's stored titles would give by chance. */
data class TagSuggestion(val tag: String, val score: Double, val readCount: Int)

object TagScore {

    /** Fewer read titles with tags than this say nothing about taste. */
    const val MIN_READ_TITLES = 5

    /** Fewer stored titles with tags than this say nothing about the extension. */
    const val MIN_STORED_TITLES = 20

    const val MIN_TAG_READS = 3

    /** How much larger than usual a tag's share in the reading must be, as a fraction of the titles. */
    const val MIN_SCORE = 0.2

    fun normalize(tag: String): String = tag.trim().lowercase()

    /**
     * Scores each tag as its share of the user's read titles minus its share of all stored titles of the same
     * extension, so a tag found on everything scores about zero. Best first.
     *
     * @param read the tags of each title the user read from this extension.
     * @param stored the tags of each stored title of this extension, read ones included.
     */
    fun suggest(read: List<List<String>>, stored: List<List<String>>): List<TagSuggestion> {
        val readSets = tagSets(read)
        val storedSets = tagSets(stored)
        if (readSets.size < MIN_READ_TITLES || storedSets.size < MIN_STORED_TITLES) return emptyList()

        val names = read.flatten().associateBy(::normalize)
        val readCounts = readSets.flatten().groupingBy { it }.eachCount()
        val storedCounts = storedSets.flatten().groupingBy { it }.eachCount()
        return readCounts
            .filterValues { it >= MIN_TAG_READS }
            .map { (tag, count) ->
                val score = count.toDouble() / readSets.size - (storedCounts[tag] ?: 0).toDouble() / storedSets.size
                TagSuggestion(names.getValue(tag).trim(), score, count)
            }
            .filter { it.score >= MIN_SCORE }
            .sortedWith(compareByDescending<TagSuggestion> { it.score }.thenByDescending { it.readCount })
    }

    private fun tagSets(titles: List<List<String>>): List<Set<String>> =
        titles.map { tags -> tags.map(::normalize).filterTo(HashSet()) { it.isNotEmpty() } }
            .filter { it.isNotEmpty() }
}
