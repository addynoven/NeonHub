package eu.kanade.tachiyomi.ui.home.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.core.navigation.EditHomeRoute
import mihon.core.navigation.HomeRecentsRoute
import mihon.core.navigation.LocalNavigator
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

private const val GRID_COLUMNS = 3
private const val GRID_CARDS = 6
private val ROW_COVER_WIDTH = 108.dp

/** The Home page: the continue banner and rows of covers, each a search of its own. */
@Composable
fun NeonHomeScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val viewModel = metroViewModel<NeonHomeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.onShown() }

    val openCard: (HomeCard) -> Unit = { card -> scope.launch { navigator.push(viewModel.routeFor(card)) } }
    val openRow: (HomeRow) -> Unit = { row -> scope.launch { viewModel.routeFor(row)?.let(navigator::push) } }
    val resume: (HomeBanner) -> Unit = { banner ->
        if (banner.isAnime) {
            scope.launch {
                val external = context.appGraph.playerPreferences.alwaysUseExternalPlayer().get()
                MainActivity.startPlayerActivity(context, banner.entryId, banner.itemId, external)
            }
        } else {
            context.startActivity(ReaderActivity.newIntent(context, banner.entryId, banner.itemId))
        }
    }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.label_home),
                actions = {
                    AppBarActions(
                        persistentListOf(
                            AppBar.Action(
                                title = stringResource(TLMR.strings.label_recents),
                                icon = Icons.Outlined.History,
                                onClick = { navigator.push(HomeRecentsRoute) },
                            ),
                            AppBar.Action(
                                title = stringResource(TLMR.strings.home_edit),
                                icon = Icons.Outlined.Edit,
                                onClick = { navigator.push(EditHomeRoute) },
                            ),
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_webview_refresh),
                                onClick = viewModel::refresh,
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val content = state.content
        if (content == null) {
            LoadingScreen(Modifier.padding(contentPadding))
            return@Scaffold
        }
        val rows = content.rows.filterNot { it.cards == null && it.spec.key in state.failed }
        if (rows.isEmpty()) {
            EmptyScreen(TLMR.strings.home_empty, modifier = Modifier.padding(contentPadding))
            return@Scaffold
        }
        ScrollbarLazyColumn(contentPadding = contentPadding) {
            items(rows, key = { it.spec.key }) { row ->
                when {
                    row.spec.key == HomeRowKeys.CONTINUE ->
                        content.banner?.let { banner -> HomeContinueBanner(banner) { resume(banner) } }

                    else -> {
                        LaunchedEffect(row.spec) { viewModel.onRowShown(row) }
                        HomeRowSection(row, onClickTitle = { openRow(row) }, onClickCard = openCard)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeRowSection(row: HomeRow, onClickTitle: () -> Unit, onClickCard: (HomeCard) -> Unit) {
    val (title, subtitle) = homeRowTitle(row)
    Column {
        HomeRowHeader(title, subtitle, onClickTitle)
        val cards = row.cards
        when {
            // Two lines of three
            row.spec.key == HomeRowKeys.BECAUSE -> Column(
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.small),
            ) {
                cards.orEmpty().take(GRID_CARDS).chunked(GRID_COLUMNS).forEach { line ->
                    Row {
                        line.forEach { card ->
                            HomeCover(card, onClick = { onClickCard(card) }, modifier = Modifier.weight(1f))
                        }
                        repeat(GRID_COLUMNS - line.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }

            cards == null -> Row(
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                repeat(GRID_COLUMNS) {
                    Box(
                        Modifier
                            .width(ROW_COVER_WIDTH)
                            .aspectRatio(2f / 3f)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
            }

            else -> LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = MaterialTheme.padding.small),
            ) {
                items(cards) { card ->
                    HomeCover(card, onClick = { onClickCard(card) }, modifier = Modifier.width(ROW_COVER_WIDTH))
                }
            }
        }
    }
}
