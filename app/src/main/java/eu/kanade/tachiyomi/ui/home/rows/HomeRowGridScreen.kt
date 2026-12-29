package eu.kanade.tachiyomi.ui.home.rows

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.screens.LoadingScreen

/** Every cover of one row. */
@Composable
fun HomeRowGridScreen(rowKey: String) {
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val viewModel = metroViewModel<NeonHomeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val forYou = metroViewModel<ForYouViewModel>()
    val forYouState by forYou.state.collectAsStateWithLifecycle()
    // A "For you" row goes by its name among those rows, the others by their key on Home
    val row = state.content?.rows?.firstOrNull { it.spec.key == rowKey }
        ?: forYouState.rows.firstOrNull { it.spec.person == rowKey }
    LaunchedEffect(state.content) { state.content?.let(forYou::onTop) }

    LaunchedEffect(row?.spec) { row?.takeIf { it.forYou == null }?.let(viewModel::onRowShown) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = row?.let { homeRowTitle(it).first },
                navigateUp = { navigator.pop() },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        val cards = row?.cards
        if (cards == null) {
            LoadingScreen(Modifier.padding(contentPadding))
            return@Scaffold
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(108.dp),
            contentPadding = contentPadding,
            modifier = Modifier.padding(horizontal = HomeCoverEdge),
        ) {
            items(cards) { card ->
                HomeCover(card, onClick = { scope.launch { navigator.push(viewModel.routeFor(card)) } })
            }
        }
    }
}
