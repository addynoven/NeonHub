package eu.kanade.tachiyomi.ui.browse.anime.migration.sources

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.SourceSearchArea
import eu.kanade.presentation.browse.anime.MigrateAnimeSourceScreen
import eu.kanade.presentation.browse.sourceNameMatches
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MigrateAnimeRoute
import neonmanga.core.NeonSite
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun migrateAnimeSourceTab(): TabContent {
    val uriHandler = LocalUriHandler.current
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<MigrateAnimeSourceViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }

    return TabContent(
        titleRes = AYMR.strings.label_migration_anime,
        actions = persistentListOf(
            AppBar.Action(
                title = stringResource(MR.strings.migration_help_guide),
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                onClick = {
                    uriHandler.openUri(NeonSite.SOURCE_MIGRATION)
                },
            ),
        ),
        content = { contentPadding, _ ->
            SourceSearchArea(searchQuery, { searchQuery = it }, contentPadding) { listPadding ->
                MigrateAnimeSourceScreen(
                    state = state.copy(
                        items = state.items.filter { sourceNameMatches(it.first.name, searchQuery) }.toImmutableList(),
                    ),
                    contentPadding = listPadding,
                    onClickItem = { source ->
                        navigator.push(MigrateAnimeRoute(source.id))
                    },
                    onToggleSortingDirection = viewModel::toggleSortingDirection,
                    onToggleSortingMode = viewModel::toggleSortingMode,
                )
            }
        },
    )
}
