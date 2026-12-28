package eu.kanade.tachiyomi.ui.updates

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.history.HistoryMedia
import eu.kanade.domain.history.pageDistance
import eu.kanade.domain.history.pagerBlend
import eu.kanade.domain.ui.model.RecentsMedium
import eu.kanade.domain.ui.model.RecentsPage
import eu.kanade.domain.ui.model.RecentsSection
import eu.kanade.domain.ui.model.recentsPage
import eu.kanade.domain.ui.model.recentsPages
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.history.HistoryTopBarState
import eu.kanade.presentation.history.LocalHistoryRowSwipe
import eu.kanade.presentation.history.LocalHistoryTopBar
import eu.kanade.presentation.history.components.hero.HistoryBackdropLayer
import eu.kanade.presentation.updates.components.RecentsTabRow
import eu.kanade.tachiyomi.ui.browse.feed.FeedScreenModel
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryViewModel
import eu.kanade.tachiyomi.ui.history.anime.animeHistoryTab
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryViewModel
import eu.kanade.tachiyomi.ui.history.manga.mangaHistoryTab
import eu.kanade.tachiyomi.ui.home.ShowBottomNavEvent
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.updates.anime.animeUpdatesTab
import eu.kanade.tachiyomi.ui.updates.manga.mangaUpdatesTab
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.core.navigation.DownloadQueueRoute
import mihon.core.navigation.LocalNavigator
import tachiyomi.i18n.tail.TLMR

/**
 * Updates and History in one tab, each for Watch and Read. The history pages keep their own top bar, which is drawn
 * over the page art, so the updates pages sit under the same bar, always opaque.
 */
@Composable
fun RecentsTab() {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.modePreferences }
    val visibility by remember { preferences.visibilityFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { preferences.visibility() })
    val pages = recentsPages(visibility)

    // A content type switched on or off starts over with the tabs that are left
    key(pages) { RecentsPager(pages) }

    LaunchedEffect(Unit) {
        (context as? MainActivity)?.ready = true
    }
}

@Composable
private fun RecentsPager(pages: List<RecentsPage>) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val resultEventBus = LocalResultEventBus.current
    val scope = rememberCoroutineScope()
    val uiPreferences = remember { context.appGraph.uiPreferences }
    val feedScreenModel = metroViewModel<FeedScreenModel>()
    val mangaHistoryViewModel = metroViewModel<MangaHistoryViewModel>()
    val mangaHistoryState by mangaHistoryViewModel.state.collectAsStateWithLifecycle()
    val animeHistoryViewModel = metroViewModel<AnimeHistoryViewModel>()
    val animeHistoryState by animeHistoryViewModel.state.collectAsStateWithLifecycle()

    val pagerState = rememberPagerState(
        initialPage = pages.indexOf(recentsPage(pages, uiPreferences.recentsLastPage.get())),
    ) { pages.size }
    val current = pages[pagerState.currentPage.coerceIn(0, pages.lastIndex)]

    LaunchedEffect(pagerState) {
        launch {
            recentsRequests.receiveAsFlow().collect { request ->
                val page = recentsPage(pages, uiPreferences.recentsLastPage.get(), request)
                pagerState.scrollToPage(pages.indexOf(page))
                uiPreferences.recentsLastPage.set(page)
            }
        }
        // Skips the page it opens on, which may only be a stand-in for one whose content type is hidden
        snapshotFlow { pagerState.settledPage }.drop(1).collect { uiPreferences.recentsLastPage.set(pages[it]) }
    }

    // Only the updates pages hide the bottom bar while selecting, and only they bring it back
    LaunchedEffect(current) {
        if (current.section == RecentsSection.HISTORY) resultEventBus.sendResult(result = ShowBottomNavEvent(true))
    }

    var rowSwiping by remember { mutableStateOf(false) }
    val onRowSwipe = remember { { swiping: Boolean -> rowSwiping = swiping } }
    val topBar = remember(pagerState) {
        HistoryTopBarState { media ->
            val index = pages.indexOf(historyPage(media))
            if (index < 0) {
                pages.size.toFloat()
            } else {
                pageDistance(index, pagerState.currentPage, pagerState.currentPageOffsetFraction)
            }
        }
    }
    fun opacity(): Float = pagerState.blend { page -> pages[page].historyMedia?.let(topBar::opacity) ?: 1f }

    val tabs = pages.map { page ->
        when (page) {
            RecentsPage.UPDATES_WATCH -> animeUpdatesTab(context, fromMore = false).belowChrome()

            RecentsPage.UPDATES_READ -> mangaUpdatesTab(context, fromMore = false).belowChrome()

            RecentsPage.HISTORY_WATCH -> animeHistoryTab(context, fromMore = false).copy(
                searchQuery = animeHistoryState.searchQuery,
                onChangeSearchQuery = animeHistoryViewModel::search,
            )

            RecentsPage.HISTORY_READ -> mangaHistoryTab(context, fromMore = false).copy(
                searchQuery = mangaHistoryState.searchQuery,
                onChangeSearchQuery = mangaHistoryViewModel::updateSearchQuery,
            )
        }
    }

    CompositionLocalProvider(
        LocalHistoryRowSwipe provides onRowSwipe,
        LocalHistoryTopBar provides topBar,
    ) {
        TabbedScreen(
            titleRes = TLMR.strings.label_recents,
            tabs = tabs,
            state = pagerState,
            userScrollEnabled = !rowSwiping,
            feedScreenModel = feedScreenModel,
            topBarOpacity = ::opacity,
            overlayBackground = { HistoryBackdropLayer(topBar, it) },
            overlayTabsDrop = { pagerState.blend { page -> pages[page].historyMedia?.let(topBar::tabsDrop) ?: 0f } },
            scrollPageToTop = { page -> pages[page].historyMedia?.let { topBar.scrollToTop(it) } },
            pageScrollState = { page -> pages[page].historyMedia?.let(topBar::scrollState) },
            overlayTabs = { modifier, selectedIndex, colors, onSelect ->
                RecentsTabRow(pages, selectedIndex, onSelect, ::opacity, colors, modifier)
            },
        )
    }

    ResultEffect<Unit>(resultKey = TopLevelRoute.Updates.reselectEventKey) {
        val media = current.historyMedia
        if (media == null) {
            navigator.push(DownloadQueueRoute)
        } else {
            scope.launch { topBar.scrollToTop(media) }
        }
    }
}

/** The updates screens expect to start under the tabs rather than to draw behind them. */
private fun TabContent.belowChrome(): TabContent {
    val page = content
    return copy(
        content = { contentPadding, snackbarHostState ->
            val top = PaddingValues(top = contentPadding.calculateTopPadding())
            Box(Modifier.fillMaxSize().padding(top).consumeWindowInsets(top)) {
                page(PaddingValues(), snackbarHostState)
            }
        },
    )
}

private val RecentsPage.historyMedia: HistoryMedia?
    get() = when {
        section != RecentsSection.HISTORY -> null
        medium == RecentsMedium.WATCH -> HistoryMedia.Anime
        else -> HistoryMedia.Manga
    }

private fun historyPage(media: HistoryMedia): RecentsPage =
    if (media == HistoryMedia.Anime) RecentsPage.HISTORY_WATCH else RecentsPage.HISTORY_READ

private fun PagerState.blend(pageValue: (page: Int) -> Float): Float =
    pagerBlend(currentPage, currentPageOffsetFraction, pageCount, pageValue)
