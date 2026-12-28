package eu.kanade.tachiyomi.ui.stats

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter

class NonLibraryEntriesTest {

    @Test
    fun `chapters of an entry outside the library are counted like library ones`() {
        val entry = nonLibraryManga(
            manga = Manga.create().copy(id = 7L),
            chapters = listOf(
                Chapter.create().copy(read = true, dateUpload = 20L),
                Chapter.create().copy(bookmark = true, dateUpload = 10L),
            ),
        )

        assertEquals(2L, entry.totalChapters)
        assertEquals(1L, entry.readCount)
        assertEquals(1L, entry.bookmarkCount)
        assertEquals(1L, entry.unreadCount)
        assertEquals(20L, entry.latestUpload)
        assertEquals(true, entry.hasStarted)
    }
}
