package neonhub.screentest.more

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.category.AnimeCategoryScreen
import eu.kanade.presentation.category.MangaCategoryScreen
import eu.kanade.presentation.category.components.CategoryCreateDialog
import eu.kanade.presentation.category.components.CategoryDeleteDialog
import eu.kanade.presentation.category.components.CategoryRenameDialog
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.tachiyomi.ui.category.anime.AnimeCategoryScreenState
import eu.kanade.tachiyomi.ui.category.manga.MangaCategoryScreenState
import kotlinx.collections.immutable.persistentListOf
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Ignore
import org.junit.Test
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.i18n.MR

class CategoriesScreenTest : ScreenTest() {

    private val categories = persistentListOf(
        Invented.category(1, "Reading"),
        Invented.category(2, "Finished"),
        Invented.category(3, "Put aside", hidden = true),
    )

    @Test
    fun `manga categories`() {
        show {
            MangaCategoryScreen(
                state = MangaCategoryScreenState.Success(categories),
                onClickCreate = {},
                onClickRename = {},
                onClickHide = {},
                onClickSecret = {},
                onClickDelete = {},
                onChangeOrder = { _, _ -> },
            )
        }

        compose.onNodeWithText("Reading").assertIsDisplayed()
        snapshot("more/categories-manga")
    }

    @Test
    fun `anime categories`() {
        show {
            AnimeCategoryScreen(
                state = AnimeCategoryScreenState.Success(categories),
                onClickCreate = {},
                onClickRename = {},
                onClickHide = {},
                onClickSecret = {},
                onClickDelete = {},
                onChangeOrder = { _, _ -> },
            )
        }

        compose.onNodeWithText("Finished").assertIsDisplayed()
        snapshot("more/categories-anime")
    }

    private fun dialog(name: String, text: String, content: @Composable () -> Unit) {
        show(content)

        compose.onNodeWithText(text).assertIsDisplayed()
        snapshot("more/category-$name", wholeScreen = true)
    }

    @Test
    @Ignore("Robolectric limit: a window with a text field never becomes idle, so this dialog cannot be drawn")
    fun `create category`() = dialog("create", string(MR.strings.action_add_category)) {
        CategoryCreateDialog(onDismissRequest = {}, onCreate = {}, categories = listOf("Reading"))
    }

    @Test
    @Ignore("Robolectric limit: a window with a text field never becomes idle, so this dialog cannot be drawn")
    fun `rename category`() = dialog("rename", string(MR.strings.action_rename_category)) {
        CategoryRenameDialog(
            onDismissRequest = {},
            onRename = {},
            categories = listOf("Reading", "Finished"),
            category = "Reading",
        )
    }

    @Test
    fun `delete category`() = dialog("delete", string(MR.strings.delete_category)) {
        CategoryDeleteDialog(onDismissRequest = {}, onDelete = {}, category = "Reading")
    }

    @Test
    fun `move to categories`() = dialog("move", string(MR.strings.action_move_category)) {
        ChangeCategoryDialog(
            initialSelection = listOf(
                CheckboxState.State.Checked(categories[0]),
                CheckboxState.State.None(categories[1]),
            ),
            onDismissRequest = {},
            onEditCategories = {},
            onConfirm = { _, _ -> },
        )
    }
}
