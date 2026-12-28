package neonhub.screentest.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import eu.kanade.core.preference.asState
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibrarySettingsViewModel
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR

class MangaLibraryScreenTest : ScreenTest() {

    private val manga = (1L..4L).map { item(Invented.libraryManga(Invented.manga(it), read = it * 5)) }
    private val novel = item(Invented.libraryManga(Invented.novel(id = 26)))

    private val state = MutableStateFlow(
        MangaLibraryViewModel.State(
            isLoading = false,
            library = mapOf(Invented.category(0, "") to manga + novel),
        ),
    )

    private fun item(entry: LibraryManga) = MangaLibraryItem(
        libraryManga = entry,
        downloadCount = 5,
        unreadCount = entry.unreadCount,
        isLocal = false,
        sourceName = Invented.SOURCE_NAME,
        sourceLanguage = "en",
        badges = MangaLibraryItem.Badges(
            downloadCount = 5,
            unreadCount = entry.unreadCount,
            isLocal = false,
            sourceLanguage = "en",
        ),
    )

    private fun viewModel() = mockk<MangaLibraryViewModel>(relaxed = true) {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        every { this@mockk.state } returns this@MangaLibraryScreenTest.state
        every { activeCategoryIndex } returns 0
        every { getDisplayMode() } returns app.libraryPreferences.displayMode.asState(scope)
        every { getColumnsPreferenceForCurrentOrientation(any()) } returns
            app.libraryPreferences.mangaPortraitColumns.asState(scope)
        every { toggleSelection(any()) } answers { select(firstArg()) }
        every { toggleRangeSelection(any()) } answers { select(firstArg()) }
    }

    private fun select(entry: LibraryManga) = this.state.update {
        it.copy(selection = (it.selection + entry).toPersistentList())
    }

    private fun settingsViewModel(): MangaLibrarySettingsViewModel {
        val trackers = mockk<TrackerManager> {
            every { loggedInTrackers() } returns emptyList()
            every { loggedInTrackersFlow() } returns flowOf(emptyList())
        }
        return MangaLibrarySettingsViewModel(
            preferences = app.basePreferences,
            libraryPreferences = app.libraryPreferences,
            setMangaDisplayMode = mockk(),
            setSortModeForCategory = mockk(),
            trackerManager = trackers,
        )
    }

    private fun showLibrary() {
        val viewModel = viewModel()
        val settings = settingsViewModel()
        show { WithViewModels(viewModel, settings) { MangaLibraryTab() } }
    }

    private fun waitForText(text: String, shown: Boolean = true) {
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() == shown
        }
    }

    @Test
    fun `manga library grid`() {
        showLibrary()

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        compose.onNodeWithText(string(TLMR.strings.label_novels)).assertIsDisplayed()
        snapshot("library/manga-grid")
    }

    @Test
    fun `manga library list`() {
        app.libraryPreferences.displayMode.set(LibraryDisplayMode.List)
        showLibrary()

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        snapshot("library/manga-list")
    }

    @Test
    fun `novels tab of the library`() {
        showLibrary()

        compose.onNodeWithText(string(TLMR.strings.label_novels)).performClick()
        waitForText(Invented.titles[0], shown = false)

        compose.onNodeWithText(novel.manga.title).assertIsDisplayed()
        snapshot("library/novels-grid")
    }

    @Test
    fun `library with category tabs`() {
        state.value = state.value.copy(
            library = mapOf(
                Invented.category(1, "Reading") to manga,
                Invented.category(2, "Finished") to listOf(novel),
            ),
            showCategoryTabs = true,
            showMangaCount = true,
        )
        showLibrary()

        compose.onNodeWithText("Reading").assertIsDisplayed()
        compose.onNodeWithText("Finished").assertIsDisplayed()
        snapshot("library/manga-categories")
    }

    @Test
    fun `turning novels off hides them and on shows them`() {
        showLibrary()
        waitForText(novel.manga.title)

        app.modePreferences.showNovels.set(false)
        waitForText(novel.manga.title, shown = false)
        compose.onNodeWithText(string(TLMR.strings.label_novels)).assertDoesNotExist()
        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()

        app.modePreferences.showNovels.set(true)
        waitForText(novel.manga.title)
        compose.onNodeWithText(string(TLMR.strings.label_novels)).assertIsDisplayed()
    }

    @Test
    fun `selecting two titles shows the action bar`() {
        showLibrary()
        compose.onNodeWithContentDescription(string(MR.strings.action_move_category)).assertDoesNotExist()

        compose.onNodeWithText(Invented.titles[0]).performTouchInput { longClick() }
        compose.onNodeWithText(Invented.titles[1]).performClick()
        compose.waitForIdle()

        compose.onNodeWithText("2").assertIsDisplayed()
        compose.onNodeWithContentDescription(string(MR.strings.action_move_category)).assertIsDisplayed()
        compose.onNodeWithContentDescription(string(MR.strings.action_mark_as_read)).assertIsDisplayed()
        compose.onNodeWithContentDescription(string(MR.strings.action_select_all)).assertIsDisplayed()
    }

    @Test
    fun `two selected titles`() {
        state.value = state.value.copy(selection = manga.take(2).map { it.libraryManga }.toPersistentList())
        showLibrary()

        compose.onNodeWithText("2").assertIsDisplayed()
        snapshot("library/manga-selection")
    }

    @Test
    fun `filter and display sheets`() {
        state.value = state.value.copy(dialog = MangaLibraryViewModel.Dialog.SettingsSheet)
        showLibrary()

        compose.onNodeWithText(string(MR.strings.action_filter_unread)).assertIsDisplayed()
        snapshot("library/manga-filter-sheet", wholeScreen = true)

        compose.onNodeWithText(string(MR.strings.action_sort)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(string(MR.strings.action_sort_alpha)).assertIsDisplayed()
        snapshot("library/manga-sort-sheet", wholeScreen = true)

        compose.onNodeWithText(string(MR.strings.action_display)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(string(MR.strings.action_display_mode)).assertIsDisplayed()
        snapshot("library/manga-display-sheet", wholeScreen = true)
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
