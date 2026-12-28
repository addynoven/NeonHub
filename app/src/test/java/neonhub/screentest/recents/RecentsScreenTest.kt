package neonhub.screentest.recents

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import eu.kanade.domain.history.HistoryContent
import eu.kanade.domain.history.HistoryEntry
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.anime.model.EpisodeDownloadProgress
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryViewModel
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryViewModel
import eu.kanade.tachiyomi.ui.player.cast.CastBackend
import eu.kanade.tachiyomi.ui.player.cast.dlna.DlnaPlayback
import eu.kanade.tachiyomi.ui.recents.RecentsScreen
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesItem
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesViewModel
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesItem
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.library.WithViewModels
import org.junit.Before
import org.junit.Test
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR

/** Recents with its four view models faked. */
class RecentsScreenTest : ScreenTest() {

    private val updatedManga = Invented.manga(1)
    private val updatedAnime = Invented.anime(2)
    private val readManga = Invented.manga(3)
    private val watchedAnime = Invented.anime(4)
    private val updatedNovel = Invented.novel(id = 26)

    // Nothing is casting. The Google backend with casting off leaves every cast library alone.
    @Before
    fun noCast() {
        app.playerPreferences.castBackend().set(CastBackend.GOOGLE_CAST)
        every { app.graph.directCastController } returns mockk(relaxed = true) {
            every { session } returns MutableStateFlow(null)
            every { state } returns MutableStateFlow(null)
        }
        every { app.graph.dlnaPlayback } returns mockk(relaxed = true) {
            every { state } returns MutableStateFlow(DlnaPlayback.State())
        }
    }

    private fun entry(id: Long, title: String, cover: Any) = HistoryEntry(
        historyId = id,
        itemId = id * 1_000 + 3,
        titleId = id,
        title = title,
        sourceName = Invented.SOURCE_NAME,
        number = 3.0,
        itemName = "Part 3",
        viewedAt = Invented.NOW_MILLIS - 10 * DAY,
        coverData = cover,
        backdropData = null,
        isInLibrary = true,
        isSeen = true,
        progress = null,
    )

    private fun showRecents() {
        val animeUpdates = mockk<AnimeUpdatesViewModel>(relaxed = true) {
            every { events } returns emptyFlow()
            every { state } returns MutableStateFlow(
                AnimeUpdatesViewModel.State(
                    isLoading = false,
                    items = listOf(
                        AnimeUpdatesItem(
                            update = Invented.animeUpdate(updatedAnime),
                            downloadStateProvider = { AnimeDownload.State.NOT_DOWNLOADED },
                            downloadProgressProvider = { EpisodeDownloadProgress() },
                            fileSize = null,
                        ),
                    ),
                ),
            )
        }
        val mangaUpdates = mockk<MangaUpdatesViewModel>(relaxed = true) {
            every { events } returns emptyFlow()
            every { state } returns MutableStateFlow(
                MangaUpdatesViewModel.State(
                    isLoading = false,
                    items = listOf(updatedManga, updatedNovel).map {
                        MangaUpdatesItem(
                            update = Invented.mangaUpdate(it),
                            downloadStateProvider = { MangaDownload.State.NOT_DOWNLOADED },
                            downloadProgressProvider = { 0 },
                        )
                    },
                ),
            )
        }
        val animeHistory = mockk<AnimeHistoryViewModel>(relaxed = true) {
            every { events } returns emptyFlow()
            every { state } returns MutableStateFlow(
                AnimeHistoryViewModel.State(
                    list = HistoryContent.from(
                        listOf(entry(4, watchedAnime.title, watchedAnime.asAnimeCover())),
                    ),
                ),
            )
        }
        val mangaHistory = mockk<MangaHistoryViewModel>(relaxed = true) {
            every { events } returns emptyFlow()
            every { state } returns MutableStateFlow(
                MangaHistoryViewModel.State(
                    list = HistoryContent.from(listOf(entry(3, readManga.title, readManga.asMangaCover()))),
                ),
            )
        }
        fixToday()
        show {
            WithViewModels(animeUpdates, mangaUpdates, animeHistory, mangaHistory) { RecentsScreen() }
        }
    }

    private fun waitForText(text: String, shown: Boolean = true) {
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() == shown
        }
    }

    private fun openHistory() {
        compose.onNodeWithText(string(TLMR.strings.recents_section_history)).performClick()
        waitForText(readManga.title)
    }

    @Test
    fun `updates`() {
        showRecents()

        compose.onNodeWithText(updatedManga.title).assertIsDisplayed()
        compose.onNodeWithText(updatedAnime.title).assertIsDisplayed()
        snapshot("recents/updates")
    }

    @Test
    fun `history`() {
        showRecents()
        openHistory()

        compose.onNodeWithText(watchedAnime.title).assertIsDisplayed()
        snapshot("recents/history")
    }

    @Test
    fun `recents switches between updates and history`() {
        showRecents()
        waitForText(updatedManga.title)
        compose.onNodeWithText(readManga.title).assertDoesNotExist()

        openHistory()
        waitForText(updatedManga.title, shown = false)

        compose.onNodeWithText(string(TLMR.strings.recents_section_updates)).performClick()
        waitForText(updatedManga.title)
        compose.onNodeWithText(readManga.title).assertDoesNotExist()
    }

    @Test
    fun `turning novels off hides their updates and on shows them`() {
        showRecents()
        waitForText(updatedNovel.title)

        app.modePreferences.showNovels.set(false)
        waitForText(updatedNovel.title, shown = false)
        compose.onNodeWithText(updatedManga.title).assertIsDisplayed()

        app.modePreferences.showNovels.set(true)
        waitForText(updatedNovel.title)
    }

    @Test
    fun `selecting two updates shows the action bar`() {
        showRecents()
        waitForText(updatedManga.title)

        compose.onNodeWithText(updatedManga.title).performTouchInput { longClick() }
        compose.onNodeWithText(updatedAnime.title).performClick()
        compose.waitForIdle()

        compose.onNodeWithText("2").assertIsDisplayed()
        compose.onNodeWithContentDescription(string(MR.strings.action_select_all)).assertIsDisplayed()
        snapshot("recents/updates-selection")
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
        const val TIMEOUT_MILLIS = 10_000L
    }
}
