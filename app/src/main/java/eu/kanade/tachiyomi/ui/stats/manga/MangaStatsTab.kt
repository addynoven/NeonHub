package eu.kanade.tachiyomi.ui.stats.manga

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.ReadFilterRow
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.more.stats.MangaStatsScreenContent
import eu.kanade.presentation.more.stats.StatsScreenState
import eu.kanade.tachiyomi.ui.stats.includeReadAction
import mihon.core.navigation.LocalNavigator
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun mangaStatsTab(): TabContent {
    val navigator = LocalNavigator.current

    val viewModel = metroViewModel<MangaStatsViewModel>()
    val state by viewModel.state.collectAsState()

    if (state is StatsScreenState.Loading) {
        LoadingScreen()
    }

    // SY -->
    val includesRead by viewModel.includesRead.collectAsState()
    // SY <--

    return TabContent(
        titleRes = AYMR.strings.label_manga,
        content = { contentPadding, _ ->

            Column(Modifier.padding(top = contentPadding.calculateTopPadding())) {
                ReadFilterRow()
                if (state is StatsScreenState.Loading) {
                    LoadingScreen()
                } else {
                    MangaStatsScreenContent(
                        state = state as StatsScreenState.SuccessManga,
                        paddingValues = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    )
                }
            }
        },
        navigateUp = navigator::pop,
        // SY -->
        actions = listOf(includeReadAction(includesRead, viewModel::toggleIncludeRead)),
        // SY <--
    )
}
