package eu.kanade.presentation.browse.manga

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.ui.model.matches
import eu.kanade.presentation.browse.GlobalSearchErrorResultItem
import eu.kanade.presentation.browse.GlobalSearchLoadingResultItem
import eu.kanade.presentation.browse.GlobalSearchResultItem
import eu.kanade.presentation.browse.manga.components.GlobalMangaSearchCardRow
import eu.kanade.presentation.browse.manga.components.GlobalMangaSearchToolbar
import eu.kanade.presentation.components.BulkSelectionToolbar
import eu.kanade.presentation.components.ReadFilterRow
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.ui.browse.bulk.BulkFavoriteState
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSearchItemResult
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSearchViewModel
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSourceFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.app.di.appGraph
import neonmanga.feature.mascot.SearchFoundNothing
import neonmanga.feature.mascot.searchFoundNothing
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold

@Composable
fun GlobalMangaSearchScreen(
    state: MangaSearchViewModel.State,
    navigateUp: () -> Unit,
    onChangeSearchQuery: (String?) -> Unit,
    onSearch: (String) -> Unit,
    onChangeSearchFilter: (MangaSourceFilter) -> Unit,
    onToggleResults: () -> Unit,
    onRefresh: () -> Unit,
    getManga: @Composable (Manga) -> State<Manga>,
    onClickSource: (CatalogueSource) -> Unit,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    bulkState: BulkFavoriteState<Manga> = BulkFavoriteState(),
    onClearSelection: () -> Unit = {},
    onAddSelection: () -> Unit = {},
) {
    val context = LocalContext.current
    val modePreferences = remember { context.appGraph.modePreferences }
    val readFilter by remember { modePreferences.readFilterFlow() }
        .collectAsState(initial = remember { modePreferences.currentReadFilter() })

    Scaffold(
        topBar = { scrollBehavior ->
            Column {
                if (bulkState.selectionMode) {
                    BulkSelectionToolbar(
                        selectedCount = bulkState.selection.size,
                        isRunning = bulkState.isRunning,
                        onClickClearSelection = onClearSelection,
                        onChangeCategoryClick = onAddSelection,
                    )
                } else {
                    GlobalMangaSearchToolbar(
                        searchQuery = state.searchQuery,
                        progress = state.progress,
                        total = state.total,
                        navigateUp = navigateUp,
                        onChangeSearchQuery = onChangeSearchQuery,
                        onSearch = onSearch,
                        sourceFilter = state.sourceFilter,
                        onChangeSearchFilter = onChangeSearchFilter,
                        onlyShowHasResults = state.onlyShowHasResults,
                        onToggleResults = onToggleResults,
                        onRefresh = onRefresh,
                        scrollBehavior = scrollBehavior,
                    )
                }
                ReadFilterRow()
            }
        },
    ) { paddingValues ->
        GlobalSearchContent(
            // Every source answered, and none had anything
            nothingFound = !state.searchQuery.isNullOrBlank() &&
                searchFoundNothing(state.items.values.map { (it as? MangaSearchItemResult.Success)?.result?.size }),
            items = state.filteredItems.filterKeys { readFilter.matches(it.id) },
            isRefreshing = state.isRefreshing,
            canRefresh = state.total > 0,
            onRefresh = onRefresh,
            contentPadding = paddingValues,
            getManga = getManga,
            onClickSource = onClickSource,
            onClickItem = onClickItem,
            onLongClickItem = onLongClickItem,
            selection = bulkState.selection.mapTo(HashSet()) { it.id },
        )
    }
}

@Composable
internal fun GlobalSearchContent(
    items: Map<CatalogueSource, MangaSearchItemResult>,
    isRefreshing: Boolean,
    canRefresh: Boolean,
    onRefresh: () -> Unit,
    contentPadding: PaddingValues,
    getManga: @Composable (Manga) -> State<Manga>,
    onClickSource: (CatalogueSource) -> Unit,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    fromSourceId: Long? = null,
    selection: Set<Long> = emptySet(),
    nothingFound: Boolean = false,
) {
    PullRefresh(
        refreshing = isRefreshing,
        enabled = canRefresh,
        onRefresh = onRefresh,
        indicatorPadding = contentPadding,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            if (nothingFound) {
                item(key = "monster-nothing-found") { SearchFoundNothing() }
            }
            items.forEach { (source, result) ->
                item(key = source.id) {
                    GlobalSearchResultItem(
                        title = fromSourceId?.let {
                            "▶ ${source.name}".takeIf { source.id == fromSourceId }
                        } ?: source.name,
                        subtitle = LocaleHelper.getLocalizedDisplayName(source.lang),
                        onClick = { onClickSource(source) },
                        modifier = Modifier.animateItem(),
                    ) {
                        when (result) {
                            MangaSearchItemResult.Loading -> {
                                GlobalSearchLoadingResultItem()
                            }

                            is MangaSearchItemResult.Success -> {
                                GlobalMangaSearchCardRow(
                                    titles = result.result,
                                    getManga = getManga,
                                    onClick = onClickItem,
                                    onLongClick = onLongClickItem,
                                    selection = selection,
                                )
                            }

                            is MangaSearchItemResult.Error -> {
                                GlobalSearchErrorResultItem(message = result.throwable.message)
                            }
                        }
                    }
                }
            }
        }
    }
}
