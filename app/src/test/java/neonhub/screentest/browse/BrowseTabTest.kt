package neonhub.screentest.browse

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEventBus
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import eu.kanade.presentation.browse.anime.AnimeSourceUiModel
import eu.kanade.presentation.browse.manga.MangaSourceUiModel
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.MigrateAnimeSourceViewModel
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesViewModel
import eu.kanade.tachiyomi.ui.browse.feed.FeedScreenModel
import eu.kanade.tachiyomi.ui.browse.feed.FeedScreenState
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsViewModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.MigrateMangaSourceViewModel
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesViewModel
import eu.kanade.tachiyomi.ui.browse.novel.NovelPluginsState
import eu.kanade.tachiyomi.ui.browse.novel.NovelPluginsViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Before
import org.junit.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.tail.TLMR

/** Browse's tabs and its Watch / Read switch, with every view model the tabs ask for faked. */
class BrowseTabTest : ScreenTest() {

    @Before
    fun extensions() = app.stubExtensionManagers()

    private fun viewModels(): List<ViewModel> = listOf(
        mockk<MangaExtensionsViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(MangaExtensionsViewModel.State(isLoading = false))
            every { updatesCount } returns MutableStateFlow(0)
            every { searchQuery } returns MutableStateFlow<String?>(null)
        },
        mockk<AnimeExtensionsViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(AnimeExtensionsViewModel.State(isLoading = false))
            every { updatesCount } returns MutableStateFlow(0)
            every { searchQuery } returns MutableStateFlow<String?>(null)
        },
        mockk<FeedScreenModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(FeedScreenState(items = emptyList()))
            every { events } returns emptyFlow()
        },
        mockk<MangaSourcesViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(
                MangaSourcesViewModel.State(
                    isLoading = false,
                    items = listOf(MangaSourceUiModel.Item(Invented.mangaSource())),
                ),
            )
            every { events } returns emptyFlow()
        },
        mockk<AnimeSourcesViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(
                AnimeSourcesViewModel.State(
                    isLoading = false,
                    items = persistentListOf(AnimeSourceUiModel.Item(Invented.animeSource())),
                ),
            )
            every { events } returns emptyFlow()
        },
        mockk<NovelPluginsViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(NovelPluginsState())
        },
        mockk<MigrateAnimeSourceViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(
                MigrateAnimeSourceViewModel.State(isLoading = false),
            )
            every { channel } returns emptyFlow()
        },
        mockk<MigrateMangaSourceViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(
                MigrateMangaSourceViewModel.State(isLoading = false),
            )
            every { channel } returns emptyFlow()
        },
    )

    /** One store holding all of [viewModels], each found by its class. */
    private fun ownerOfAll(viewModels: List<ViewModel>): ViewModelStoreOwner {
        val owner = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                viewModels.first { modelClass.isInstance(it) } as T
        }
        val provider = ViewModelProvider(owner, factory)
        listOf(
            MangaExtensionsViewModel::class.java,
            AnimeExtensionsViewModel::class.java,
            FeedScreenModel::class.java,
            MangaSourcesViewModel::class.java,
            AnimeSourcesViewModel::class.java,
            NovelPluginsViewModel::class.java,
            MigrateAnimeSourceViewModel::class.java,
            MigrateMangaSourceViewModel::class.java,
        ).forEach { provider[it] }
        return owner
    }

    private fun showBrowse() {
        val owner = ownerOfAll(viewModels())
        val bus = ResultEventBus()
        show {
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                LocalMetroViewModelFactory provides mockk(),
                LocalResultEventBus.provides(bus),
            ) {
                BrowseTab()
            }
        }
    }

    @Test
    fun `the tabs switch`() {
        showBrowse()

        listOf(TLMR.strings.feed, MR.strings.label_extensions, MR.strings.label_migration, MR.strings.label_sources)
            .forEach { title ->
                compose.onNodeWithText(string(title)).performScrollTo().performClick()
                compose.onNodeWithText(string(title)).assertIsSelected()
            }
    }

    @Test
    fun `the manga chip shows the manga sources`() {
        showBrowse()
        compose.onNodeWithText(Invented.ANIME_SOURCE_NAME).assertExists()

        compose.onNodeWithText(string(AYMR.strings.label_manga)).performClick()

        compose.onNodeWithText(Invented.SOURCE_NAME).assertExists()
    }
}
