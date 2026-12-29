package eu.kanade.tachiyomi.ui.home.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.tachiyomi.ui.home.TabEvent
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.core.navigation.AnimeRoute
import mihon.core.navigation.EditHomeRoute
import mihon.core.navigation.HomeRecentsRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowType
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState

private const val GRID_COLUMNS = 3
private const val GRID_CARDS = 6
private val ROW_COVER_WIDTH = 108.dp
private const val FOR_YOU_END = "for-you-end"

/** The Home page: the continue banner and rows of covers, each a search of its own. */
@Composable
fun NeonHomeScreen() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val resultEventBus = LocalResultEventBus.current
    val scope = rememberCoroutineScope()
    val viewModel = metroViewModel<NeonHomeViewModel>()
    var adding by remember { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.onShown() }

    val forYou = metroViewModel<ForYouViewModel>()
    val forYouState by forYou.state.collectAsStateWithLifecycle()
    val forYouOn by forYou.enabled.collectAsState()
    val listState = rememberLazyListState()
    var hiding by remember { mutableStateOf<HomeRow?>(null) }
    LaunchedEffect(Unit) { forYou.onShown() }
    LaunchedEffect(state.content) { state.content?.let(forYou::onTop) }
    // Only while Home is visible: not behind the reader or the player, nor with the app in the background
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { forYou.prepareWhileShown() }
    }
    LaunchedEffect(listState, forYouState.rows) {
        val keys = forYouState.rows.associate { it.spec.key to it.spec.person.orEmpty() }
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.mapNotNull { keys[it.key] } }
            .distinctUntilChanged()
            .collect(forYou::onVisible)
    }
    LaunchedEffect(listState) {
        // Also true of a page too short to scroll, which nobody could scroll to the end of
        snapshotFlow {
            !listState.canScrollForward &&
                listState.layoutInfo.visibleItemsInfo.any { it.key == FOR_YOU_END }
        }
            .distinctUntilChanged()
            .collect(forYou::onEnd)
    }

    val openCard: (HomeCard) -> Unit = { card -> scope.launch { navigator.push(viewModel.routeFor(card)) } }
    val openRow: (HomeRow) -> Unit = { row -> scope.launch { viewModel.routeFor(row)?.let(navigator::push) } }
    val resume: (HomeBanner) -> Unit = { banner ->
        when {
            banner.isFinished -> navigator.push(
                if (banner.isAnime) AnimeRoute(banner.entryId) else MangaRoute(banner.entryId),
            )

            banner.isAnime -> scope.launch {
                val external = context.appGraph.playerPreferences.alwaysUseExternalPlayer().get()
                MainActivity.startPlayerActivity(
                    context,
                    banner.entryId,
                    banner.itemId,
                    external,
                    resumeSaved = banner.resumeAgain,
                )
            }

            else -> context.startActivity(
                ReaderActivity.newIntent(context, banner.entryId, banner.itemId, banner.resumePage),
            )
        }
    }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.label_home),
                actions = {
                    RecentsAction(onClick = { navigator.push(HomeRecentsRoute) })
                    AppBarActions(
                        persistentListOf(
                            AppBar.Action(
                                title = stringResource(TLMR.strings.home_edit),
                                icon = Icons.Outlined.Edit,
                                onClick = { navigator.push(EditHomeRoute) },
                            ),
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_webview_refresh),
                                onClick = {
                                    viewModel.refresh()
                                    forYou.refresh()
                                },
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
        // A row the user added stays and says so when it fails; the app's own rows just stay away
        val rows = content.rows.filterNot {
            it.cards == null && it.spec.type.isAutomatic && it.spec.key in state.failed
        }
        // A first run: no history to go on and no row of the user's own, so only the way in is shown
        val nothingYet = content.banner == null && rows.isEmpty() && forYouState.rows.isEmpty()
        PullRefresh(
            refreshing = state.refreshing,
            enabled = true,
            onRefresh = {
                viewModel.refresh()
                forYou.refresh()
            },
            indicatorPadding = contentPadding,
        ) {
            if (nothingYet) {
                EmptyScreen(
                    stringRes = TLMR.strings.home_welcome,
                    modifier = Modifier.padding(contentPadding),
                    actions = listOf(
                        EmptyScreenAction(
                            stringRes = MR.strings.browse,
                            icon = Icons.Outlined.Explore,
                            onClick = { resultEventBus.sendResult<TabEvent>(TabEvent.Browse()) },
                        ),
                        EmptyScreenAction(
                            stringRes = TLMR.strings.home_add_row,
                            icon = Icons.Outlined.Add,
                            onClick = { adding = true },
                        ),
                    ),
                )
                return@PullRefresh
            }
            ScrollbarLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                items(rows, key = { it.spec.key }) { row ->
                    when {
                        row.spec.key == HomeRowKeys.CONTINUE ->
                            content.banner?.let { banner -> HomeContinueBanner(banner) { resume(banner) } }

                        else -> {
                            LaunchedEffect(row.spec) { viewModel.onRowShown(row) }
                            HomeRowSection(
                                row = row,
                                failed = row.cards == null && row.spec.key in state.failed,
                                onRetry = { viewModel.retry(row.spec) },
                                onClickTitle = { openRow(row) },
                                onClickCard = openCard,
                            )
                        }
                    }
                }
                if (rows.all { it.spec.key == HomeRowKeys.CONTINUE }) {
                    item(key = "hint") { HomeHint(onAddRow = { adding = true }) }
                }
                if (forYouOn) {
                    item(key = "for-you-heading") { ForYouHeading() }
                    items(forYouState.rows, key = { it.spec.key }) { row ->
                        HomeRowSection(
                            row = row,
                            failed = false,
                            onRetry = {},
                            onClickTitle = { openRow(row) },
                            onClickCard = openCard,
                            onLongClick = { hiding = row },
                        )
                    }
                    item(key = FOR_YOU_END) {
                        ForYouFooter(
                            loading = !forYouState.ready || forYouState.preparing || forYouState.more,
                        )
                    }
                }
            }
        }
    }

    hiding?.let { row ->
        HideForYouRowDialog(row, onConfirm = { forYou.hide(row) }, onDismiss = { hiding = null })
    }

    if (adding) {
        AddHomeRowDialog(
            viewModel = viewModel,
            shown = state.content?.rows.orEmpty().mapTo(HashSet()) {
                if (it.spec.type == HomeRowType.BECAUSE) HomeRowKeys.BECAUSE else it.spec.key
            },
            onDismiss = { adding = false },
        )
    }
}

/** The clock that opens Recents. It carries the badge the Recents tab has while Home is off. */
@Composable
private fun RecentsAction(onClick: () -> Unit) {
    val preferences = LocalContext.current.appGraph.libraryPreferences
    val count by produceState(initialValue = 0) {
        combine(
            preferences.newAnimeUpdatesCount.changes(),
            preferences.newMangaUpdatesCount.changes(),
            preferences.newShowUpdatesCount.changes(),
        ) { anime, manga, show -> if (show) anime + manga else 0 }
            .collect { value = it }
    }
    val title = stringResource(TLMR.strings.label_recents)
    val label = if (count > 0) {
        "$title, " + pluralStringResource(MR.plurals.notification_chapters_generic, count = count, count)
    } else {
        title
    }
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = label }) {
        BadgedBox(
            badge = {
                if (count > 0) {
                    // Read out as part of the button's own label
                    Badge(modifier = Modifier.clearAndSetSemantics {}) { Text(count.toString()) }
                }
            },
        ) {
            Icon(Icons.Outlined.History, contentDescription = null)
        }
    }
}

@Composable
private fun HomeHint(onAddRow: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.padding.large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
    ) {
        Text(
            text = stringResource(TLMR.strings.home_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(onClick = onAddRow, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Text(stringResource(TLMR.strings.home_add_row))
        }
    }
}

@Composable
private fun HomeRowSection(
    row: HomeRow,
    failed: Boolean,
    onRetry: () -> Unit,
    onClickTitle: () -> Unit,
    onClickCard: (HomeCard) -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val (title, subtitle) = homeRowTitle(row)
    Column {
        HomeRowHeader(title, subtitle, onClickTitle, onLongClick)
        val cards = row.cards
        when {
            // Two lines of three
            row.grid -> Column(
                modifier = Modifier.padding(horizontal = HomeCoverEdge),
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

            failed -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.padding.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(TLMR.strings.home_row_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(MR.strings.action_retry))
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
                contentPadding = PaddingValues(horizontal = HomeCoverEdge),
            ) {
                items(cards) { card ->
                    HomeCover(
                        card,
                        onClick = { onClickCard(card) },
                        modifier = Modifier.width(ROW_COVER_WIDTH),
                        onLongClick = onLongClick ?: { onClickCard(card) },
                    )
                }
            }
        }
    }
}
