package neonhub.screentest.browse

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEventBus
import androidx.paging.PagingData
import eu.kanade.presentation.browse.manga.MangaSourceFeedScreen
import eu.kanade.presentation.browse.manga.MangaSourceFeedUI
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.ui.browse.bulk.BulkFavoriteController
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceViewModel
import eu.kanade.tachiyomi.ui.browse.manga.source.feed.MangaSourceFeedState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.WithViewModel
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR

/** A source's own page: the grid with its chips and filter sheet, and the feed page. */
class SourcePageScreenTest : ScreenTest() {

    private class Genre(name: String, state: Boolean) : Filter.CheckBox(name, state)

    private class Order : Filter.Select<String>("Order", arrayOf("Popular", "Newest"))

    private val filters = FilterList(Filter.Header("Genres"), Genre("Fantasy", true), Genre("Mystery", false), Order())

    private val source = mockk<CatalogueSource>(relaxed = true) {
        every { id } returns Invented.MANGA_SOURCE
        every { name } returns Invented.SOURCE_NAME
        every { lang } returns "en"
        every { supportsLatest } returns true
    }

    private val titles = (1L..6L).map { Invented.manga(it, favorite = it == 2L) }

    @Before
    fun extensions() = app.stubExtensionManagers()

    private fun viewModel(dialog: BrowseMangaSourceViewModel.Dialog? = null): BrowseMangaSourceViewModel {
        val state = BrowseMangaSourceViewModel.State(
            listing = BrowseMangaSourceViewModel.Listing.Popular,
            source = source,
            filters = filters,
            dialog = dialog,
        )
        val bulk = BulkFavoriteController<Manga>(
            scope = CoroutineScope(Dispatchers.Unconfined),
            idOf = { it.id },
            isFavorite = { it.favorite },
            findDuplicates = { emptyList() },
            addToLibrary = {},
        )
        val page: Flow<PagingData<StateFlow<Manga>>> =
            flowOf(PagingData.from(titles.map<Manga, StateFlow<Manga>> { MutableStateFlow(it) }))
        return mockk(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(state)
            every { this@mockk.bulk } returns bulk
            every { mangaPagerFlowFlow } returns MutableStateFlow(page)
            every { displayMode } returns LibraryDisplayMode.ComfortableGrid
            every { getColumnsPreference(any()) } returns GridCells.Adaptive(128.dp)
            every { getColumnsPreferenceForCurrentOrientation(any()) } returns 0
        }
    }

    private fun showSource(viewModel: BrowseMangaSourceViewModel) {
        val bus = ResultEventBus()
        show {
            CompositionLocalProvider(LocalResultEventBus.provides(bus)) {
                WithViewModel(viewModel) { BrowseMangaSourceScreen(Invented.MANGA_SOURCE, null) }
            }
        }
    }

    @Test
    fun `source page`() {
        showSource(viewModel())

        compose.onNodeWithText(Invented.titles[0]).assertExists()
        snapshot("browse/source-page")
    }

    @Test
    fun `source page with the filter sheet`() {
        showSource(viewModel(BrowseMangaSourceViewModel.Dialog.Filter))

        compose.onNodeWithText("Mystery").assertExists()
        snapshot("browse/source-filter-sheet", wholeScreen = true)
    }

    @Test
    fun `the filter chip has a label and opens the filters`() {
        val viewModel = viewModel()
        showSource(viewModel)

        val chip = compose.onNodeWithText(string(MR.strings.action_filter))
        chip.assertIsDisplayed()
        chip.assertHasClickAction()
        chip.performClick()

        verify { viewModel.openFilterSheet() }
    }

    private fun showFeed() {
        val state = MangaSourceFeedState(
            source = source,
            items = persistentListOf(
                MangaSourceFeedUI.Latest(titles.take(3)),
                MangaSourceFeedUI.Browse(titles.drop(3)),
            ),
            filters = filters,
        )
        show {
            MangaSourceFeedScreen(
                name = Invented.SOURCE_NAME,
                state = state,
                onRefresh = {},
                onFabClick = {},
                onClickBrowse = {},
                onClickLatest = {},
                onClickSavedSearch = {},
                onLongClickFeed = { _, _, _ -> },
                onClickManga = {},
                onClickSearch = {},
                onSearchQueryChange = {},
                getMangaState = { remember(it) { mutableStateOf(it) } },
                navigateUp = {},
                onWebViewClick = null,
                onSourceSettingClick = null,
                onSortFeedClick = null,
            )
        }
    }

    @Test
    fun `source feed`() {
        showFeed()

        compose.onAllNodesWithText(Invented.SOURCE_NAME)[0].assertExists()
        snapshot("browse/source-feed")
    }

    @Test
    @Ignore(
        "App bug: Material 3 clears the semantics of the button's text and the icon has no description, " +
            "so a screen reader hears an unnamed button",
    )
    fun `the feed's filter button has a label`() {
        showFeed()

        compose.onNodeWithContentDescription(string(MR.strings.action_filter)).assertIsDisplayed()
    }
}
