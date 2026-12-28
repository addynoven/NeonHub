package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import eu.kanade.tachiyomi.source.novel.LocalNovelSource
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.anime.model.FeedSavedSearch

class FeedKindTest {

    // Anime 1, 4; manga 2, 5; novels 3, 6, mixed as they are in the one feed table
    private val all = listOf(1L, 2L, 3L, 4L, 5L, 6L)
    private val manga = setOf(2L, 5L)

    private fun kindOf(
        id: Long = 1,
        anime: Boolean = false,
        mangaInstalled: Boolean = false,
        novel: Boolean = false,
        animeRemembered: Boolean = false,
        mangaRemembered: Boolean = false,
    ) = feedMediaOf(id, anime, mangaInstalled, novel, animeRemembered, mangaRemembered)

    @Test
    fun `an installed source decides the kind`() {
        assertEquals(BrowseMedia.Watch, kindOf(anime = true))
        assertEquals(BrowseMedia.Read, kindOf(mangaInstalled = true))
        assertEquals(BrowseMedia.Novels, kindOf(mangaInstalled = true, novel = true))
        assertEquals(BrowseMedia.Novels, kindOf(id = LocalNovelSource.ID, mangaInstalled = true, novel = true))
    }

    @Test
    fun `a source that is not installed stays with its own kind`() {
        assertEquals(BrowseMedia.Novels, kindOf(id = LnReaderNovelSource.sourceIdFor("gone"), mangaRemembered = true))
        assertEquals(BrowseMedia.Read, kindOf(mangaRemembered = true))
        assertEquals(BrowseMedia.Watch, kindOf(animeRemembered = true))
        // Nothing known: still shown somewhere, so it can be deleted
        assertEquals(BrowseMedia.Watch, kindOf())
    }

    @Test
    fun `moving a feed swaps it with its neighbor of the same kind only`() {
        assertEquals(listOf(1L, 5L, 3L, 4L, 2L, 6L), moveWithinKind(all, manga, 5, -1))
        assertEquals(listOf(1L, 5L, 3L, 4L, 2L, 6L), moveWithinKind(all, manga, 2, 1))
    }

    @Test
    fun `moving past either end of a kind changes nothing`() {
        assertEquals(all, moveWithinKind(all, manga, 2, -1))
        assertEquals(all, moveWithinKind(all, manga, 5, 1))
        assertEquals(all, moveWithinKind(all, manga, 1, 1))
    }

    @Test
    fun `sorting one kind leaves the hidden kinds in place`() {
        assertEquals(listOf(4L, 2L, 3L, 1L, 5L, 6L), reorderWithinKind(all, listOf(4L, 1L)))
        // A feed deleted while the screen still showed it is ignored
        assertEquals(listOf(4L, 2L, 3L, 1L, 5L, 6L), reorderWithinKind(all, listOf(4L, 99L, 1L)))
    }

    @Test
    fun `only rows whose position changed are written`() {
        val current = all.mapIndexed { index, id ->
            FeedSavedSearch(id = id, source = id, savedSearch = null, global = true, feedOrder = index.toLong())
        }

        val updates = feedOrderUpdates(current, moveWithinKind(all, manga, 5, -1))

        assertEquals(listOf(5L to 1L, 2L to 4L), updates.map { it.id to it.feedOrder })
    }

    @Test
    fun `the limit is reached at twenty feeds of a kind`() {
        assertFalse(isFeedFull(MAX_FEED_ITEMS - 1))
        assertTrue(isFeedFull(MAX_FEED_ITEMS))
    }
}
