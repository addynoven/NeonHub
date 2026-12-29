package eu.kanade.tachiyomi.ui.recents

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.history.allEntries
import eu.kanade.domain.recents.RecentsDay
import eu.kanade.domain.recents.RecentsKey
import eu.kanade.domain.recents.recentsDays
import eu.kanade.domain.recents.selected
import eu.kanade.domain.recents.toggledRow
import eu.kanade.domain.ui.model.RecentsChip
import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.domain.ui.model.RecentsSection
import eu.kanade.domain.ui.model.recentsChipFor
import eu.kanade.domain.ui.model.recentsChips
import eu.kanade.domain.ui.model.recentsKinds
import eu.kanade.domain.ui.model.recentsShown
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadAction
import eu.kanade.presentation.entries.manga.components.ChapterDownloadAction
import eu.kanade.presentation.history.HistoryDeleteAllDialog
import eu.kanade.presentation.history.HistoryFilterDialog
import eu.kanade.presentation.recents.RecentsCards
import eu.kanade.presentation.recents.RecentsChipRow
import eu.kanade.presentation.recents.RecentsDisplaySheet
import eu.kanade.presentation.recents.RecentsList
import eu.kanade.presentation.recents.RecentsRowActions
import eu.kanade.presentation.recents.RecentsSwitch
import eu.kanade.presentation.recents.RecentsUpcomingDialog
import eu.kanade.presentation.recents.RecentsUpdatesFilterSheet
import eu.kanade.presentation.recents.clearHistoryFilters
import eu.kanade.presentation.recents.clearUpdatesFilters
import eu.kanade.presentation.recents.rememberHistoryFiltering
import eu.kanade.presentation.recents.rememberUpdatesFiltering
import eu.kanade.presentation.updates.UpdatesDeleteConfirmationDialog
import eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService
import eu.kanade.tachiyomi.data.connections.discord.DiscordScreen
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryViewModel
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryViewModel
import eu.kanade.tachiyomi.ui.home.ShowBottomNavEvent
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesViewModel
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesViewModel
import eu.kanade.tachiyomi.ui.updates.recentsRequests
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.core.navigation.AnimeRoute
import mihon.core.navigation.DownloadQueueRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.UpcomingAnimeRoute
import mihon.core.navigation.UpcomingMangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.EmptyScreenKind
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Duration.Companion.seconds

private val MaxContentWidth = 720.dp

private enum class RecentsDialog { UPDATES_FILTER, HISTORY_FILTER, DISPLAY, UPCOMING, CLEAR_HISTORY }

/**
 * Updates and History of anime, manga and novels. With [fixedSection] it is one of the two split pages, without it
 * the combined Recents tab with its switch.
 */
@Composable
fun RecentsScreen(fixedSection: RecentsSection? = null, navigateUp: (() -> Unit)? = null) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val resultEventBus = LocalResultEventBus.current
    val scope = rememberCoroutineScope()
    val graph = remember { context.appGraph }
    val uiPreferences = graph.uiPreferences
    val visibility by remember { graph.modePreferences.visibilityFlow() }
        .collectAsStateWithLifecycle(initialValue = remember { graph.modePreferences.visibility() })
    val kinds = recentsKinds(visibility)
    // Held here rather than collected: a request can set it before a preference collector is listening, and be missed
    var storedChip by remember { mutableStateOf(uiPreferences.recentsChip.get()) }
    val selectChip = { chip: RecentsChip ->
        storedChip = chip
        uiPreferences.recentsChip.set(chip)
    }
    val chips = recentsChips(kinds)
    val shown = recentsShown(kinds, storedChip)
    val chip = storedChip.takeIf { it in chips } ?: chips.firstOrNull()
    val cards by uiPreferences.recentsCards.collectAsState()

    val sections = fixedSection?.let(::listOf) ?: RecentsSection.entries
    val pagerState = rememberPagerState(
        initialPage = sections.indexOf(uiPreferences.recentsLastSection.get()).coerceAtLeast(0),
    ) { sections.size }
    val section = sections[pagerState.currentPage.coerceIn(0, sections.lastIndex)]

    val animeUpdates = metroViewModel<AnimeUpdatesViewModel>()
    val animeUpdatesState by animeUpdates.state.collectAsStateWithLifecycle()
    val mangaUpdates = metroViewModel<MangaUpdatesViewModel>()
    val mangaUpdatesState by mangaUpdates.state.collectAsStateWithLifecycle()
    val animeHistory = metroViewModel<AnimeHistoryViewModel>()
    val animeHistoryState by animeHistory.state.collectAsStateWithLifecycle()
    val mangaHistory = metroViewModel<MangaHistoryViewModel>()
    val mangaHistoryState by mangaHistory.state.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var selection by remember { mutableStateOf(emptySet<RecentsKey>()) }
    var expanded by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var dialog by remember { mutableStateOf<RecentsDialog?>(null) }
    var toDelete by remember { mutableStateOf(emptyList<RecentsValue>()) }
    var refreshing by remember { mutableStateOf(false) }

    val updatesDays = remember(animeUpdatesState.items, mangaUpdatesState.items, shown, query) {
        recentsDays(
            animeUpdateItems(animeUpdatesState.items) + mangaUpdateItems(mangaUpdatesState.items),
            shown,
            query,
        )
    }
    val historyDays = remember(animeHistoryState.list, mangaHistoryState.list, shown, query) {
        recentsDays(
            animeHistoryItems(animeHistoryState.list?.allEntries().orEmpty()) +
                mangaHistoryItems(mangaHistoryState.list?.allEntries().orEmpty()),
            shown,
            query,
        )
    }
    val animeShown = RecentsKind.ANIME in shown
    val readShown = shown.any { it != RecentsKind.ANIME }
    val updatesLoading = (animeShown && animeUpdatesState.isLoading) || (readShown && mangaUpdatesState.isLoading)
    val historyLoading = (animeShown && animeHistoryState.list == null) ||
        (readShown && mangaHistoryState.list == null)

    val days = if (section == RecentsSection.UPDATES) updatesDays else historyDays
    val selected = days.selected(selection)
    val selectionMode = selected.isNotEmpty()

    val updatesFiltering = rememberUpdatesFiltering(shown)
    val historyFiltering = rememberHistoryFiltering()
    val filtering = if (section == RecentsSection.UPDATES) updatesFiltering else historyFiltering

    val snackbarHostState = remember { SnackbarHostState() }
    val removals = remember { RecentsRemovals(scope, snackbarHostState) }
    DisposableEffect(Unit) { onDispose { removals.flush() } }
    val animeActions = recentsAnimeActions(context, snackbarHostState, removals)
    RecentsMangaHistoryEffects(context, snackbarHostState, removals)

    val listStates = sections.associateWith { rememberLazyListState() }
    val gridStates = sections.associateWith { rememberLazyGridState() }

    // Ids of the two lists can be the same, so a selection never outlives its list
    LaunchedEffect(section) { selection = emptySet() }

    LaunchedEffect(pagerState) {
        launch {
            recentsRequests.receiveAsFlow().collect { request ->
                selectChip(recentsChipFor(storedChip, request.medium))
                val page = sections.indexOf(request.section)
                if (fixedSection == null && page >= 0) {
                    pagerState.scrollToPage(page)
                    uiPreferences.recentsLastSection.set(request.section)
                }
            }
        }
        snapshotFlow { pagerState.settledPage }.drop(1).collect { uiPreferences.recentsLastSection.set(sections[it]) }
    }

    LaunchedEffect(selectionMode) { resultEventBus.sendResult(result = ShowBottomNavEvent(!selectionMode)) }

    DisposableEffect(section) {
        fun reset() {
            if (section == RecentsSection.UPDATES) {
                animeUpdates.resetNewUpdatesCount()
                mangaUpdates.resetNewUpdatesCount()
            }
        }
        reset()
        onDispose { reset() }
    }

    LaunchedEffect(section) {
        DiscordRPCService.setScreen(
            context,
            if (section == RecentsSection.UPDATES) DiscordScreen.UPDATES else DiscordScreen.HISTORY,
        )
    }

    val loading = if (section == RecentsSection.UPDATES) updatesLoading else historyLoading
    LaunchedEffect(loading) {
        if (!loading) (context as? MainActivity)?.ready = true
    }

    fun updateLibrary() {
        val startedAnime = animeShown && animeUpdates.updateLibrary()
        val startedRead = readShown && mangaUpdates.updateLibrary()
        scope.launch {
            val started = startedAnime || startedRead
            if (started) {
                // The job runs for long, so the spinner only confirms that it started
                launch {
                    refreshing = true
                    delay(1.seconds)
                    refreshing = false
                }
            }
            snackbarHostState.showOnce(
                context.stringResource(if (started) MR.strings.updating_library else MR.strings.update_already_running),
            )
        }
    }

    val rowActions = RecentsRowActions(
        selected = selection,
        expanded = expanded,
        selectionMode = selectionMode,
        onToggleSelected = { selection = selection.toggledRow(it) },
        onToggleExpanded = { expanded = if (it in expanded) expanded - it else expanded + it },
        onOpen = { value ->
            when (value) {
                is RecentsValue.AnimeUpdate -> animeActions.openUpdate(value.item, false)

                is RecentsValue.MangaUpdate -> context.startActivity(
                    ReaderActivity.newIntent(context, value.item.update.mangaId, value.item.update.chapterId),
                )

                is RecentsValue.History -> if (value.entry.coverData is MangaCover) {
                    mangaHistory.getNextChapterForManga(value.entry.titleId, value.entry.itemId)
                } else {
                    animeActions.resume(value.entry)
                }
            }
        },
        onOpenEntry = { kind, titleId ->
            navigator.push(if (kind == RecentsKind.ANIME) AnimeRoute(titleId) else MangaRoute(titleId))
        },
        onDownloadAnime = { items, action ->
            // Starting and stopping take one episode at a time, the group button stands for all of them
            when (action) {
                EpisodeDownloadAction.CANCEL,
                EpisodeDownloadAction.START_NOW,
                -> items.forEach { animeUpdates.downloadEpisodes(listOf(it), action) }

                EpisodeDownloadAction.SHOW_QUALITIES ->
                    animeUpdates.downloadEpisodes(items.take(1), action)

                else -> animeUpdates.downloadEpisodes(items, action)
            }
        },
        onDownloadManga = { items, action ->
            when (action) {
                ChapterDownloadAction.CANCEL,
                ChapterDownloadAction.START_NOW,
                -> items.forEach { mangaUpdates.downloadChapters(listOf(it), action) }

                else -> mangaUpdates.downloadChapters(items, action)
            }
        },
    )

    BackHandler(enabled = query != null) { query = null }
    BackHandler(enabled = selectionMode) { selection = emptySet() }

    val title = stringResource(
        when (fixedSection) {
            null -> TLMR.strings.label_recents
            RecentsSection.UPDATES -> TLMR.strings.recents_section_updates
            RecentsSection.HISTORY -> TLMR.strings.recents_section_history
        },
    )

    Scaffold(
        topBar = {
            if (selectionMode) {
                val rows = days.flatMap { it.rows }
                val allKeys = rows.flatMap { it.keys }.toSet()
                // One history row can be added to the library or have everything of its title removed
                val historyRow = rows.singleOrNull { row -> row.keys.toSet() == selected.map { it.key }.toSet() }
                    ?.takeIf { section == RecentsSection.HISTORY }
                val entry = (historyRow?.latest?.value as? RecentsValue.History)?.entry
                val ofAnime = historyRow?.kind == RecentsKind.ANIME
                AppBar(
                    title = title,
                    actionModeCounter = selected.size,
                    onCancelActionMode = { selection = emptySet() },
                    actionModeActions = {
                        AppBarActions(
                            listOfNotNull(
                                entry?.takeIf { !it.isInLibrary }?.let {
                                    AppBar.Action(
                                        title = stringResource(MR.strings.add_to_library),
                                        icon = Icons.Outlined.FavoriteBorder,
                                        onClick = {
                                            if (ofAnime) {
                                                animeHistory.addFavorite(it.titleId)
                                            } else {
                                                mangaHistory.addFavorite(it.titleId)
                                            }
                                            selection = emptySet()
                                        },
                                    )
                                },
                                entry?.let {
                                    AppBar.Action(
                                        title = stringResource(MR.strings.history_remove_all_of_title),
                                        icon = Icons.Outlined.DeleteSweep,
                                        onClick = {
                                            if (ofAnime) {
                                                animeHistory.removeTitleFromHistory(it.titleId)
                                            } else {
                                                mangaHistory.removeTitleFromHistory(it.titleId)
                                            }
                                            selection = emptySet()
                                        },
                                    )
                                },
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_select_all),
                                    icon = Icons.Outlined.SelectAll,
                                    onClick = { selection = allKeys },
                                ),
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_select_inverse),
                                    icon = Icons.Outlined.FlipToBack,
                                    onClick = { selection = allKeys - selection },
                                ),
                            ),
                        )
                    },
                )
            } else {
                SearchToolbar(
                    titleContent = { AppBarTitle(title) },
                    searchQuery = query,
                    onChangeSearchQuery = { query = it },
                    navigateUp = navigateUp,
                    actions = {
                        AppBarActions(
                            listOfNotNull(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_view_upcoming),
                                    icon = Icons.Outlined.CalendarMonth,
                                    onClick = {
                                        when {
                                            animeShown && readShown -> dialog = RecentsDialog.UPCOMING
                                            animeShown -> navigator.push(UpcomingAnimeRoute)
                                            else -> navigator.push(UpcomingMangaRoute)
                                        }
                                    },
                                ),
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_update_library),
                                    onClick = ::updateLibrary,
                                ),
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_display),
                                    onClick = { dialog = RecentsDialog.DISPLAY },
                                ),
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.pref_clear_history),
                                    onClick = { dialog = RecentsDialog.CLEAR_HISTORY },
                                ).takeIf { section == RecentsSection.HISTORY },
                            ),
                        )
                    },
                )
            }
        },
        bottomBar = {
            if (section == RecentsSection.UPDATES) {
                RecentsUpdatesSelectionBar(
                    selected = selected,
                    anime = animeActions,
                    onDone = { selection = emptySet() },
                    onDelete = { toDelete = it },
                )
            } else {
                RecentsHistorySelectionBar(
                    selected = selected,
                    anime = animeActions,
                    onDone = { selection = emptySet() },
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val bottomPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                    top = contentPadding.calculateTopPadding(),
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
                if (fixedSection == null) {
                    RecentsSwitch(
                        selected = section,
                        onSelect = { scope.launch { pagerState.animateScrollToPage(sections.indexOf(it)) } },
                    )
                }
                RecentsChipRow(
                    chips = chips,
                    selected = chip ?: storedChip,
                    onSelect = selectChip,
                    filtering = filtering,
                    onClickFilter = {
                        dialog = if (section == RecentsSection.UPDATES) {
                            RecentsDialog.UPDATES_FILTER
                        } else {
                            RecentsDialog.HISTORY_FILTER
                        }
                    },
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = !selectionMode,
                    verticalAlignment = Alignment.Top,
                ) { page ->
                    val pageSection = sections[page]
                    val updates = pageSection == RecentsSection.UPDATES
                    val pageDays: List<RecentsDay<RecentsValue>> = if (updates) updatesDays else historyDays
                    val pageFiltering = if (updates) updatesFiltering else historyFiltering
                    val content: @Composable () -> Unit = {
                        when {
                            if (updates) updatesLoading else historyLoading -> LoadingScreen()

                            pageDays.isEmpty() -> EmptyScreen(
                                stringRes = when {
                                    !query.isNullOrBlank() || pageFiltering -> MR.strings.no_results_found
                                    updates -> MR.strings.information_no_recent
                                    else -> TLMR.strings.recents_history_empty
                                },
                                modifier = Modifier.padding(bottomPadding),
                                kind = if (query.isNullOrBlank()) EmptyScreenKind.Empty else EmptyScreenKind.NoResults,
                                actions = if (pageFiltering) {
                                    listOf(
                                        EmptyScreenAction(
                                            stringRes = TLMR.strings.recents_clear_filters,
                                            icon = Icons.Outlined.DeleteSweep,
                                            onClick = {
                                                if (updates) {
                                                    clearUpdatesFilters(graph.updatesPreferences, shown)
                                                } else {
                                                    clearHistoryFilters(graph.libraryPreferences)
                                                }
                                            },
                                        ),
                                    )
                                } else {
                                    null
                                },
                            )

                            cards -> RecentsCards(
                                pageDays,
                                rowActions,
                                gridStates.getValue(pageSection),
                                bottomPadding,
                            )

                            else -> RecentsList(
                                pageDays,
                                rowActions,
                                listStates.getValue(pageSection),
                                bottomPadding,
                            )
                        }
                    }
                    if (updates) {
                        PullRefresh(
                            refreshing = refreshing,
                            onRefresh = ::updateLibrary,
                            enabled = !selectionMode,
                        ) { content() }
                    } else {
                        content()
                    }
                }
            }
        }
    }

    val dismiss = { dialog = null }
    when (dialog) {
        RecentsDialog.UPDATES_FILTER -> RecentsUpdatesFilterSheet(shown, dismiss)

        RecentsDialog.HISTORY_FILTER -> HistoryFilterDialog(onDismissRequest = dismiss)

        RecentsDialog.DISPLAY -> RecentsDisplaySheet(dismiss)

        RecentsDialog.UPCOMING -> RecentsUpcomingDialog(
            onDismissRequest = dismiss,
            onAnime = {
                dismiss()
                navigator.push(UpcomingAnimeRoute)
            },
            onManga = {
                dismiss()
                navigator.push(UpcomingMangaRoute)
            },
        )

        // Clears the kinds the chips show and leaves the others alone
        RecentsDialog.CLEAR_HISTORY -> {
            val manga = RecentsKind.MANGA in shown
            val novels = RecentsKind.NOVEL in shown
            HistoryDeleteAllDialog(
                onDismissRequest = dismiss,
                onDelete = {
                    if (animeShown) animeHistory.removeAllHistory()
                    when {
                        manga && novels -> mangaHistory.removeAllHistory()
                        manga -> mangaHistory.removeAllHistory(novels = false)
                        novels -> mangaHistory.removeAllHistory(novels = true)
                    }
                },
                message = when {
                    animeShown && readShown -> MR.strings.clear_history_confirmation
                    animeShown -> TLMR.strings.history_clear_anime_confirmation
                    manga && !novels -> TLMR.strings.history_clear_manga_confirmation
                    novels && !manga -> TLMR.strings.history_clear_novels_confirmation
                    else -> MR.strings.clear_history_confirmation
                },
            )
        }

        null -> {}
    }

    if (toDelete.isNotEmpty()) {
        UpdatesDeleteConfirmationDialog(
            onDismissRequest = { toDelete = emptyList() },
            onConfirm = {
                animeUpdates.deleteEpisodes(toDelete.filterIsInstance<RecentsValue.AnimeUpdate>().map { it.item })
                mangaUpdates.deleteChapters(toDelete.filterIsInstance<RecentsValue.MangaUpdate>().map { it.item })
                selection = emptySet()
            },
            isManga = toDelete.none { it is RecentsValue.AnimeUpdate },
        )
    }

    ResultEffect<Unit>(resultKey = TopLevelRoute.Updates.reselectEventKey) {
        when {
            fixedSection == RecentsSection.HISTORY -> {}

            section == RecentsSection.UPDATES -> navigator.push(DownloadQueueRoute)

            else -> scope.launch {
                listStates.getValue(section).animateScrollToItem(0)
                gridStates.getValue(section).animateScrollToItem(0)
            }
        }
    }
}
