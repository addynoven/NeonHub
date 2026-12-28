package eu.kanade.tachiyomi.ui.browse.anime.source

import eu.kanade.presentation.browse.SourceSearchArea
import eu.kanade.presentation.browse.searchSources
import eu.kanade.presentation.browse.anime.AnimeSourceUiModel
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined._18UpRating
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.anime.AnimeSourceOptionsDialog
import eu.kanade.presentation.browse.anime.AnimeSourcesScreen
import eu.kanade.presentation.category.SourceCategoryPickerDialog
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourceViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import mihon.core.navigation.AnimeSourcesFilterRoute
import mihon.core.navigation.BrowseAnimeSourceRoute
import mihon.core.navigation.DownloadedTitlesRoute
import mihon.core.navigation.GlobalAnimeSearchRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.SourceCategoriesRoute
import mihon.core.navigation.SourceFeedRoute
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun animeSourcesTab(): TabContent {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<AnimeSourcesViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }

    return TabContent(
        titleRes = AYMR.strings.label_anime_sources,
        actions = persistentListOf(
            AppBar.Action(
                title = stringResource(MR.strings.action_global_search),
                icon = Icons.Outlined.TravelExplore,
                onClick = { navigator.push(GlobalAnimeSearchRoute()) },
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
                icon = Icons.Outlined.FilterList,
                onClick = { navigator.push(AnimeSourcesFilterRoute) },
            ),
        ),
        content = { contentPadding, snackbarHostState ->
            SourceSearchArea(searchQuery, { searchQuery = it }, contentPadding) { listPadding ->
                AnimeSourcesScreen(
                    state = state.copy(
                        items = state.items.searchSources(
                            query = searchQuery,
                            isHeader = { it is AnimeSourceUiModel.Header },
                            sourceName = { (it as? AnimeSourceUiModel.Item)?.source?.name },
                        ).toImmutableList(),
                    ),
                    contentPadding = listPadding,
                    onClickItem = { source, listing ->
                        // SY -->
                        val route = when {
                            listing == BrowseAnimeSourceViewModel.Listing.Popular &&
                                viewModel.useNewSourceNavigation -> SourceFeedRoute(source.id)
    
                            else -> BrowseAnimeSourceRoute(source.id, listing.query)
                        }
                        navigator.push(route)
                        // SY <--
                    },
                    onClickDownloads = { navigator.push(DownloadedTitlesRoute(anime = true)) },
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
                AnimeSourceOptionsDialog(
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
                    onDismiss = viewModel::closeDialog,
                )
            }

            val internalErrString = stringResource(MR.strings.internal_error)
            LaunchedEffect(Unit) {
                viewModel.events.collectLatest { event ->
                    when (event) {
                        AnimeSourcesViewModel.Event.FailedFetchingSources -> {
                            launch { snackbarHostState.showSnackbar(internalErrString) }
                        }
                    }
                }
            }
        },
    )
}
