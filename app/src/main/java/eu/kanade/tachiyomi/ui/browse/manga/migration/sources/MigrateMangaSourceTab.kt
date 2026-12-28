package eu.kanade.tachiyomi.ui.browse.manga.migration.sources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.SourceSearchArea
import eu.kanade.presentation.browse.manga.MigrateMangaSourceScreen
import eu.kanade.presentation.browse.sourceNameMatches
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MigrateMangaRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Help
import neonmanga.core.NeonSite
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun migrateMangaSourceTab(): TabContent {
    val uriHandler = LocalUriHandler.current
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<MigrateMangaSourceViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }

    return TabContent(
        titleRes = MR.strings.label_migration,
        actions = listOf(
            AppBar.Action(
                title = stringResource(MR.strings.migration_help_guide),
                icon = MaterialSymbols.AutoMirroredRounded.Help,
                onClick = {
                    uriHandler.openUri(NeonSite.SOURCE_MIGRATION)
                },
            ),
        ),
        content = { contentPadding, _ ->
            SourceSearchArea(searchQuery, { searchQuery = it }, contentPadding) { listPadding ->
                MigrateMangaSourceScreen(
                    state = state.copy(
                        items = state.items.filter { sourceNameMatches(it.first.name, searchQuery) },
                    ),
                    contentPadding = listPadding,
                    onClickItem = { source ->
                        navigator.push(MigrateMangaRoute(source.id))
                    },
                    onToggleSortingDirection = viewModel::toggleSortingDirection,
                    onToggleSortingMode = viewModel::toggleSortingMode,
                )
            }
        },
    )
}
