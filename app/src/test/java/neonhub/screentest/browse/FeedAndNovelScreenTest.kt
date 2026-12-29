package neonhub.screentest.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.onAllNodesWithText
import eu.kanade.presentation.browse.FeedItemUI
import eu.kanade.presentation.browse.FeedScreen
import eu.kanade.tachiyomi.source.novel.InstalledLnReaderPlugin
import eu.kanade.tachiyomi.source.novel.LnReaderPluginIndexItem
import eu.kanade.tachiyomi.source.novel.NovelPluginStore
import eu.kanade.tachiyomi.source.novel.NovelStoreCatalog
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.feed.FeedScreenState
import eu.kanade.tachiyomi.ui.browse.novel.NovelPluginsState
import eu.kanade.tachiyomi.ui.browse.novel.NovelPluginsViewModel
import eu.kanade.tachiyomi.ui.browse.novel.novelPluginsTab
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.WithViewModel
import org.junit.Before
import org.junit.Test
import tachiyomi.domain.source.anime.model.FeedSavedSearch

class FeedAndNovelScreenTest : ScreenTest() {

    @Before
    fun extensions() = app.stubExtensionManagers()

    @Test
    fun feed() {
        val item = FeedItemUI(
            feed = FeedSavedSearch(
                id = 1,
                source = Invented.ANIME_SOURCE,
                savedSearch = null,
                global = true,
                feedOrder = 0,
            ),
            savedSearch = null,
            source = null,
            title = Invented.ANIME_SOURCE_NAME,
            subtitle = "Latest",
            results = listOf(Invented.anime(1), Invented.anime(2), Invented.anime(3)),
        )
        show {
            FeedScreen(
                state = FeedScreenState(items = listOf(item)),
                media = BrowseMedia.Watch,
                isSearching = false,
                onClickAdd = {},
                contentPadding = PaddingValues(),
                onClickSavedSearch = { _, _ -> },
                onClickSource = {},
                onLongClickFeed = { _, _, _ -> },
                onClickManga = {},
                onLongClickManga = {},
                onRefresh = {},
                getAnimeState = { remember(it) { mutableStateOf(it) } },
                onClickMangaSource = { _, _ -> },
                onClickMangaEntry = {},
            )
        }

        compose.onAllNodesWithText(Invented.ANIME_SOURCE_NAME)[0].assertExists()
        snapshot("browse/feed")
    }

    @Test
    fun `novel plugins`() {
        val store = NovelPluginStore(url = "https://example.invalid/plugins.json", name = "Invented shelf")
        fun plugin(id: String, name: String, version: String = "1.0.0") = LnReaderPluginIndexItem(
            id = id,
            name = name,
            version = version,
            url = "https://example.invalid/$id.js",
        )
        val state = NovelPluginsState(
            stores = listOf(store),
            catalogs = mapOf(
                store.url to NovelStoreCatalog.Loaded(
                    listOf(plugin("inkwell", Invented.NOVEL_SOURCE_NAME, "1.1.0"), plugin("quill", "Quill Archive")),
                ),
            ),
            installed = listOf(
                InstalledLnReaderPlugin(
                    id = "inkwell",
                    name = Invented.NOVEL_SOURCE_NAME,
                    site = "",
                    lang = "English",
                    version = "1.0.0",
                    url = "https://example.invalid/inkwell.js",
                    script = "",
                    storeUrl = store.url,
                ),
            ),
        )
        val viewModel = mockk<NovelPluginsViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(state)
        }
        show {
            WithViewModel(viewModel) {
                novelPluginsTab().content(PaddingValues(), remember { SnackbarHostState() })
            }
        }

        compose.onAllNodesWithText("Quill Archive")[0].assertExists()
        snapshot("browse/novel-plugins")
    }
}
