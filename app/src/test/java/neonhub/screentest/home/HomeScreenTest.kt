package neonhub.screentest.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.tachiyomi.ui.home.rows.HomeContent
import eu.kanade.tachiyomi.ui.home.rows.HomeRow
import eu.kanade.tachiyomi.ui.home.rows.NeonHomeScreen
import eu.kanade.tachiyomi.ui.home.rows.NeonHomeViewModel
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.library.WithViewModels
import org.junit.Test
import tachiyomi.domain.home.HomeRowType
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR

class HomeScreenTest : ScreenTest() {

    private fun showHome(state: NeonHomeViewModel.State) {
        val viewModel = HomeFakes.viewModel(state)
        show { WithViewModels(viewModel, HomeFakes.forYou()) { NeonHomeScreen() } }
    }

    @Test
    fun `home with a banner and rows`() {
        showHome(NeonHomeViewModel.State(content = HomeFakes.content))

        compose.onAllNodesWithText(Invented.titles[0])[0].assertIsDisplayed()
        snapshot("home/filled")
    }

    @Test
    fun `home with nothing yet`() {
        showHome(NeonHomeViewModel.State(content = HomeContent(null, emptyList())))

        compose.onNodeWithText(string(TLMR.strings.home_add_row)).assertIsDisplayed()
        compose.onNodeWithText(string(MR.strings.browse)).assertIsDisplayed()
        compose.onNodeWithText(string(TLMR.strings.home_for_you)).assertDoesNotExist()
        snapshot("home/empty")
    }

    @Test
    fun `history keeps the For you part when there is no row`() {
        showHome(NeonHomeViewModel.State(content = HomeContent(HomeFakes.banner, emptyList())))

        compose.onNodeWithText(string(TLMR.strings.home_for_you)).assertIsDisplayed()
    }

    @Test
    fun `home while rows load and fail`() {
        val failing = HomeFakes.rowSpec(HomeRowType.POPULAR)
        showHome(
            NeonHomeViewModel.State(
                content = HomeContent(
                    banner = null,
                    rows = listOf(
                        HomeRow(failing, sourceName = Invented.SOURCE_NAME, cards = null),
                        HomeRow(
                            HomeFakes.rowSpec(HomeRowType.LATEST),
                            sourceName = Invented.SOURCE_NAME,
                            cards = null,
                        ),
                    ),
                ),
                failed = setOf(failing.key),
            ),
        )

        compose.onNodeWithText(string(TLMR.strings.home_row_failed)).assertIsDisplayed()
        snapshot("home/loading-and-failed")
    }
}
