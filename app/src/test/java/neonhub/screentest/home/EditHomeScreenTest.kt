package neonhub.screentest.home

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import eu.kanade.tachiyomi.ui.home.rows.EditHomeScreen
import eu.kanade.tachiyomi.ui.home.rows.HomeContent
import eu.kanade.tachiyomi.ui.home.rows.HomeEditRow
import eu.kanade.tachiyomi.ui.home.rows.HomeRow
import eu.kanade.tachiyomi.ui.home.rows.HomeSuggestion
import eu.kanade.tachiyomi.ui.home.rows.NeonHomeViewModel
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.library.WithViewModels
import org.junit.Test
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowType
import tachiyomi.i18n.tail.TLMR

class EditHomeScreenTest : ScreenTest() {

    private val state = NeonHomeViewModel.State(
        content = HomeContent(
            banner = null,
            rows = listOf(
                HomeRow(HomeFakes.becauseSpec, becauseTitle = Invented.GALLERY_TITLE),
            ),
        ),
        editRows = listOf(
            HomeEditRow(HomeRowKeys.spec(HomeRowType.CONTINUE)),
            HomeEditRow(HomeRowKeys.spec(HomeRowType.BECAUSE)),
            HomeEditRow(HomeFakes.rowSpec(HomeRowType.POPULAR), sourceName = Invented.SOURCE_NAME),
            HomeEditRow(HomeFakes.rowSpec(HomeRowType.LATEST), sourceName = Invented.SOURCE_NAME),
        ),
        suggestions = listOf(
            HomeSuggestion.Author(
                spec = HomeRowKeys.spec(HomeRowType.PINNED_AUTHOR, HomeFakes.SOURCE, person = "Aki Toru"),
                sourceName = Invented.SOURCE_NAME,
                name = "Aki Toru",
                titleCount = 4,
            ),
        ),
    )

    private fun showEditHome() {
        val viewModel = HomeFakes.viewModel(state)
        show { WithViewModels(viewModel, HomeFakes.forYou()) { EditHomeScreen() } }
    }

    @Test
    fun `edit home`() {
        showEditHome()

        compose.onNodeWithText(string(TLMR.strings.home_your_rows)).assertIsDisplayed()
        snapshot("home/edit")
    }

    @Test
    fun `a very long gallery title stays on one line`() {
        showEditHome()

        // Shortened to its last name, then cut off instead of wrapping
        val title = compose.onNodeWithText("The Extremely Long Account", substring = true)
        title.assertIsDisplayed()
        val layout = title.textLayout()
        layout.lineCount shouldBe 1
        layout.isLineEllipsized(0).shouldBeTrue()
        compose.onNodeWithText("Moon Rabbit Workshop", substring = true).assertDoesNotExist()
        compose.onNodeWithText(string(TLMR.strings.home_because_rows)).assertIsDisplayed()
    }

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }
}
