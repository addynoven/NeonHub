package neonhub.screentest.more

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.tachiyomi.data.library.LibraryUpdateError
import eu.kanade.tachiyomi.ui.libraryupdateerror.LibraryUpdateErrorsScreen
import eu.kanade.tachiyomi.ui.libraryupdateerror.LibraryUpdateErrorsViewModel
import eu.kanade.tachiyomi.ui.libraryupdateerror.groupUpdateErrors
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.WithViewModel
import org.junit.Test

class UpdateErrorsScreenTest : ScreenTest() {

    private fun error(id: Long, message: String) = LibraryUpdateError(
        entryId = id,
        type = LibraryUpdateError.EntryType.MANGA,
        title = Invented.titles[id.toInt()],
        sourceId = Invented.MANGA_SOURCE,
        sourceName = Invented.SOURCE_NAME,
        thumbnailUrl = "fake://error/$id",
        coverLastModified = 0,
        message = message,
        time = Invented.NOW_MILLIS,
    )

    @Test
    fun `update errors grouped by message`() {
        val groups = groupUpdateErrors(
            listOf(
                error(1, "The source did not answer"),
                error(2, "The source did not answer"),
                error(3, "No chapters found"),
            ),
        )
        val viewModel = mockk<LibraryUpdateErrorsViewModel>(relaxed = true) {
            every { this@mockk.groups } returns MutableStateFlow(groups)
        }
        show { WithViewModel(viewModel) { LibraryUpdateErrorsScreen() } }

        compose.onNodeWithText("No chapters found", substring = true).assertIsDisplayed()
        compose.onNodeWithText(Invented.titles[1]).assertIsDisplayed()
        snapshot("more/update-errors")
    }
}
