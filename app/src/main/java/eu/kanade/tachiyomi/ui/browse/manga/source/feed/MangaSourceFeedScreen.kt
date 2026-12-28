package eu.kanade.tachiyomi.ui.browse.manga.source.feed

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import aniyomi.util.nullIfBlank
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.components.FeedActionsDialog
import eu.kanade.presentation.browse.components.FeedSortAlphabeticallyDialog
import eu.kanade.presentation.browse.components.SourceFeedAddDialog
import eu.kanade.presentation.browse.components.SourceFeedDeleteDialog
import eu.kanade.presentation.browse.manga.MangaSourceFeedOrderScreen
import eu.kanade.presentation.browse.manga.MangaSourceFeedScreen
import eu.kanade.presentation.browse.manga.MangaSourceFeedUI
import eu.kanade.presentation.browse.manga.MissingSourceScreen
import eu.kanade.tachiyomi.source.ConfigurableSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.SourceFilterMangaDialog
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import mihon.core.navigation.BrowseMangaSourceRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.MangaSourcePreferencesRoute
import mihon.core.navigation.WebViewRoute
import tachiyomi.domain.source.manga.interactor.GetRemoteManga
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun MangaSourceFeedScreen(sourceId: Long) {
    val viewModel = assistedMetroViewModel<MangaSourceFeedViewModel, MangaSourceFeedViewModel.Factory> {
        create(sourceId = sourceId)
    }
    val state by viewModel.state.collectAsState()
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val source = state.source
    if (source == null) {
        LoadingScreen()
        return
    }
    if (source is StubMangaSource) {
        MissingSourceScreen(source = source, navigateUp = navigator::pop)
        return
    }

    // Filters changed in the sheet are dropped when coming back to the page
    LaunchedEffect(navigator.current) { viewModel.resetFilters() }

    var showingOrder by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showingOrder) { showingOrder = false }

    fun browse(query: String?, savedSearch: Long? = null, filtersJson: String? = null) {
        navigator.push(BrowseMangaSourceRoute(sourceId, query, savedSearch = savedSearch, filtersJson = filtersJson))
    }

    Crossfade(targetState = showingOrder, label = "manga_feed_order_crossfade") { ordering ->
        if (ordering) {
            MangaSourceFeedOrderScreen(
                state = state,
                onClickDelete = { viewModel.showDialog(MangaSourceFeedViewModel.Dialog.DeleteFeed(it)) },
                onClickMoveUp = viewModel::moveUp,
                onClickMoveDown = viewModel::moveDown,
                onClickSortAlphabetically = {
                    viewModel.showDialog(MangaSourceFeedViewModel.Dialog.SortAlphabetically)
                },
                navigateUp = { showingOrder = false },
            )
        } else {
            val httpSource = source as? HttpSource
            MangaSourceFeedScreen(
                name = source.name,
                state = state,
                onRefresh = viewModel::refresh,
                onFabClick = { viewModel.showDialog(MangaSourceFeedViewModel.Dialog.Filter) },
                onClickBrowse = { browse(GetRemoteManga.QUERY_POPULAR) },
                onClickLatest = { browse(GetRemoteManga.QUERY_LATEST) },
                onClickSavedSearch = { browse(query = null, savedSearch = it.id) },
                onLongClickFeed = { row, canMoveUp, canMoveDown ->
                    viewModel.showDialog(MangaSourceFeedViewModel.Dialog.FeedActions(row, canMoveUp, canMoveDown))
                },
                onClickManga = { navigator.push(MangaRoute(it.id, true)) },
                onClickSearch = { browse(it.nullIfBlank()) },
                onSearchQueryChange = viewModel::search,
                getMangaState = { viewModel.getManga(initialManga = it) },
                navigateUp = { navigator.pop() },
                onWebViewClick = httpSource?.let {
                    {
                        // An extension that fails to give its URL would crash the app
                        runCatching { it.getHomeUrl() }.getOrNull()?.let { url ->
                            navigator.push(WebViewRoute(url = url, initialTitle = it.name, sourceId = it.id))
                        }
                    }
                },
                onSourceSettingClick = { navigator.push(MangaSourcePreferencesRoute(sourceId)) }
                    .takeIf { source is ConfigurableSource },
                onSortFeedClick = { showingOrder = true }
                    .takeIf { state.items.any { it is MangaSourceFeedUI.SourceSavedSearch } },
            )
        }
    }

    val onDismissRequest = viewModel::dismissDialog
    when (val dialog = state.dialog) {
        is MangaSourceFeedViewModel.Dialog.Filter -> {
            val tooManyFeeds = stringResource(TLMR.strings.too_many_in_feed)
            SourceFilterMangaDialog(
                onDismissRequest = onDismissRequest,
                filters = state.filters,
                onReset = viewModel::resetFilters,
                onFilter = {
                    browse(query = state.searchQuery?.nullIfBlank(), filtersJson = viewModel.serializedFilters())
                },
                onUpdate = viewModel::setFilters,
                savedSearches = state.savedSearches,
                onSavedSearch = { search ->
                    onDismissRequest()
                    browse(query = null, savedSearch = search.id)
                },
                onSavedSearchPress = { search ->
                    scope.launch {
                        if (!viewModel.requestAddToFeed(search)) context.toast(tooManyFeeds)
                    }
                },
                onSavedSearchPressDesc = stringResource(TLMR.strings.saved_searches_add_feed),
            )
        }

        is MangaSourceFeedViewModel.Dialog.AddFeed -> SourceFeedAddDialog(
            onDismissRequest = onDismissRequest,
            name = dialog.name,
            addFeed = {
                viewModel.createFeed(dialog.savedSearchId)
                onDismissRequest()
            },
        )

        is MangaSourceFeedViewModel.Dialog.DeleteFeed -> SourceFeedDeleteDialog(
            onDismissRequest = onDismissRequest,
            deleteFeed = {
                viewModel.deleteFeed(dialog.feed)
                onDismissRequest()
            },
        )

        is MangaSourceFeedViewModel.Dialog.FeedActions -> FeedActionsDialog(
            feed = dialog.row.feed,
            title = dialog.row.savedSearch.name,
            canMoveUp = dialog.canMoveUp,
            canMoveDown = dialog.canMoveDown,
            onDismissRequest = onDismissRequest,
            onClickDelete = { viewModel.showDialog(MangaSourceFeedViewModel.Dialog.DeleteFeed(it)) },
            onMoveUp = viewModel::moveUp,
            onMoveDown = viewModel::moveDown,
        )

        is MangaSourceFeedViewModel.Dialog.SortAlphabetically -> FeedSortAlphabeticallyDialog(
            onDismissRequest = onDismissRequest,
            onSort = viewModel::sortAlphabetically,
        )

        null -> Unit
    }
}
