package neonhub.screentest.entries

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import eu.kanade.presentation.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.ui.entries.anime.AnimeViewModel
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.related.model.RelatedTitles
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.tail.TLMR

class AnimeTitleScreenTest : ScreenTest() {

    @Before
    fun oneLanguage() = app.sourcePreferences.enabledLanguages.set(setOf("en"))

    private val source = mockk<AnimeSource>(relaxed = true) {
        every { id } returns Invented.ANIME_SOURCE
        every { name } returns Invented.ANIME_SOURCE_NAME
        every { lang } returns "en"
    }

    private fun episodes(seen: Int = 2, selected: Set<Int> = emptySet()) = Invented.episodes(5, seen = seen).map {
        EpisodeList.Item(
            episode = it,
            downloadState = AnimeDownload.State.NOT_DOWNLOADED,
            downloadProgress = 0,
            selected = it.episodeNumber.toInt() in selected,
        )
    }

    private fun state(
        episodes: List<EpisodeList.Item> = episodes(),
        related: RelatedTitles = RelatedTitles.EMPTY,
    ) = AnimeViewModel.State.Success(
        anime = Invented.anime(),
        source = source,
        isFromSource = false,
        episodes = episodes,
        seasons = emptyList(),
        relatedTitles = related,
    )

    private fun showTitle(
        state: () -> AnimeViewModel.State.Success,
        onSelected: (EpisodeList.Item, Boolean) -> Unit = { _, _ -> },
    ) {
        show {
            AnimeScreen(
                state = state(),
                snackbarHostState = remember { SnackbarHostState() },
                nextUpdate = null,
                isTabletUi = false,
                episodeSwipeStartAction = LibraryPreferences.EpisodeSwipeAction.ToggleSeen,
                episodeSwipeEndAction = LibraryPreferences.EpisodeSwipeAction.ToggleBookmark,
                showNextEpisodeAirTime = false,
                alwaysUseExternalPlayer = false,
                showFileSize = false,
                navigateUp = {},
                onEpisodeClicked = { _, _ -> },
                onDownloadEpisode = { _, _ -> },
                onAddToLibraryClicked = {},
                onWebViewClicked = {},
                onWebViewLongClicked = {},
                onTrackingClicked = {},
                onTagSearch = {},
                onFilterButtonClicked = {},
                onRefresh = {},
                onContinueWatching = {},
                onSearch = { _, _ -> },
                onCoverClicked = {},
                onShareClicked = {},
                onDownloadActionClicked = {},
                onEditCategoryClicked = {},
                onEditFetchIntervalClicked = {},
                onMigrateClicked = {},
                onEditNotesClicked = {},
                onEditInfoClicked = {},
                changeAnimeSkipIntro = null,
                changeAnimeAudioLanguage = null,
                changeAnimeAutoDownload = null,
                onDetectOpeningsEndingsClicked = null,
                onMultiBookmarkClicked = { _, _ -> },
                onMultiFillermarkClicked = { _, _ -> },
                onMultiMarkAsSeenClicked = { _, _ -> },
                onMarkPreviousAsSeenClicked = {},
                onMultiDeleteClicked = {},
                onSetDateClicked = {},
                onMultiCastClicked = null,
                castConnected = false,
                onCastClicked = null,
                castMiniPlayer = null,
                onEpisodeSwipe = { _, _ -> },
                onEpisodeSelected = { item, selected, _, _ -> onSelected(item, selected) },
                onAllEpisodeSelected = {},
                onInvertSelection = {},
                onSeasonClicked = {},
                onContinueWatchingClicked = null,
                onRelatedAnimeClicked = {},
                onRelatedAnimeLongClicked = {},
                onRelatedMediaClick = {},
                onRelatedMediaLongClick = {},
                onRelatedAnimesScreenClick = {},
                onRefreshRelatedClick = {},
            )
        }
    }

    @Test
    fun `anime title page`() {
        showTitle({ state() })

        compose.onAllNodesWithText(Invented.titles[0])[0].assertExists()
        compose.onNodeWithText("Episode 5").assertIsDisplayed()
        snapshot("entries/anime")
    }

    @Test
    fun `anime title page with episodes selected`() {
        showTitle({ state(episodes(selected = setOf(4, 5))) })

        compose.onNodeWithText("2").assertIsDisplayed()
        snapshot("entries/anime-selection")
    }

    @Test
    fun `selecting two episodes shows the action bar`() {
        var current by mutableStateOf(state())
        showTitle({ current }) { item, selected ->
            current = current.copy(
                episodes = current.episodes.map { if (it.id == item.id) it.copy(selected = selected) else it },
            )
        }
        compose.onNodeWithContentDescription(string(AYMR.strings.action_mark_as_seen)).assertDoesNotExist()

        compose.onNodeWithText("Episode 5").performTouchInput { longClick() }
        compose.onNodeWithText("Episode 4").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("2").assertIsDisplayed()
        compose.onNodeWithContentDescription(string(AYMR.strings.action_mark_as_seen)).assertIsDisplayed()
    }

    @Test
    @Ignore(
        "App bug: Material 3 clears the semantics of the button's text and the icon has no description, " +
            "so a screen reader hears an unnamed button",
    )
    fun `the start button has a label`() {
        showTitle({ state(episodes(seen = 0)) })

        compose.onNode(hasText(string(MR.strings.action_start)) and hasClickAction()).assertIsDisplayed()
    }

    @Test
    fun `the top icons have labels`() {
        showTitle({ state(episodes(seen = 0)) })

        listOf(
            MR.strings.action_bar_up_description,
            MR.strings.manga_download,
            MR.strings.action_filter,
            MR.strings.action_menu_overflow_description,
        ).forEach {
            // Some are also on every row, so look for the one in the top bar
            compose.onAllNodes(hasContentDescription(string(it)) and hasClickAction())
                .fetchSemanticsNodes()
                .any { node -> node.boundsInRoot.top < TOP_BAR_BOTTOM_PX } shouldBe true
        }
    }

    @Test
    fun `the related row sits above the recommendations button`() {
        showTitle({ state(related = TitleFakes.related(format = "TV")) })

        compose.onNodeWithText("Embers of the Lantern").assertIsDisplayed()
        compose.onNodeWithText(string(TLMR.strings.label_recommendations)).assertIsDisplayed()
        snapshot("entries/anime-related")
    }

    private companion object {
        const val TOP_BAR_BOTTOM_PX = 250f
    }
}
