package eu.kanade.tachiyomi.ui.reader.novel

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter

class NovelChapterOrderTest {

    private fun chapter(id: Long, number: Double = id.toDouble(), read: Boolean = false) =
        Chapter.create().copy(id = id, chapterNumber = number, read = read)

    private val chapters =
        listOf(chapter(1, read = true), chapter(2), chapter(3, number = 2.0), chapter(4, read = true))

    private fun ids(settings: NovelSkipSettings, selected: Int = 1, allowed: Set<Long> = setOf(1, 2, 3, 4)) =
        novelReadingIds(chapters, chapters[selected], Manga.create(), settings, allowed, false) { false }

    private val nothing = NovelSkipSettings(skipRead = false, skipFiltered = false, skipDupe = false)

    @Test
    fun `every chapter is read through by default`() {
        assertEquals(setOf(1L, 2L, 3L, 4L), ids(nothing))
    }

    @Test
    fun `read, duplicate and hidden chapters are left out but not the opened one`() {
        assertEquals(setOf(2L, 3L), ids(nothing.copy(skipRead = true)))
        assertEquals(setOf(1L, 2L, 4L), ids(nothing.copy(skipDupe = true)))
        assertEquals(setOf(2L, 4L), ids(nothing, allowed = setOf(4)))
    }

    @Test
    fun `next and previous jump over left out chapters`() {
        assertEquals(3, novelNeighbour(chapters, setOf(1, 4), 1, forward = true, skipDupe = false))
        assertEquals(0, novelNeighbour(chapters, setOf(1, 4), 2, forward = false, skipDupe = false))
        assertEquals(-1, novelNeighbour(chapters, setOf(1), 1, forward = true, skipDupe = false))
        assertEquals(3, novelNeighbour(chapters, setOf(3, 4), 1, forward = true, skipDupe = true))
    }

    @Test
    fun `only a read chapter far enough behind is deleted`() {
        val all = setOf(1L, 2L, 3L, 4L)
        assertEquals(null, novelChapterToDelete(chapters, all, chapters[1], -1, emptySet()))
        assertEquals(1L, novelChapterToDelete(chapters, all, chapters[1], 1, emptySet())?.id)
        assertEquals(null, novelChapterToDelete(chapters, all, chapters[2], 1, emptySet()))
        assertEquals(2L, novelChapterToDelete(chapters, all, chapters[2], 1, setOf(2))?.id)
    }
}
