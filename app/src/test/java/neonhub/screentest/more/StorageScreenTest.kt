package neonhub.screentest.more

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.more.storage.StorageItem
import eu.kanade.presentation.more.storage.StorageScreenContent
import eu.kanade.presentation.more.storage.StorageScreenState
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test

class StorageScreenTest : ScreenTest() {

    private val colors = listOf(Color(0xFF5C6BC0), Color(0xFF26A69A), Color(0xFFEF6C00))

    private fun showStorage(isManga: Boolean) {
        val all = Invented.category(0, "")
        show {
            StorageScreenContent(
                state = StorageScreenState.Success(
                    selectedCategory = all,
                    items = colors.mapIndexed { index, color ->
                        StorageItem(
                            id = index + 1L,
                            title = Invented.titles[index],
                            size = (3 - index) * 250_000_000L,
                            thumbnail = "fake://storage/$index",
                            entriesCount = 12 - index * 3,
                            color = color,
                        )
                    },
                    categories = listOf(all, Invented.category(1, "Reading")),
                ),
                isManga = isManga,
                contentPadding = PaddingValues(),
                onCategorySelected = {},
                onDelete = {},
            )
        }
    }

    @Test
    fun `manga storage`() {
        showStorage(isManga = true)

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        snapshot("more/storage-manga")
    }

    @Test
    fun `anime storage`() {
        showStorage(isManga = false)

        compose.onNodeWithText(Invented.titles[0]).assertIsDisplayed()
        snapshot("more/storage-anime")
    }
}
