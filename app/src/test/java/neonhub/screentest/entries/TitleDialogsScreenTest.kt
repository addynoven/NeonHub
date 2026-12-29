package neonhub.screentest.entries

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.entries.MergeEntryDialog
import eu.kanade.presentation.entries.anime.DuplicateAnimeDialog
import eu.kanade.presentation.entries.anime.EpisodeSettingsDialog
import eu.kanade.presentation.entries.manga.ChapterSettingsDialog
import eu.kanade.presentation.entries.manga.DuplicateMangaDialog
import eu.kanade.presentation.entries.manga.components.MangaCoverDialog
import eu.kanade.tachiyomi.ui.entries.manga.EditMangaDialog
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Ignore
import org.junit.Test
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR

/** The sheets and dialogs of the title pages. */
class TitleDialogsScreenTest : ScreenTest() {

    private val manga = Invented.manga()
    private val copy = Invented.manga(id = 11, title = Invented.titles[0])

    @Test
    fun `chapter filter sheet`() {
        show {
            ChapterSettingsDialog(
                onDismissRequest = {},
                manga = manga,
                onDownloadFilterChanged = {},
                onUnreadFilterChanged = {},
                onBookmarkedFilterChanged = {},
                scanlatorFilterActive = false,
                onScanlatorFilterClicked = {},
                onSortModeChanged = {},
                onDisplayModeChanged = {},
                onSetAsDefault = {},
                onResetToDefault = {},
            )
        }

        compose.onNodeWithText(string(MR.strings.action_filter_unread)).assertIsDisplayed()
        snapshot("entries/chapter-filter", wholeScreen = true)
    }

    @Test
    fun `episode filter sheet`() {
        show {
            EpisodeSettingsDialog(
                onDismissRequest = {},
                anime = Invented.anime(),
                onDownloadFilterChanged = {},
                onUnseenFilterChanged = {},
                onBookmarkedFilterChanged = {},
                onFillermarkedFilterChanged = {},
                onSortModeChanged = {},
                onDisplayModeChanged = {},
                onShowPreviewsEnabled = {},
                onShowSummariesEnabled = {},
                onSetAsDefault = {},
            )
        }

        compose.onNodeWithText(string(MR.strings.action_filter)).assertIsDisplayed()
        snapshot("entries/episode-filter", wholeScreen = true)
    }

    @Test
    fun `possible duplicate manga`() {
        every { app.graph.getDuplicateLibraryManga } returns mockk { coEvery { await(any()) } returns listOf(copy) }
        every { app.graph.getLibraryManga } returns mockk { coEvery { await() } returns emptyList() }
        coEvery { app.mangaSourceManager.getOrStub(any()) } returns
            StubMangaSource(Invented.MANGA_SOURCE, "en", Invented.SOURCE_NAME)
        show {
            DuplicateMangaDialog(
                manga = manga,
                onOpenDuplicate = {},
                onDismissRequest = {},
                onConfirm = {},
                onOpenManga = {},
                onMigrate = {},
            )
        }

        compose.onNodeWithText(string(MR.strings.confirm_add_duplicate_manga)).assertIsDisplayed()
        compose.onNodeWithText(Invented.SOURCE_NAME).assertIsDisplayed()
        snapshot("entries/duplicate-manga", wholeScreen = true)
    }

    @Test
    fun `possible duplicate anime`() {
        val anime = Invented.anime()
        val other = Invented.anime(id = 11, title = Invented.titles[0])
        every { app.graph.getDuplicateLibraryAnime } returns mockk { coEvery { await(any()) } returns listOf(other) }
        every { app.graph.getLibraryAnime } returns mockk { coEvery { await() } returns emptyList() }
        coEvery { app.animeSourceManager.getOrStub(any()) } returns
            StubAnimeSource(Invented.ANIME_SOURCE, "en", Invented.ANIME_SOURCE_NAME)
        show {
            DuplicateAnimeDialog(
                anime = anime,
                onOpenDuplicate = {},
                onDismissRequest = {},
                onConfirm = {},
                onOpenAnime = {},
                onMigrate = {},
            )
        }

        compose.onNodeWithText(Invented.ANIME_SOURCE_NAME).assertIsDisplayed()
        snapshot("entries/duplicate-anime", wholeScreen = true)
    }

    @Test
    @Ignore("Robolectric limit: a window with a text field never becomes idle, so this dialog cannot be drawn")
    fun `merge dialog`() {
        val library = (1L..4L).map { Invented.libraryManga(Invented.manga(it)) }
        every { app.graph.getLibraryManga } returns mockk { every { subscribe() } returns flowOf(library) }
        show { MergeEntryDialog(entryId = 1, isManga = true, onDismissRequest = {}) }

        compose.onNodeWithText(string(TLMR.strings.action_merge)).assertIsDisplayed()
        compose.onNodeWithText(Invented.titles[1]).assertIsDisplayed()
        snapshot("entries/merge", wholeScreen = true)
    }

    @Test
    fun `edit info dialog`() {
        show { EditMangaDialog(manga = manga, onDismissRequest = {}, onPositiveClick = { _, _, _, _, _, _ -> }) }

        compose.onNodeWithText(app.getString(android.R.string.cancel)).assertIsDisplayed()
        snapshot("entries/edit-info", wholeScreen = true)
    }

    @Test
    fun `cover dialog`() {
        show {
            MangaCoverDialog(
                manga = manga,
                isCustomCover = false,
                snackbarHostState = remember { SnackbarHostState() },
                onShareClick = {},
                onSaveClick = {},
                onEditClick = {},
                onDismissRequest = {},
            )
        }

        compose.onNodeWithContentDescription(string(MR.strings.action_close)).assertIsDisplayed()
        snapshot("entries/cover", wholeScreen = true)
    }
}
