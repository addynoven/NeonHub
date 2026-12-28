package neonhub.screentest.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.core.preference.asState
import eu.kanade.presentation.library.anime.AnimeLibraryContent
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.model.LibraryDisplayMode

class AnimeLibraryScreenTest : ScreenTest() {

    private val anime = (1L..5L).map { item(Invented.libraryAnime(Invented.anime(it), seen = it * 2)) }

    private fun item(entry: LibraryAnime) = AnimeLibraryItem(
        libraryAnime = entry,
        downloadCount = 1,
        unseenCount = entry.unseenCount,
        isLocal = false,
        sourceName = Invented.ANIME_SOURCE_NAME,
        sourceLanguage = "en",
        badges = AnimeLibraryItem.Badges(
            downloadCount = 1,
            unseenCount = entry.unseenCount,
            isLocal = false,
            sourceLanguage = "en",
        ),
    )

    private fun showLibrary(selection: List<LibraryAnime> = emptyList()) {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        show {
            AnimeLibraryContent(
                categories = listOf(Invented.category(0, "")),
                searchQuery = null,
                selection = selection,
                contentPadding = PaddingValues(),
                currentPage = { 0 },
                hasActiveFilters = false,
                showPageTabs = false,
                onChangeCurrentPage = {},
                onAnimeClicked = {},
                onContinueWatchingClicked = {},
                onToggleSelection = {},
                onToggleRangeSelection = {},
                onRefresh = { false },
                onGlobalSearchClicked = {},
                getNumberOfAnimeForCategory = { anime.size },
                getDisplayMode = { app.libraryPreferences.displayMode.asState(scope) },
                getColumnsForOrientation = { app.libraryPreferences.animePortraitColumns.asState(scope) },
                getAnimeLibraryForPage = { anime },
            )
        }
    }

    @Test
    fun `anime library grid`() {
        showLibrary()

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        snapshot("library/anime-grid")
    }

    @Test
    fun `anime library list`() {
        app.libraryPreferences.displayMode.set(LibraryDisplayMode.List)
        showLibrary()

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        snapshot("library/anime-list")
    }

    @Test
    fun `anime library selection`() {
        showLibrary(selection = anime.take(2).map { it.libraryAnime })

        compose.onNodeWithText(Invented.titles[1]).assertIsDisplayed()
        snapshot("library/anime-selection")
    }
}
