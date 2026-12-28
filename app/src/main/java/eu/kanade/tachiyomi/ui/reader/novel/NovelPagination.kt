package eu.kanade.tachiyomi.ui.reader.novel

/** One laid out line of a paragraph: its characters [start] until [end] and its height in pixels. */
data class NovelLine(val start: Int, val end: Int, val height: Float)

/** The characters [start] until [end] of paragraph [paragraph]. */
data class NovelSegment(val paragraph: Int, val start: Int, val end: Int)

/**
 * Cuts laid out paragraphs into screen sized pages. A paragraph that doesn't fit is split between lines.
 * Every page holds at least one line, so a line taller than the page can't loop forever.
 */
object NovelPagination {

    fun paginate(
        paragraphs: List<List<NovelLine>>,
        pageHeight: Float,
        spacing: Float,
        padding: Float,
        headerHeight: Float,
    ): List<List<NovelSegment>> {
        val pages = mutableListOf<List<NovelSegment>>()
        var page = mutableListOf<NovelSegment>()
        var used = headerHeight

        fun turn() {
            pages.add(page)
            page = mutableListOf()
            used = 0f
        }

        paragraphs.forEachIndexed { paragraph, lines ->
            var start = -1
            var end = -1
            lines.forEach { line ->
                val gap = if (start == -1) padding + if (page.isEmpty()) 0f else spacing else 0f
                if (used + gap + line.height > pageHeight && (page.isNotEmpty() || start != -1)) {
                    if (start != -1) page.add(NovelSegment(paragraph, start, end))
                    turn()
                    start = -1
                    used = padding + line.height
                } else {
                    used += gap + line.height
                }
                if (start == -1) start = line.start
                end = line.end
            }
            if (start != -1) page.add(NovelSegment(paragraph, start, end))
        }
        if (page.isNotEmpty()) pages.add(page)
        return pages
    }

    /**
     * The reading position of [page], counted like the scrolling list: 0 is the chapter title, so
     * paragraph n is item n + 1.
     */
    fun itemOfPage(pages: List<List<NovelSegment>>, page: Int): Int {
        if (page <= 0 || pages.isEmpty()) return 0
        return pages[page.coerceAtMost(pages.lastIndex)].first().paragraph + 1
    }

    /** The first page showing the paragraph at list position [item]. */
    fun pageOfItem(pages: List<List<NovelSegment>>, item: Int): Int {
        if (item <= 0) return 0
        val paragraph = item - 1
        val index = pages.indexOfFirst { page -> page.any { it.paragraph >= paragraph } }
        return if (index >= 0) index else pages.lastIndex.coerceAtLeast(0)
    }
}
