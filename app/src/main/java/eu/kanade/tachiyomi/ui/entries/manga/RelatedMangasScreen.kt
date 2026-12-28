package eu.kanade.tachiyomi.ui.entries.manga

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.entries.components.RecommendationsGrid
import mihon.app.di.appGraph
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

/** The Recommendations page of an entry: what the four tiers found, see [MangaViewModel.State.Success]. */
@Composable
fun RelatedMangasScreen(
    successState: MangaViewModel.State.Success,
    navigateUp: () -> Unit,
    onRelatedClick: (Manga) -> Unit,
    onRelatedLongClick: (Manga) -> Unit,
    onRelatedMediaClick: (RelatedMedia) -> Unit,
    onRelatedMediaLongClick: (RelatedMedia) -> Unit,
) {
    val libraryPreferences = LocalContext.current.appGraph.libraryPreferences
    val columns = getColumnsPreference(LocalConfiguration.current.orientation, libraryPreferences)

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(TLMR.strings.label_recommendations),
                subtitle = successState.manga.title,
                navigateUp = navigateUp,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        when {
            successState.isLoadingRecommendations -> LoadingScreen(Modifier.padding(contentPadding))

            successState.recommendations.isEmpty() -> EmptyScreen(
                message = stringResource(TLMR.strings.recommendations_empty),
                modifier = Modifier.padding(contentPadding),
            )

            else -> RecommendationsGrid(
                items = successState.recommendations,
                columns = columns,
                contentPadding = contentPadding,
                titleOf = { it.title },
                coverOf = { it.asMangaCover() },
                onRelatedClick = onRelatedClick,
                onRelatedLongClick = onRelatedLongClick,
                onRelatedMediaClick = onRelatedMediaClick,
                onRelatedMediaLongClick = onRelatedMediaLongClick,
            )
        }
    }
}

private fun getColumnsPreference(orientation: Int, libraryPreferences: LibraryPreferences): GridCells {
    val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) {
        libraryPreferences.mangaLandscapeColumns
    } else {
        libraryPreferences.mangaPortraitColumns
    }.get()
    return if (columns == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(columns)
}
