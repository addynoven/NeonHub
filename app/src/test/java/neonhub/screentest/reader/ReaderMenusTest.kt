package neonhub.screentest.reader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.reader.ChapterListDialog
import eu.kanade.presentation.reader.ReaderError
import eu.kanade.presentation.reader.ReaderPageActionsDialog
import eu.kanade.presentation.reader.appbars.ReaderAppBars
import eu.kanade.presentation.reader.components.ChapterNavigatorType
import eu.kanade.tachiyomi.ui.reader.chapter.ReaderChapterItem
import eu.kanade.tachiyomi.ui.reader.setting.ReaderBottomButton
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.i18n.MR

/** The reader's menus. The pages themselves are drawn by views that only a phone runs. */
class ReaderMenusTest : ScreenTest() {

    @Test
    fun `reader bars`() {
        show {
            ReaderAppBars(
                visible = true,
                fullscreen = true,
                mangaTitle = Invented.titles[0],
                chapterTitle = "Chapter 3",
                navigateUp = {},
                onClickTopAppBar = {},
                bookmarked = false,
                onToggleBookmarked = {},
                onOpenInWebView = {},
                onOpenInBrowser = {},
                onShare = {},
                onSharePage = {},
                chapterNavigatorType = ChapterNavigatorType.HORIZONTAL_LTR,
                verticalNavigatorHeight = 0.7f,
                onNextChapter = {},
                enabledNext = true,
                onPreviousChapter = {},
                enabledPrevious = true,
                currentPage = 7,
                totalPages = 24,
                onPageIndexChange = {},
                onPageIndexChangeFinished = {},
                readingMode = ReadingMode.LEFT_TO_RIGHT,
                onClickReadingMode = {},
                orientation = ReaderOrientation.FREE,
                onClickOrientation = {},
                cropEnabled = false,
                onClickCropBorder = {},
                onClickSettings = {},
                onClickChapterList = {},
                showExhTools = false,
                isExhToolsVisible = false,
                onSetExhUtilsVisibility = {},
                isAutoScroll = false,
                isAutoScrollEnabled = false,
                onToggleAutoscroll = {},
                autoScrollFrequency = "3.0",
                onSetAutoScrollFrequency = {},
                onClickAutoScrollHelp = {},
                onClickRetryAll = {},
                onClickRetryAllHelp = {},
                currentPageText = "7",
                enabledButtons = ReaderBottomButton.entries.map { it.value }.toSet(),
                dualPageSplitEnabled = false,
                doublePages = false,
                onClickPageLayout = {},
                onClickShiftPage = {},
            )
        }

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        snapshot("reader/bars")
    }

    @Test
    fun `chapter list`() {
        fixToday()
        val manga = Invented.manga()
        val chapters = Invented.chapters(count = 5)
            .map { ReaderChapterItem(it, manga, isCurrent = it.chapterNumber == 3.0) }
            .toImmutableList()
        show {
            ChapterListDialog(
                onDismissRequest = {},
                chapters = chapters,
                onClickChapter = {},
                onBookmark = {},
                downloadQueue = MutableStateFlow(emptyList()),
                downloadProgress = { emptyFlow() },
                isDownloaded = { it.chapter.chapterNumber == 2.0 },
                onDownloadAction = { _, _ -> },
            )
        }

        compose.onNodeWithText("Chapter 3").assertIsDisplayed()
        snapshot("reader/chapter-list", wholeScreen = true)
    }

    @Test
    fun `page actions`() {
        show {
            ReaderPageActionsDialog(
                onDismissRequest = {},
                onSetAsCover = {},
                onShare = { _, _ -> },
                onSave = {},
                onShareCombined = {},
                onSaveCombined = {},
                hasExtraPage = false,
            )
        }

        compose.onNodeWithText(string(MR.strings.action_share)).assertIsDisplayed()
        snapshot("reader/page-actions", wholeScreen = true)
    }

    @Test
    fun `page failed to load`() {
        show { ReaderError(message = "Could not load page 7", onRetry = {}, onOpenInWebView = {}) }

        compose.onNodeWithText(string(MR.strings.action_retry)).assertIsDisplayed()
        snapshot("reader/page-error")
    }
}
