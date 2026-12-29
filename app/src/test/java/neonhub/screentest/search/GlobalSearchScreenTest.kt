package neonhub.screentest.search

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.browse.anime.GlobalAnimeSearchScreen
import eu.kanade.presentation.browse.manga.GlobalMangaSearchScreen
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.AnimeSearchItemResult
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.AnimeSearchViewModel
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.AnimeSourceFilter
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSearchItemResult
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSearchViewModel
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSourceFilter
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.MutableStateFlow
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Before
import org.junit.Test

/** Global search with results. Novel sources are searched with the manga ones, so they share that screen. */
class GlobalSearchScreenTest : ScreenTest() {

    @Before
    fun extensions() {
        every { app.graph.mangaExtensionManager } returns mockk(relaxed = true) {
            every { loadedExtensionsFlow } returns MutableStateFlow(emptyList())
        }
    }

    private fun mangaSource(sourceId: Long, sourceName: String) = mockk<CatalogueSource>(relaxed = true) {
        every { id } returns sourceId
        every { name } returns sourceName
        every { lang } returns "en"
    }

    private fun showManga(source: CatalogueSource, result: MangaSearchItemResult) {
        val state = MangaSearchViewModel.State(
            searchQuery = "the",
            sourceFilter = MangaSourceFilter.All,
            items = mapOf(source to result),
        )
        show {
            GlobalMangaSearchScreen(
                state = state,
                navigateUp = {},
                onChangeSearchQuery = {},
                onSearch = {},
                onChangeSearchFilter = {},
                onToggleResults = {},
                onRefresh = {},
                getManga = { remember(it) { mutableStateOf(it) } },
                onClickSource = {},
                onClickItem = {},
                onLongClickItem = {},
            )
        }
    }

    @Test
    fun `manga results`() {
        showManga(
            mangaSource(Invented.MANGA_SOURCE, Invented.SOURCE_NAME),
            MangaSearchItemResult.Success(listOf(Invented.manga(1), Invented.manga(2, favorite = true))),
        )

        compose.onNodeWithText(Invented.SOURCE_NAME).assertExists()
        snapshot("search/manga")
    }

    @Test
    fun `novel results`() {
        showManga(
            mangaSource(Invented.NOVEL_SOURCE, Invented.NOVEL_SOURCE_NAME),
            MangaSearchItemResult.Success(listOf(Invented.novel())),
        )

        compose.onNodeWithText(Invented.NOVEL_SOURCE_NAME).assertExists()
        snapshot("search/novel")
    }

    @Test
    fun `anime results`() {
        val source = mockk<AnimeCatalogueSource>(relaxed = true) {
            every { id } returns Invented.ANIME_SOURCE
            every { name } returns Invented.ANIME_SOURCE_NAME
            every { lang } returns "en"
        }
        val state = AnimeSearchViewModel.State(
            searchQuery = "the",
            sourceFilter = AnimeSourceFilter.All,
            items = persistentMapOf(
                source to AnimeSearchItemResult.Success(listOf(Invented.anime(1), Invented.anime(2))),
            ),
        )
        show {
            GlobalAnimeSearchScreen(
                state = state,
                navigateUp = {},
                onChangeSearchQuery = {},
                onSearch = {},
                onChangeSearchFilter = {},
                onToggleResults = {},
                onRefresh = {},
                getAnime = { remember(it) { mutableStateOf(it) } },
                onClickSource = {},
                onClickItem = {},
                onLongClickItem = {},
            )
        }

        compose.onNodeWithText(Invented.ANIME_SOURCE_NAME).assertExists()
        snapshot("search/anime")
    }
}
