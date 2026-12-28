package eu.kanade.tachiyomi.ui.browse.manga.source

import eu.kanade.presentation.browse.SourceSearchArea
import eu.kanade.presentation.browse.searchSources
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined._18UpRating
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.manga.MangaSourceOptionsDialog
import eu.kanade.presentation.browse.manga.MangaSourceUiModel
import eu.kanade.presentation.browse.manga.MangaSourcesScreen
import eu.kanade.presentation.category.SourceCategoryPickerDialog
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import mihon.core.navigation.BrowseMangaSourceRoute
import mihon.core.navigation.DownloadedTitlesRoute
import mihon.core.navigation.GlobalMangaSearchRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaSourceFeedRoute
import mihon.core.navigation.SourceCategoriesRoute
import mihon.core.navigation.MangaSourcesFilterRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.TravelExplore
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.entries.manga.LocalMangaSource

@Composable
fun mangaSourcesTab(novelsOnly: Boolean = false): TabContent {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<MangaSourcesViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    val filteredState = remember(state, novelsOnly) {
        val kept = mutableListOf<MangaSourceUiModel>()
        var pendingHeader: MangaSourceUiModel.Header? = null
        state.items.forEach { entry ->
            when (entry) {
                is MangaSourceUiModel.Header -> pendingHeader = entry

                // Novels have their own downloads inside the manga list
                MangaSourceUiModel.Downloads -> if (!novelsOnly) kept.add(entry)

                is MangaSourceUiModel.Item -> {
                    if (LnReaderNovelSource.isLnReaderId(entry.source.id) == novelsOnly) {
                        pendingHeader?.let {
                            kept.add(it)
                            pendingHeader = null
                        }
                        kept.add(entry)
                    }
                }
            }
        }
        state.copy(items = kept)
    }
    val shownState = filteredState.copy(
        items = filteredState.items.searchSources(
            query = searchQuery,
            isHeader = { it is MangaSourceUiModel.Header },
            sourceName = { (it as? MangaSourceUiModel.Item)?.source?.name },
        ),
    )

    return TabContent(
        titleRes = if (novelsOnly) TLMR.strings.label_novel_sources else AYMR.strings.label_manga_sources,
        actions = listOf(
            AppBar.Action(
                title = stringResource(MR.strings.action_global_search),
                icon = MaterialSymbols.Rounded.TravelExplore,
                onClick = { navigator.push(GlobalMangaSearchRoute()) },
            ),
            // KMK -->
            AppBar.Action(
                title = stringResource(MR.strings.action_hide_nsfw),
                icon = Icons.Outlined._18UpRating,
                iconTint = if (viewModel.hideNsfw) MaterialTheme.colorScheme.error else null,
                onClick = viewModel::toggleHideNsfw,
            ),
            // KMK <--
            AppBar.Action(
                title = stringResource(MR.strings.action_filter),
                icon = MaterialSymbols.Rounded.FilterList,
                onClick = { navigator.push(MangaSourcesFilterRoute) },
            ),
        ),
        content = { contentPadding, snackbarHostState ->
            SourceSearchArea(searchQuery, { searchQuery = it }, contentPadding) { listPadding ->
                MangaSourcesScreen(
                    state = shownState,
                    contentPadding = listPadding,
                    onClickItem = { source, listing ->
                        // SY -->
                        // The local manga source shares its id with the local anime source, so their saved
                        // searches would mix on a page of its own
                        val route = when {
                            listing == BrowseMangaSourceViewModel.Listing.Popular &&
                                viewModel.useNewSourceNavigation &&
                                source.id != LocalMangaSource.ID -> MangaSourceFeedRoute(source.id)

                            else -> BrowseMangaSourceRoute(source.id, listing.query)
                        }
                        navigator.push(route)
                        // SY <--
                    },
                    onClickDownloads = { navigator.push(DownloadedTitlesRoute(anime = false)) },
                    onClickPin = viewModel::togglePin,
                    onLongClickItem = viewModel::showSourceDialog,
                )
            }

            state.dialog?.let { dialog ->
                val source = dialog.source
                if (dialog.pickingCategories) {
                    SourceCategoryPickerDialog(
                        sourceName = source.visualName,
                        selected = source.categories,
                        categories = state.categories,
                        onConfirm = { categories ->
                            viewModel.setCategories(source, categories)
                            viewModel.closeDialog()
                        },
                        onEditCategories = {
                            viewModel.closeDialog()
                            navigator.push(SourceCategoriesRoute)
                        },
                        onDismissRequest = viewModel::closeDialog,
                    )
                    return@let
                }
                MangaSourceOptionsDialog(
                    source = source,
                    onClickPin = {
                        viewModel.togglePin(source)
                        viewModel.closeDialog()
                    },
                    onClickDisable = {
                        viewModel.toggleSource(source)
                        viewModel.closeDialog()
                    },
                    onClickCategories = { viewModel.showCategoriesDialog(source) },
                    onClickToggleDataSaver = {
                        viewModel.toggleExcludeFromMangaDataSaver(source)
                        viewModel.closeDialog()
                    }.takeIf { state.dataSaverEnabled },
                    onDismiss = viewModel::closeDialog,
                )
            }

            val internalErrString = stringResource(MR.strings.internal_error)
            LaunchedEffect(Unit) {
                viewModel.events.collectLatest { event ->
                    when (event) {
                        MangaSourcesViewModel.Event.FailedFetchingSources -> {
                            launch { snackbarHostState.showSnackbar(internalErrString) }
                        }
                    }
                }
            }
        },
    )
}
