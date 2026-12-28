package eu.kanade.tachiyomi.data.library

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.chapter.model.Chapter

class MergedChaptersTest {

    private var nextId = 0L

    // Sources list newest first, so sourceOrder 0 is the highest number
    private fun entry(mangaId: Long, vararg numbers: Int) = numbers.mapIndexed { i, n ->
        Chapter.create().copy(id = ++nextId, mangaId = mangaId, chapterNumber = n.toDouble(), sourceOrder = i.toLong())
    }

    @Test
    fun `duplicates come from the first entry and gaps are filled from the next`() {
        val merged = MergedChapters.dedupeByPriority(entry(1, 4, 2, 1) + entry(2, 5, 4, 3, 2), listOf(1L, 2L))

        assertEquals(listOf(5, 4, 3, 2, 1), merged.map { it.chapterNumber.toInt() })
        assertEquals(listOf(2L, 1L, 2L, 1L, 1L), merged.map { it.mangaId })
        assertEquals(listOf(0L, 1L, 2L, 3L, 4L), merged.map { it.sourceOrder })
    }

    @Test
    fun `chapters without a number are never dropped`() {
        val merged = MergedChapters.dedupeByPriority(entry(1, -1) + entry(2, -1), listOf(1L, 2L))

        assertEquals(2, merged.size)
    }

    @Test
    fun `keeping duplicates returns every chapter`() {
        val merged = MergedChapters.dedupeByPriority(
            entry(1, 2, 1) + entry(2, 2, 1),
            listOf(1L, 2L),
            MergedChapters.DEDUPE_NONE,
        )

        assert(merged.size == 4)
    }

    @Test
    fun `the source with the most chapters can win over priority`() {
        val merged = MergedChapters.dedupeByPriority(
            entry(1, 1) + entry(2, 2, 1),
            listOf(1L, 2L),
            MergedChapters.DEDUPE_MOST_ITEMS,
        )

        assert(merged.map { it.mangaId } == listOf(2L, 2L))
    }
}
