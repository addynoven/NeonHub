package tachiyomi.domain.related

/**
 * Tells whether two titles name entries of one series: seasons, parts, OVAs and subtitled sequels of
 * "Title" all start with "Title". Used where a source relates entries without saying how.
 */
object SeriesTitle {

    fun isSameSeries(a: String, b: String): Boolean {
        val wordsA = TitleMatcher.normalize(a).split(' ')
        val wordsB = TitleMatcher.normalize(b).split(' ')
        return startsWithSeries(wordsA, series(b)) || startsWithSeries(wordsB, series(a))
    }

    /** The words that name the series: no subtitle, no trailing season, part or format. */
    private fun series(title: String): List<String> =
        TitleMatcher.normalize(title.split(SUBTITLE, limit = 2).first())
            .split(' ')
            .dropLastWhile { it in SUFFIXES || TitleMatcher.numbers(it).isNotEmpty() }

    private fun startsWithSeries(words: List<String>, series: List<String>): Boolean =
        series.any { it.isNotEmpty() } && words.size >= series.size && words.subList(0, series.size) == series

    private val SUBTITLE = Regex(""":| [-–—] """)
    private val SUFFIXES = setOf("season", "part", "cour", "the", "movie", "tv", "ova", "ona", "special", "specials")
}
