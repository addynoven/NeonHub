package neonhub.screentest.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.domain.extension.manga.interactor.MangaExtensionSourceItem
import eu.kanade.presentation.browse.anime.AnimeExtensionScreen
import eu.kanade.presentation.browse.manga.MangaExtensionDetailsScreen
import eu.kanade.presentation.browse.manga.MangaExtensionFilterScreen
import eu.kanade.presentation.browse.manga.MangaExtensionScreen
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionFilterState
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.details.MangaExtensionDetailsViewModel
import io.mockk.every
import io.mockk.mockk
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Before
import org.junit.Test
import tachiyomi.i18n.MR

class ExtensionsScreenTest : ScreenTest() {

    @Before
    fun extensions() = app.stubExtensionManagers()

    @Test
    fun `manga extensions`() {
        val state = MangaExtensionsViewModel.State(
            isLoading = false,
            updates = 1,
            items = mapOf(
                MangaExtensionUiModel.Header.Resource(MR.strings.ext_updates_pending) to listOf(
                    MangaExtensionUiModel.Item(
                        Invented.mangaExtension("Tidewater Library", hasUpdate = true),
                        InstallStep.Idle,
                    ),
                ),
                MangaExtensionUiModel.Header.Resource(MR.strings.ext_installed) to listOf(
                    MangaExtensionUiModel.Item(Invented.mangaExtension(), InstallStep.Idle),
                ),
            ),
        )
        show {
            MangaExtensionScreen(
                state = state,
                contentPadding = PaddingValues(),
                searchQuery = null,
                onLongClickItem = {},
                onClickItemCancel = {},
                onOpenWebView = {},
                onInstallExtension = {},
                onUninstallExtension = {},
                onUpdateExtension = {},
                onTrustExtension = {},
                onOpenExtension = {},
                onClickUpdateAll = {},
                onRefresh = {},
            )
        }

        compose.onNodeWithText("Tidewater Library").assertExists()
        snapshot("browse/extensions-manga")
    }

    @Test
    fun `anime extensions`() {
        val state = AnimeExtensionsViewModel.State(
            isLoading = false,
            updates = 1,
            items = mapOf(
                AnimeExtensionUiModel.Header.Resource(MR.strings.ext_updates_pending) to listOf(
                    AnimeExtensionUiModel.Item(
                        Invented.animeExtension("Harbor Screenings", hasUpdate = true),
                        InstallStep.Idle,
                    ),
                ),
                AnimeExtensionUiModel.Header.Resource(MR.strings.ext_installed) to listOf(
                    AnimeExtensionUiModel.Item(Invented.animeExtension(), InstallStep.Idle),
                ),
            ),
        )
        show {
            AnimeExtensionScreen(
                state = state,
                contentPadding = PaddingValues(),
                searchQuery = null,
                onLongClickItem = {},
                onClickItemCancel = {},
                onOpenWebView = {},
                onInstallExtension = {},
                onUninstallExtension = {},
                onUpdateExtension = {},
                onTrustExtension = {},
                onOpenExtension = {},
                onClickUpdateAll = {},
                onRefresh = {},
            )
        }

        compose.onNodeWithText("Harbor Screenings").assertExists()
        snapshot("browse/extensions-anime")
    }

    @Test
    fun `extension details`() {
        val source = mockk<CatalogueSource>(relaxed = true) {
            every { id } returns Invented.MANGA_SOURCE
            every { name } returns Invented.SOURCE_NAME
            every { lang } returns "en"
        }
        val state = MangaExtensionDetailsViewModel.State.Success(
            extension = Invented.mangaExtension(),
            isIncognito = false,
            sources = listOf(MangaExtensionSourceItem(source, enabled = true, labelAsName = false)),
        )
        show {
            MangaExtensionDetailsScreen(
                navigateUp = {},
                state = state,
                onClickSourcePreferences = {},
                onClickEnableAll = {},
                onClickDisableAll = {},
                onClickClearCookies = {},
                onClickUninstall = {},
                onClickSource = {},
                onClickIncognito = {},
            )
        }

        compose.onAllNodesWithText(Invented.SOURCE_NAME)[0].assertExists()
        snapshot("browse/extension-details")
    }

    @Test
    fun `extension language filter`() {
        val state = MangaExtensionFilterState.Success(languages = listOf("en", "fr"), enabledLanguages = setOf("en"))
        show { MangaExtensionFilterScreen(navigateUp = {}, state = state, onClickToggle = {}) }

        compose.onNodeWithText("English").assertExists()
        snapshot("browse/extension-filter")
    }
}
