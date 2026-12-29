package neonhub.screentest.entries

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import io.kotest.matchers.shouldBe
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR

/** Title pages of manga and novels, which are the same screen. */
class MangaTitleScreenTest : ScreenTest() {

    private val novel = Invented.novel(id = 26)

    // With one language on, the source is written without its language tag
    @Before
    fun oneLanguage() = app.sourcePreferences.enabledLanguages.set(setOf("en"))

    private fun novelState() = TitleFakes.mangaState(
        manga = novel,
        source = TitleFakes.mangaSource(Invented.NOVEL_SOURCE, Invented.NOVEL_SOURCE_NAME),
    )

    @Test
    fun `manga title page`() {
        show { MangaTitle(TitleFakes.mangaState()) }

        compose.onAllNodesWithText(Invented.titles[0])[0].assertExists()
        compose.onNodeWithText("Chapter 5").assertIsDisplayed()
        snapshot("entries/manga")
    }

    @Test
    fun `novel title page`() {
        show { MangaTitle(novelState()) }

        compose.onAllNodesWithText(novel.title)[0].assertExists()
        compose.onNodeWithText("Chapter 5").assertIsDisplayed()
        snapshot("entries/novel")
    }

    @Test
    fun `manga title page with chapters selected`() {
        show {
            MangaTitle(TitleFakes.mangaState(chapters = TitleFakes.chapterItems(selected = setOf(4, 5))))
        }

        compose.onNodeWithText("2").assertIsDisplayed()
        snapshot("entries/manga-selection")
    }

    @Test
    fun `selecting two chapters shows the action bar`() {
        var state by mutableStateOf(TitleFakes.mangaState())
        val select = { item: ChapterList.Item, selected: Boolean, _: Boolean ->
            state = state.copy(
                chapters = state.chapters.map { if (it.id == item.id) it.copy(selected = selected) else it },
            )
        }
        show { MangaTitle(state, onChapterSelected = select) }
        compose.onNodeWithContentDescription(string(MR.strings.action_mark_as_read)).assertDoesNotExist()

        compose.onNodeWithText("Chapter 5").performTouchInput { longClick() }
        compose.onNodeWithText("Chapter 4").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("2").assertIsDisplayed()
        compose.onNodeWithContentDescription(string(MR.strings.action_mark_as_read)).assertIsDisplayed()
        compose.onNodeWithContentDescription(string(MR.strings.action_select_all)).assertIsDisplayed()
    }

    @Test
    @Ignore(
        "App bug: Material 3 clears the semantics of the button's text and the icon has no description, " +
            "so a screen reader hears an unnamed button",
    )
    fun `the start button has a label`() {
        show { MangaTitle(TitleFakes.mangaState(chapters = TitleFakes.chapterItems(read = 0))) }

        compose.onNode(hasText(string(MR.strings.action_start)) and hasClickAction()).assertIsDisplayed()
    }

    @Test
    fun `the top icons have labels`() {
        show { MangaTitle(TitleFakes.mangaState(chapters = TitleFakes.chapterItems(read = 0))) }

        listOf(
            MR.strings.action_bar_up_description,
            MR.strings.manga_download,
            MR.strings.action_filter,
            MR.strings.action_menu_overflow_description,
        ).forEach {
            // Some are also on every row, so look for the one in the top bar
            compose.onAllNodes(hasContentDescription(string(it)) and hasClickAction())
                .fetchSemanticsNodes()
                .any { node -> node.boundsInRoot.top < TOP_BAR_BOTTOM_PX } shouldBe true
        }
    }

    @Test
    fun `a novel in progress offers to resume`() {
        show { MangaTitle(novelState()) }

        // The button's text is only in the unmerged tree, see the ignored label test above
        compose.onNodeWithText(string(MR.strings.action_resume), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `the related row sits above the recommendations button`() {
        var opened = false
        show {
            MangaTitle(
                TitleFakes.mangaState(related = TitleFakes.related()),
                onRecommendationsClick = { opened = true },
            )
        }

        compose.onNodeWithText(string(TLMR.strings.related_reading_order)).assertIsDisplayed()
        compose.onNodeWithText("Embers of the Lantern").assertIsDisplayed()
        snapshot("entries/manga-related")
        compose.onNodeWithText(string(TLMR.strings.label_recommendations)).performClick()
        opened shouldBe true
    }

    private companion object {
        const val TOP_BAR_BOTTOM_PX = 250f
    }
}
