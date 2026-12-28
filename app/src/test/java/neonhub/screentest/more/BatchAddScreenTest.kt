package neonhub.screentest.more

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import exh.gallery.EhImportScreen
import exh.gallery.EhImportViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import neonhub.screentest.ScreenTest
import neonhub.screentest.WithViewModel
import org.junit.Test
import tachiyomi.i18n.tail.TLMR

class BatchAddScreenTest : ScreenTest() {

    private fun showBatchAdd(state: EhImportViewModel.State) {
        val viewModel = mockk<EhImportViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(state)
            every { exhPreferences } returns app.exhPreferences
            every { parse(any()) } returns emptyList()
        }
        show { WithViewModel(viewModel) { EhImportScreen() } }
    }

    @Test
    fun `batch add`() {
        showBatchAdd(EhImportViewModel.State())

        compose.onNodeWithText(string(TLMR.strings.batch_add_links)).assertIsDisplayed()
        snapshot("more/batch-add")
    }

    @Test
    fun `batch add with results`() {
        showBatchAdd(
            EhImportViewModel.State(
                total = 3,
                results = listOf(
                    EhImportViewModel.Result("https://gallery.invalid/1", EhImportViewModel.Status.ADDED),
                    EhImportViewModel.Result("https://gallery.invalid/2", EhImportViewModel.Status.PRESENT),
                    EhImportViewModel.Result("not a link", EhImportViewModel.Status.INVALID),
                ),
            ),
        )

        compose.onNodeWithText(string(TLMR.strings.batch_add_added)).assertIsDisplayed()
        snapshot("more/batch-add-results")
    }
}
