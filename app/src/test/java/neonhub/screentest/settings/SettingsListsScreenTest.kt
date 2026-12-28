package neonhub.screentest.settings

import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoreScreenState
import eu.kanade.presentation.more.settings.screen.browse.components.ExtensionStoresScreen
import eu.kanade.presentation.more.settings.screen.player.custombutton.CustomButtonScreenState
import eu.kanade.presentation.more.settings.screen.player.custombutton.components.CustomButtonScreen
import eu.kanade.presentation.more.settings.screen.player.editor.EditorListItem
import eu.kanade.presentation.more.settings.screen.player.editor.EditorListType
import eu.kanade.presentation.more.settings.screen.player.editor.EditorScreenState
import eu.kanade.presentation.more.settings.screen.player.editor.components.EditorScreen
import kotlinx.collections.immutable.persistentListOf
import mihon.domain.extension.model.ExtensionStore
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.domain.custombuttons.model.CustomButton

class SettingsListsScreenTest : ScreenTest() {

    private fun store(name: String, discord: String?) = ExtensionStore(
        indexUrl = "https://${name.filter(Char::isLetter).lowercase()}.invalid/index.min.json",
        name = name,
        badgeLabel = name.take(2),
        signingKey = "invented",
        contact = ExtensionStore.Contact(website = "https://store.invalid", discord = discord),
        isLegacy = false,
    )

    @Test
    fun `extension stores`() {
        val state = ExtensionStoreScreenState.Success(
            stores = listOf(store("Harbor Shelf", "https://chat.invalid"), store("Lantern Shelf", null)),
        )
        show {
            ExtensionStoresScreen(
                state = state,
                onClickCreate = {},
                onCopy = {},
                onOpenWebsite = {},
                onOpenDiscord = {},
                onClickDelete = {},
                onClickEnable = {},
                onClickDisable = {},
                onClickRefresh = {},
                navigateUp = {},
            )
        }

        compose.onNodeWithText("Harbor Shelf").assertExists()
        snapshot("settings/extension-stores")
    }

    @Test
    fun `custom buttons`() {
        val state = CustomButtonScreenState.Success(
            customButtons = persistentListOf(
                button(1, "Skip the Lantern", favorite = true),
                button(2, "Louder Rain", favorite = false),
            ),
        )
        show {
            CustomButtonScreen(
                state = state,
                onClickFAQ = {},
                onClickCreate = {},
                onClickPrimary = {},
                onClickEdit = {},
                onClickDelete = {},
                onChangeOrder = { _, _ -> },
                navigateUp = {},
            )
        }

        compose.onNodeWithText("Skip the Lantern").assertExists()
        snapshot("settings/custom-buttons")
    }

    private fun button(id: Long, name: String, favorite: Boolean) = CustomButton(
        id = id,
        name = name,
        isFavorite = favorite,
        sortIndex = id,
        content = "",
        longPressContent = "",
        onStartup = "",
    )

    @Test
    fun `player editor`() {
        val state = EditorScreenState.Success(
            editorListItems = listOf(
                EditorListItem("skip-recap.lua", "2 kB", "14 Mar 2026"),
                EditorListItem("night-colours.lua", "1 kB", "2 Mar 2026"),
            ),
        )
        show {
            EditorScreen(
                state = state,
                selectedType = EditorListType.SCRIPTS,
                onSelectType = {},
                onClickItem = {},
                onRenameItem = {},
                onDeleteItem = {},
                onClickAdd = {},
                navigateUp = {},
            )
        }

        compose.onNodeWithText("skip-recap.lua").assertExists()
        snapshot("settings/player-editor")
    }
}
