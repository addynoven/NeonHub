package eu.kanade.tachiyomi.ui.reader.novel

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NovelPaginationTest {

    private fun paragraph(lines: Int) = List(lines) { NovelLine(start = it * 10, end = (it + 1) * 10, height = 10f) }

    private fun paginate(vararg lines: Int, pageHeight: Float = 50f, header: Float = 0f) =
        NovelPagination.paginate(lines.map(::paragraph), pageHeight, spacing = 5f, padding = 0f, headerHeight = header)

    @Test
    fun `short paragraphs share a page`() {
        assertEquals(listOf(listOf(NovelSegment(0, 0, 20), NovelSegment(1, 0, 20))), paginate(2, 2))
    }

    @Test
    fun `a long paragraph is split between lines`() {
        assertEquals(
            listOf(listOf(NovelSegment(0, 0, 50)), listOf(NovelSegment(0, 50, 70))),
            paginate(7),
        )
    }

    @Test
    fun `the header takes room on the first page only`() {
        assertEquals(
            listOf(listOf(NovelSegment(0, 0, 20)), listOf(NovelSegment(0, 20, 60))),
            paginate(6, header = 30f),
        )
    }

    @Test
    fun `a line taller than the page still gets one page each`() {
        assertEquals(2, paginate(2, pageHeight = 5f).size)
    }

    @Test
    fun `reading position survives the change between pages and the list`() {
        val pages = paginate(5, 5, 5)
        assertEquals(0, NovelPagination.itemOfPage(pages, 0))
        assertEquals(2, NovelPagination.itemOfPage(pages, 1))
        assertEquals(1, NovelPagination.pageOfItem(pages, 2))
        assertEquals(0, NovelPagination.pageOfItem(pages, 0))
        assertEquals(pages.lastIndex, NovelPagination.pageOfItem(pages, 99))
    }
}
