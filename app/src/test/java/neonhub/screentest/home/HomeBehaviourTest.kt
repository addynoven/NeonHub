package neonhub.screentest.home

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.ui.home.rows.HomeContent
import eu.kanade.tachiyomi.ui.home.rows.HomeHabits
import eu.kanade.tachiyomi.ui.home.rows.HomeLoader
import eu.kanade.tachiyomi.ui.home.rows.HomeRow
import eu.kanade.tachiyomi.ui.home.rows.HomeSources
import eu.kanade.tachiyomi.ui.home.rows.NeonHomeScreen
import eu.kanade.tachiyomi.ui.home.rows.NeonHomeViewModel
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.library.WithViewModels
import org.junit.Test
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.history.anime.interactor.GetAnimeHistory
import tachiyomi.domain.history.manga.interactor.GetMangaHistory
import tachiyomi.domain.history.manga.interactor.GetNextChapters
import tachiyomi.domain.history.manga.model.MangaHistoryEntry
import tachiyomi.domain.home.HomeRowType
import tachiyomi.domain.home.HomeTitle
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import java.util.Date

/** Home with its real view model, fed by fake storage. */
class HomeBehaviourTest : ScreenTest() {

    private val store = mockk<HomeStore>(relaxed = true) {
        every { subscribeRows() } returns flowOf(emptyList())
        every { subscribeItems() } returns flowOf(emptyList())
        every { subscribeFetches() } returns flowOf(emptyList())
    }

    private fun viewModel(
        loader: HomeLoader,
        sources: HomeSources,
        getMangaHistory: GetMangaHistory,
        getAnimeHistory: GetAnimeHistory,
    ) = NeonHomeViewModel(
        store = store,
        loader = loader,
        habits = mockk<HomeHabits>(relaxed = true),
        sources = sources,
        sourcePreferences = SourcePreferences(app.preferenceStore),
        uiPreferences = app.uiPreferences,
        getMangaHistory = getMangaHistory,
        getAnimeHistory = getAnimeHistory,
        networkToLocalManga = mockk(),
        networkToLocalAnime = mockk(),
    )

    private fun waitForText(text: String, shown: Boolean = true) {
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() == shown
        }
    }

    @Test
    fun `the adult switch hides and shows titles`() {
        val adult = "Velvet After Dark"
        val plain = Invented.titles[1]
        // The adult one was read last, so it is what Home would continue with if it may show it
        val history = listOf(entry(1, adult, readAt = 2_000), entry(2, plain, readAt = 1_000))
        val getMangaHistory = mockk<GetMangaHistory> { every { subscribeEntries(any()) } returns flowOf(history) }
        val getAnimeHistory = mockk<GetAnimeHistory> { every { subscribeEntries(any()) } returns flowOf(emptyList()) }
        coEvery { store.titles() } returns
            listOf(title(1, adult, listOf("Hentai")), title(2, plain, listOf("Fantasy")))
        coEvery { store.savedSearches() } returns emptyList()
        val chapters = mockk<GetNextChapters> {
            coEvery { await(any<Long>(), any<Boolean>()) } answers { listOf(chapter(firstArg())) }
        }
        val sources = HomeSources(
            animeSourceManager = mockk<AnimeSourceManager>(relaxed = true) {
                every { isInitialized } returns MutableStateFlow(true)
                every { this@mockk.get(any()) } returns null
            },
            mangaSourceManager = mockk<MangaSourceManager>(relaxed = true) {
                coEvery { this@mockk.get(any()) } returns null
                coEvery { getOrStub(any()) } returns mockk { every { name } returns Invented.SOURCE_NAME }
            },
            animeExtensionManager = mockk(relaxed = true),
            mangaExtensionManager = mockk(relaxed = true),
            getEnabledMangaSources = mockk(),
            sourcePreferences = SourcePreferences(app.preferenceStore),
            uiPreferences = app.uiPreferences,
        )
        val loader = HomeLoader(
            store = store,
            sources = sources,
            getMangaHistory = getMangaHistory,
            getAnimeHistory = getAnimeHistory,
            getNextChapters = chapters,
            getNextEpisodes = mockk(),
            mangaRelated = mockk(relaxed = true),
            animeRelated = mockk(relaxed = true),
            animeRelations = mockk(relaxed = true),
            readerPreferences = app.readerPreferences,
            playerPreferences = app.playerPreferences,
            uiPreferences = app.uiPreferences,
        )
        val viewModel = viewModel(loader, sources, getMangaHistory, getAnimeHistory)
        show { WithViewModels(viewModel, HomeFakes.forYou()) { NeonHomeScreen() } }

        waitForText(plain)
        compose.onNodeWithText(adult).assertDoesNotExist()

        app.uiPreferences.showHomeAdult.set(true)
        waitForText(adult)

        app.uiPreferences.showHomeAdult.set(false)
        waitForText(plain)
        compose.onNodeWithText(adult).assertDoesNotExist()
    }

    @Test
    fun `pull to refresh shows and ends`() {
        val spec = HomeFakes.rowSpec(HomeRowType.POPULAR)
        val content = HomeContent(
            banner = null,
            rows = listOf(
                HomeRow(spec, sourceName = Invented.SOURCE_NAME, cards = listOf(HomeFakes.card(Invented.titles[2]))),
            ),
        )
        val loader = mockk<HomeLoader> {
            coEvery { load(any(), any(), any()) } returns content
            every { isStale(any(), any(), any()) } returns false
        }
        // The extension answers only when the test says so
        val answer = CompletableDeferred<Unit>()
        val source = mockk<HomeSources.Source>()
        val sources = mockk<HomeSources> {
            coEvery { this@mockk.get(HomeFakes.SOURCE) } returns source
            coEvery { row(source, any(), any()) } coAnswers {
                answer.await()
                emptyList()
            }
        }
        val history = mockk<GetMangaHistory> { every { subscribeEntries(any()) } returns flowOf(emptyList()) }
        val animeHistory = mockk<GetAnimeHistory> { every { subscribeEntries(any()) } returns flowOf(emptyList()) }
        val viewModel = viewModel(loader, sources, history, animeHistory)
        show { WithViewModels(viewModel, HomeFakes.forYou()) { NeonHomeScreen() } }
        waitForText(Invented.titles[2])
        spinner().assertDoesNotExist()

        compose.onAllNodes(hasScrollAction())[0].performTouchInput {
            swipeDown(startY = height * 0.2f, endY = height * 0.9f, durationMillis = 1_000)
        }

        compose.waitUntil(TIMEOUT_MILLIS) { viewModel.state.value.refreshing }
        spinner().assertExists()

        answer.complete(Unit)
        compose.waitUntil(TIMEOUT_MILLIS) { !viewModel.state.value.refreshing }
        compose.waitForIdle()
        spinner().assertDoesNotExist()
    }

    /** The turning circle of pull to refresh. */
    private fun spinner() = compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))

    private fun entry(id: Long, title: String, readAt: Long) = MangaHistoryEntry(
        id = id,
        chapterId = id * 10,
        mangaId = id,
        title = title,
        chapterNumber = 3.0,
        chapterName = "Chapter 3",
        readAt = Date(readAt),
        chapterRead = false,
        lastPageRead = 0,
        coverData = MangaCover(id, HomeFakes.SOURCE, false, "fake://$title", 0),
    )

    private fun chapter(mangaId: Long) = Chapter.create().copy(
        id = mangaId * 10,
        mangaId = mangaId,
        name = "Chapter 3",
        chapterNumber = 3.0,
    )

    private fun title(id: Long, name: String, genres: List<String>) = HomeTitle(
        isAnime = false,
        id = id,
        source = HomeFakes.SOURCE,
        url = "/$id",
        title = name,
        author = null,
        artist = null,
        genres = genres,
        coverUrl = null,
        favorite = false,
        secret = false,
        lastRead = 0,
        completed = false,
    )

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
