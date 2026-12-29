package neonhub.screentest.entries

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import eu.kanade.presentation.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaViewModel
import tachiyomi.domain.library.service.LibraryPreferences

/** The manga and novel title page with nothing behind its buttons except what a test asks to hear about. */
@Composable
fun MangaTitle(
    state: MangaViewModel.State.Success,
    onChapterSelected: (ChapterList.Item, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onRecommendationsClick: () -> Unit = {},
) {
    MangaScreen(
        state = state,
        snackbarHostState = remember { SnackbarHostState() },
        nextUpdate = null,
        isTabletUi = false,
        chapterSwipeStartAction = LibraryPreferences.ChapterSwipeAction.ToggleRead,
        chapterSwipeEndAction = LibraryPreferences.ChapterSwipeAction.ToggleBookmark,
        navigateUp = {},
        onChapterClicked = {},
        onDownloadChapter = { _, _ -> },
        onAddToLibraryClicked = {},
        onWebViewClicked = {},
        onWebViewLongClicked = {},
        onTrackingClicked = {},
        onTagSearch = {},
        onFilterButtonClicked = {},
        onRefresh = {},
        onContinueReading = {},
        onSearch = { _, _ -> },
        onCoverClicked = {},
        onShareClicked = {},
        onDownloadActionClicked = {},
        onEditCategoryClicked = {},
        onEditFetchIntervalClicked = {},
        onMigrateClicked = {},
        onEditNotesClicked = {},
        onGalleryInfoClicked = null,
        onEditInfoClicked = {},
        onRelatedMangasScreenClick = onRecommendationsClick,
        onRelatedMangaClick = {},
        onRelatedMangaLongClick = {},
        onRelatedMediaClick = {},
        onRelatedMediaLongClick = {},
        onRefreshRelatedClick = {},
        onMultiBookmarkClicked = { _, _ -> },
        onMultiMarkAsReadClicked = { _, _ -> },
        onMarkPreviousAsReadClicked = {},
        onMultiDeleteClicked = {},
        onSetDateClicked = {},
        onChapterSwipe = { _, _ -> },
        onChapterSelected = onChapterSelected,
        onAllChapterSelected = {},
        onInvertSelection = {},
    )
}
