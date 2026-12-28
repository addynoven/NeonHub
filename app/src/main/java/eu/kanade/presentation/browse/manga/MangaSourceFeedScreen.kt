package eu.kanade.presentation.browse.manga

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.browse.GlobalSearchErrorResultItem
import eu.kanade.presentation.browse.GlobalSearchLoadingResultItem
import eu.kanade.presentation.browse.GlobalSearchResultItem
import eu.kanade.presentation.browse.anime.SourceFeedToolbar
import eu.kanade.presentation.browse.anime.components.BrowseSourceFloatingActionButton
import eu.kanade.presentation.browse.components.FeedOrderListItem
import eu.kanade.presentation.browse.manga.components.GlobalMangaSearchCardRow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.ui.browse.manga.source.feed.MangaSourceFeedState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.anime.model.FeedSavedSearch
import tachiyomi.domain.source.anime.model.SavedSearch
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.material.topSmallPaddingValues
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus

// The page of one manga or novel source. Adapted from Komikku's SourceFeedScreen and SourceFeedOrderScreen.

sealed class MangaSourceFeedUI {
    abstract val id: Long
    abstract val results: List<Manga>?
    abstract fun withResults(results: List<Manga>?): MangaSourceFeedUI

    data class Latest(override val results: List<Manga>?) : MangaSourceFeedUI() {
        override val id: Long = -1
        override fun withResults(results: List<Manga>?) = copy(results = results)
    }

    data class Browse(override val results: List<Manga>?) : MangaSourceFeedUI() {
        override val id: Long = -2
        override fun withResults(results: List<Manga>?) = copy(results = results)
    }

    data class SourceSavedSearch(
        val feed: FeedSavedSearch,
        val savedSearch: SavedSearch,
        override val results: List<Manga>?,
    ) : MangaSourceFeedUI() {
        override val id: Long get() = feed.id
        override fun withResults(results: List<Manga>?) = copy(results = results)
    }
}

@Composable
fun MangaSourceFeedScreen(
    name: String,
    state: MangaSourceFeedState,
    onRefresh: () -> Unit,
    onFabClick: () -> Unit,
    onClickBrowse: () -> Unit,
    onClickLatest: () -> Unit,
    onClickSavedSearch: (SavedSearch) -> Unit,
    onLongClickFeed: (MangaSourceFeedUI.SourceSavedSearch, Boolean, Boolean) -> Unit,
    onClickManga: (Manga) -> Unit,
    onClickSearch: (String) -> Unit,
    onSearchQueryChange: (String?) -> Unit,
    getMangaState: @Composable (Manga) -> State<Manga>,
    navigateUp: () -> Unit,
    onWebViewClick: (() -> Unit)?,
    onSourceSettingClick: (() -> Unit)?,
    onSortFeedClick: (() -> Unit)?,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            SourceFeedToolbar(
                title = name,
                searchQuery = state.searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                scrollBehavior = scrollBehavior,
                onClickSearch = onClickSearch,
                navigateUp = navigateUp,
                onRefreshClick = onRefresh,
                onWebViewClick = onWebViewClick,
                onSourceSettingClick = onSourceSettingClick,
                onSortFeedClick = onSortFeedClick,
            )
        },
        floatingActionButton = {
            BrowseSourceFloatingActionButton(
                isVisible = state.filters.isNotEmpty(),
                onFabClick = onFabClick,
            )
        },
    ) { paddingValues ->
        Crossfade(targetState = state.isLoading, label = "manga_source_feed") { isLoading ->
            if (isLoading) {
                LoadingScreen()
            } else {
                PullRefresh(
                    refreshing = state.isRefreshing,
                    enabled = true,
                    onRefresh = onRefresh,
                    indicatorPadding = paddingValues,
                ) {
                    MangaSourceFeedList(
                        items = state.items,
                        errors = state.errors,
                        paddingValues = paddingValues,
                        getMangaState = getMangaState,
                        onClickBrowse = onClickBrowse,
                        onClickLatest = onClickLatest,
                        onClickSavedSearch = onClickSavedSearch,
                        onLongClickFeed = onLongClickFeed,
                        onClickManga = onClickManga,
                    )
                }
            }
        }
    }
}

@Composable
private fun MangaSourceFeedList(
    items: ImmutableList<MangaSourceFeedUI>,
    errors: Map<Long, Throwable>,
    paddingValues: PaddingValues,
    getMangaState: @Composable (Manga) -> State<Manga>,
    onClickBrowse: () -> Unit,
    onClickLatest: () -> Unit,
    onClickSavedSearch: (SavedSearch) -> Unit,
    onLongClickFeed: (MangaSourceFeedUI.SourceSavedSearch, Boolean, Boolean) -> Unit,
    onClickManga: (Manga) -> Unit,
) {
    val savedRows = items.filterIsInstance<MangaSourceFeedUI.SourceSavedSearch>()
    ScrollbarLazyColumn(
        contentPadding = paddingValues + topSmallPaddingValues,
    ) {
        itemsIndexed(
            items,
            key = { _, it -> "manga-source-feed-${it.id}" },
        ) { _, item ->
            GlobalSearchResultItem(
                modifier = Modifier.animateItem(),
                title = when (item) {
                    is MangaSourceFeedUI.Latest -> stringResource(MR.strings.latest)
                    is MangaSourceFeedUI.Browse -> stringResource(MR.strings.browse)
                    is MangaSourceFeedUI.SourceSavedSearch -> item.savedSearch.name
                },
                subtitle = null,
                onClick = when (item) {
                    is MangaSourceFeedUI.Latest -> onClickLatest

                    is MangaSourceFeedUI.Browse -> onClickBrowse

                    is MangaSourceFeedUI.SourceSavedSearch -> {
                        { onClickSavedSearch(item.savedSearch) }
                    }
                },
                onLongClick = (item as? MangaSourceFeedUI.SourceSavedSearch)?.let { row ->
                    {
                        val position = savedRows.indexOf(row)
                        onLongClickFeed(row, position > 0, position < savedRows.lastIndex)
                    }
                },
            ) {
                val results = item.results
                val error = errors[item.id]
                when {
                    results == null -> GlobalSearchLoadingResultItem()

                    error != null -> GlobalSearchErrorResultItem(
                        message = with(LocalContext.current) { error.formattedMessage },
                    )

                    results.isEmpty() -> GlobalSearchErrorResultItem(
                        message = stringResource(MR.strings.no_results_found),
                    )

                    else -> GlobalMangaSearchCardRow(
                        titles = results,
                        getManga = getMangaState,
                        onClick = onClickManga,
                        onLongClick = onClickManga,
                    )
                }
            }
        }
    }
}

@Composable
fun MangaSourceFeedOrderScreen(
    state: MangaSourceFeedState,
    onClickDelete: (FeedSavedSearch) -> Unit,
    onClickMoveUp: (FeedSavedSearch) -> Unit,
    onClickMoveDown: (FeedSavedSearch) -> Unit,
    onClickSortAlphabetically: () -> Unit,
    navigateUp: () -> Unit,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                titleContent = { AppBarTitle(stringResource(TLMR.strings.action_sort_feed)) },
                navigateUp = navigateUp,
                actions = {
                    persistentListOf(
                        AppBar.Action(
                            title = stringResource(MR.strings.action_sort),
                            icon = Icons.Outlined.SortByAlpha,
                            onClick = onClickSortAlphabetically,
                        ),
                    )
                },
                isActionMode = false,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        val feeds = state.items.filterIsInstance<MangaSourceFeedUI.SourceSavedSearch>()
        when {
            state.isLoading -> LoadingScreen()

            feeds.isEmpty() -> EmptyScreen(stringRes = MR.strings.empty_screen)

            else -> LazyColumn(
                contentPadding = paddingValues + topSmallPaddingValues +
                    PaddingValues(horizontal = MaterialTheme.padding.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                itemsIndexed(
                    items = feeds,
                    key = { _, feed -> "feed-${feed.feed.id}" },
                ) { index, feed ->
                    FeedOrderListItem(
                        modifier = Modifier.animateItem(),
                        title = feed.savedSearch.name,
                        canMoveUp = index != 0,
                        canMoveDown = index != feeds.lastIndex,
                        onMoveUp = { onClickMoveUp(feed.feed) },
                        onMoveDown = { onClickMoveDown(feed.feed) },
                        onDelete = { onClickDelete(feed.feed) },
                    )
                }
            }
        }
    }
}
