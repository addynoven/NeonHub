package eu.kanade.presentation.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.ui.browse.smartsearch.recommendationLongPressRoute
import eu.kanade.tachiyomi.ui.browse.smartsearch.recommendationTapRoute
import eu.kanade.tachiyomi.ui.library.recs.BatchRecommendationsViewModel
import mihon.core.navigation.LocalNavigator
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.plus

/** Recommendations merged for the selected library entries, most recommended first. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BatchRecommendationsScreen(anime: Boolean, ids: List<Long>) {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<BatchRecommendationsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(anime, ids) { viewModel.start(anime, ids) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TLMR.strings.batch_recommendations),
                navigateUp = navigator::pop,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        when (val current = state) {
            is BatchRecommendationsViewModel.State.Idle -> Unit

            is BatchRecommendationsViewModel.State.Running -> Column(
                modifier = Modifier.fillMaxWidth().padding(contentPadding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                LinearProgressIndicator(
                    // current is the title being looked up, so the ones before it are done
                    progress = { if (current.total == 0) 0f else (current.current - 1) / current.total.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(text = stringResource(TLMR.strings.batch_recommendations_progress, current.current, current.total))
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            is BatchRecommendationsViewModel.State.Done -> if (current.results.isEmpty()) {
                EmptyScreen(
                    message = stringResource(TLMR.strings.recommendations_empty),
                    modifier = Modifier.padding(contentPadding),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 110.dp),
                    contentPadding = contentPadding + PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(current.results, key = { it.media.providerId + it.media.externalId }) { item ->
                        val media = item.media
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        navigator.push(recommendationTapRoute(media.title, media.isAnime, anime, null))
                                    },
                                    onLongClick = {
                                        navigator.push(recommendationLongPressRoute(media.title, media.isAnime))
                                    },
                                ),
                        ) {
                            Card(shape = MaterialTheme.shapes.small) {
                                AsyncImage(
                                    model = media.coverUrl,
                                    contentDescription = media.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                                )
                            }
                            Text(
                                text = media.title,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            Text(
                                text = stringResource(TLMR.strings.batch_recommendations_count, item.count),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
