package eu.kanade.tachiyomi.data.track.listimport

import com.aallam.similarity.NormalizedLevenshtein

/** How sure we are that a source's title is the listed one. */
object TitleMatch {

    /** Below this it is not offered at all. */
    const val SHOWN = 0.5

    /** From here up it is ticked for the user. */
    const val CONFIDENT = 0.8

    private val similarity = NormalizedLevenshtein()
    private val TAGS = Regex("""\((?:dub|sub|official)[^)]*\)|\[[^]]*]""")
    private val NOT_WORD = Regex("""[^\p{L}\p{N}]+""")
    private val SEQUEL = Regex("""\b(\d+|ii|iii|iv|v|vi)(?:st|nd|rd|th)?\b""")

    private fun normalise(title: String) =
        title.lowercase().replace(TAGS, " ").replace(NOT_WORD, " ").trim()

    fun score(listed: List<String>, found: String): Double {
        val other = normalise(found)
        return listed.maxOfOrNull { title ->
            val name = normalise(title)
            val value = similarity.similarity(name, other)
            // "Title" and "Title II" read alike but are different shows
            if (sequelMarks(name) != sequelMarks(other)) value.coerceAtMost(CONFIDENT - 0.1) else value
        } ?: 0.0
    }

    private fun sequelMarks(title: String) = SEQUEL.findAll(title).map { it.groupValues[1] }.toSet()
}
