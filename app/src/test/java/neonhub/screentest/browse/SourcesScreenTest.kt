package neonhub.screentest.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.browse.anime.AnimeSourceUiModel
import eu.kanade.presentation.browse.anime.AnimeSourcesScreen
import eu.kanade.presentation.browse.anime.MigrateAnimeSourceScreen
import eu.kanade.presentation.browse.manga.MangaSourceUiModel
import eu.kanade.presentation.browse.manga.MangaSourcesFilterScreen
import eu.kanade.presentation.browse.manga.MangaSourcesScreen
import eu.kanade.presentation.browse.manga.MigrateMangaSourceScreen
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.MigrateAnimeSourceViewModel
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesViewModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.MigrateMangaSourceViewModel
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesFilterViewModel
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesViewModel
import kotlinx.collections.immutable.persistentListOf
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Before
import org.junit.Test
import tachiyomi.domain.source.manga.model.Pins

class SourcesScreenTest : ScreenTest() {

    @Before
    fun extensions() = app.stubExtensionManagers()

    private val mangaSource = Invented.mangaSource()
    private val otherMangaSource = Invented.mangaSource(id = 4_101, name = "Tidewater Library")
    private val animeSource = Invented.animeSource()

    @Test
    fun `manga sources`() {
        val state = MangaSourcesViewModel.State(
            isLoading = false,
            items = listOf(
                MangaSourceUiModel.Downloads,
                MangaSourceUiModel.Header("en"),
                MangaSourceUiModel.Item(mangaSource.copy(pin = Pins.pinned)),
                MangaSourceUiModel.Item(otherMangaSource),
            ),
        )
        show {
            MangaSourcesScreen(
                state = state,
                contentPadding = PaddingValues(),
                onClickItem = { _, _ -> },
                onClickDownloads = {},
                onClickPin = {},
                onLongClickItem = {},
            )
        }

        compose.onNodeWithText(Invented.SOURCE_NAME).assertExists()
        snapshot("browse/sources-manga")
    }

    @Test
    fun `anime sources`() {
        val state = AnimeSourcesViewModel.State(
            isLoading = false,
            items = persistentListOf(
                AnimeSourceUiModel.Downloads,
                AnimeSourceUiModel.Header("en", isCategory = false),
                AnimeSourceUiModel.Item(animeSource),
            ),
            showLatest = true,
        )
        show {
            AnimeSourcesScreen(
                state = state,
                contentPadding = PaddingValues(),
                onClickItem = { _, _ -> },
                onClickDownloads = {},
                onClickPin = {},
                onLongClickItem = {},
            )
        }

        compose.onNodeWithText(Invented.ANIME_SOURCE_NAME).assertExists()
        snapshot("browse/sources-anime")
    }

    @Test
    fun `migrate manga`() {
        val state = MigrateMangaSourceViewModel.State(
            isLoading = false,
            items = listOf(mangaSource to 12L, otherMangaSource to 3L),
        )
        show {
            MigrateMangaSourceScreen(
                state = state,
                contentPadding = PaddingValues(),
                onClickItem = {},
                onToggleSortingDirection = {},
                onToggleSortingMode = {},
            )
        }

        compose.onNodeWithText(Invented.SOURCE_NAME).assertExists()
        snapshot("browse/migrate-manga")
    }

    @Test
    fun `migrate anime`() {
        val state = MigrateAnimeSourceViewModel.State(
            isLoading = false,
            items = persistentListOf(animeSource to 7L),
        )
        show {
            MigrateAnimeSourceScreen(
                state = state,
                contentPadding = PaddingValues(),
                onClickItem = {},
                onToggleSortingDirection = {},
                onToggleSortingMode = {},
            )
        }

        compose.onNodeWithText(Invented.ANIME_SOURCE_NAME).assertExists()
        snapshot("browse/migrate-anime")
    }

    @Test
    fun `source filter`() {
        val state = MangaSourcesFilterViewModel.State.Success(
            items = sortedMapOf("en" to listOf(mangaSource, otherMangaSource)),
            enabledLanguages = setOf("en"),
            disabledSources = setOf(otherMangaSource.id.toString()),
        )
        show {
            MangaSourcesFilterScreen(
                navigateUp = {},
                state = state,
                onClickLanguage = {},
                onClickSource = {},
                onClickSources = { _, _ -> },
            )
        }

        compose.onNodeWithText(Invented.SOURCE_NAME).assertExists()
        snapshot("browse/source-filter")
    }
}
