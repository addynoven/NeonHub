package tachiyomi.domain.track

import tachiyomi.domain.related.TitleMatcher

/**
 * Turns the title a source shows into the names a tracker knows. Sources decorate titles with tags
 * ("(Dub)", "[English]", "Official Colored") and join names with "|"; trackers find none of that.
 */
object SearchTitle {

    /** [title] without tags and release noise. Season and part numbers stay. Never empty unless [title] is. */
    fun clean(title: String): String {
        val unbracketed = stripBrackets(title)
        return tidy(unbracketed.replace(TRAILING_NOISE, "")).ifEmpty { tidy(unbracketed) }
            .ifEmpty { tidy(title.replace(BRACKET_CHARS, " ")) }
            .ifEmpty { title.trim() }
    }

    /** Each name of a title joined with "|" and the like, cleaned. */
    fun parts(title: String): List<String> {
        val parts = stripBrackets(title).split(SEPARATOR).map { tidy(it) }.filter { it.isNotEmpty() }
        return if (parts.size > 1) parts.map(::clean) else listOf(clean(title))
    }

    /** The other names a source lists in its description, under a heading such as "Alternative titles". */
    fun alternativeTitles(description: String?): List<String> {
        if (description.isNullOrBlank()) return emptyList()
        val result = mutableListOf<String>()
        var inSection = false
        for (line in description.lineSequence().map { it.trim() }) {
            val heading = HEADING.find(line)
            if (heading != null) {
                val inline = line.substring(heading.range.last + 1).trim()
                inSection = inline.isEmpty()
                result += inline.split(INLINE_SEPARATOR)
            } else if (inSection) {
                if (line.isEmpty() || line.endsWith(':')) inSection = false else result += line
            }
        }
        return result.map { it.trim().trimStart('-', '•', '*').trim() }
            .filter { it.isNotEmpty() && it.length <= MAX_TITLE_LENGTH }
            .distinct()
            .take(MAX_ALTERNATIVES)
    }

    /** Removes every bracketed tag, innermost first. A bracket naming a season or part keeps its words. */
    private fun stripBrackets(title: String): String {
        var text = title
        while (true) {
            val next = text.replace(BRACKET_GROUP) { match ->
                val content = match.groupValues[1].trim()
                if (SEASON_OR_PART.matches(content)) " $content " else " "
            }
            if (next == text) return text.replace(BRACKET_CHARS, " ")
            text = next
        }
    }

    private fun tidy(title: String) = title.replace(WHITESPACE, " ").trim { it.isWhitespace() || it in EDGE_CHARS }

    private const val MAX_TITLE_LENGTH = 200
    private const val MAX_ALTERNATIVES = 3
    private const val EDGE_CHARS = "-–—:|｜~,/"

    private const val OPEN = """\[\(\{（［｛【〔《<"""
    private const val CLOSE = """\]\)\}）］｝】〕》>"""
    private val BRACKET_GROUP = Regex("""[$OPEN]([^$OPEN$CLOSE]*)[$CLOSE]""")
    private val BRACKET_CHARS = Regex("""[\[\]\(\)\{\}（）［］｛｝【】〔〕《》]""")
    private val SEASON_OR_PART = Regex(
        """(?:(?:season|part|cour|vol\.?|volume|book|arc)\s*(?:\d+|[ivx]+)|\d+(?:st|nd|rd|th)\s+(?:season|part|cour)|[ivx]+)""",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING_NOISE = Regex(
        """(?:(?:\s+|\s*[-–—:~,]\s*)(?:(?:official(?:ly)?|digital(?:ly)?|fan)[\s-]+colou?red|""" +
            """full[\s-]+colou?r(?:ed)?|""" +
            """colou?red(?:\s+(?:edition|version))?|(?:(?:english|eng)[\s-]+)?(?:dub(?:bed)?|sub(?:bed)?)|""" +
            """uncut|uncensored|decensored|english|raw))+\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val SEPARATOR = Regex("""\s*[|｜¦│‖]\s*|\s+//?\s+""")
    private val INLINE_SEPARATOR = Regex("""\s*[|｜;]\s*|\s+/\s+""")
    private val WHITESPACE = Regex("""[\s　]+""")
    private val HEADING = Regex(
        """^(?:(?:alternat(?:e|ive)|other|associated)\s+(?:titles?|names?)(?:\(s\))?|synonyms|""" +
            """(?:full\s+)?(?:english\s+and\s+)?japanese\s+titles?)\s*:""",
        RegexOption.IGNORE_CASE,
    )
}
