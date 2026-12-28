package eu.kanade.tachiyomi.ui.recents

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.history.HistoryEntry
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.anime.DuplicateAnimeDialog
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialog
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialogScreenModel
import eu.kanade.tachiyomi.ui.entries.anime.cast.AnimeCastDialogs
import eu.kanade.tachiyomi.ui.entries.anime.cast.rememberAnimeCastController
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryViewModel
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.player.PlayerActivity
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesItem
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesViewModel
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.core.navigation.AnimeRoute
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.EpisodeOptionsDialogRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MigrateSeasonSelectRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

/** What Recents can do with anime. */
class RecentsAnimeActions(
    val openUpdate: (AnimeUpdatesItem, altPlayer: Boolean) -> Unit,
    val resume: (HistoryEntry) -> Unit,
    /** Plays the picked history entries in order; one is opened as if tapped. */
    val play: (List<HistoryEntry>) -> Unit,
    /** Casting is offered only while there is a device to send to. */
    val castUpdates: ((List<AnimeUpdatesItem>) -> Unit)?,
    val castHistory: ((List<HistoryEntry>) -> Unit)?,
)

/** The dialogs and events of the two anime view models, which the list itself does not draw. */
@Composable
fun recentsAnimeActions(
    context: Context,
    snackbarHostState: SnackbarHostState,
    removals: RecentsRemovals,
): RecentsAnimeActions {
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val updates = metroViewModel<AnimeUpdatesViewModel>()
    val updatesState by updates.state.collectAsStateWithLifecycle()
    val history = metroViewModel<AnimeHistoryViewModel>()
    val historyState by history.state.collectAsStateWithLifecycle()
    val cast = rememberAnimeCastController()

    suspend fun openEpisode(episode: Episode?) {
        if (episode == null) {
            snackbarHostState.showSnackbar(context.stringResource(AYMR.strings.no_next_episode))
            return
        }
        val external = context.appGraph.playerPreferences.alwaysUseExternalPlayer().get()
        MainActivity.startPlayerActivity(context, episode.animeId, episode.id, external)
    }

    AnimeCastDialogs(cast)

    val dismiss = { history.setDialog(null) }
    when (val dialog = historyState.dialog) {
        is AnimeHistoryViewModel.Dialog.DuplicateAnime -> DuplicateAnimeDialog(
            anime = dialog.anime,
            onOpenDuplicate = { navigator.push(AnimeRoute(it)) },
            onDismissRequest = dismiss,
            onConfirm = { history.addFavorite(dialog.anime) },
            onOpenAnime = { navigator.push(AnimeRoute(dialog.duplicate.id)) },
            onMigrate = { history.showMigrateDialog(dialog.anime, dialog.duplicate) },
        )

        is AnimeHistoryViewModel.Dialog.ChangeCategory -> ChangeCategoryDialog(
            initialSelection = dialog.initialSelection,
            onDismissRequest = dismiss,
            onEditCategories = { navigator.push(CategoryRoute) },
            onConfirm = { include, _ -> history.moveAnimeToCategoriesAndAddToLibrary(dialog.anime, include) },
        )

        is AnimeHistoryViewModel.Dialog.Migrate -> MigrateAnimeDialog(
            oldAnime = dialog.oldAnime,
            newAnime = dialog.newAnime,
            screenModel = metroViewModel<MigrateAnimeDialogScreenModel>(),
            onDismissRequest = dismiss,
            onClickTitle = { navigator.push(AnimeRoute(dialog.oldAnime.id)) },
            onClickSeasons = { navigator.push(MigrateSeasonSelectRoute(dialog.oldAnime.id, dialog.newAnime.id)) },
            onPopScreen = { navigator.replace(AnimeRoute(dialog.oldAnime.id)) },
        )

        // Recents asks before clearing on its own, for every kind it shows
        is AnimeHistoryViewModel.Dialog.DeleteAll, null -> {}
    }

    val updatesDialog = updatesState.dialog
    if (updatesDialog is AnimeUpdatesViewModel.Dialog.ShowQualities) {
        LaunchedEffect(updatesDialog) {
            updates.setDialog(null)
            navigator.push(
                EpisodeOptionsDialogRoute(
                    useExternalDownloader = updates.useExternalDownloader,
                    episodeTitle = updatesDialog.episodeTitle,
                    episodeId = updatesDialog.episodeId,
                    animeId = updatesDialog.animeId,
                    sourceId = updatesDialog.sourceId,
                ),
            )
        }
    }

    LaunchedEffect(Unit) {
        history.events.collect { event ->
            when (event) {
                AnimeHistoryViewModel.Event.InternalError ->
                    launch { snackbarHostState.showOnce(context.stringResource(MR.strings.internal_error)) }

                AnimeHistoryViewModel.Event.HistoryCleared ->
                    launch { snackbarHostState.showOnce(context.stringResource(MR.strings.clear_history_completed)) }

                is AnimeHistoryViewModel.Event.EntriesRemoved -> removals.add(
                    message = context.stringResource(MR.strings.history_removed),
                    undoLabel = context.stringResource(MR.strings.history_undo),
                    undo = { history.restoreHistory(event.historyIds) },
                    commit = { history.commitRemoval(event.historyIds) },
                )

                is AnimeHistoryViewModel.Event.OpenEpisode -> openEpisode(event.episode)

                is AnimeHistoryViewModel.Event.CastEpisode -> {
                    val anime = history.getAnime(event.episode.animeId)
                    if (anime != null) cast.send(anime, listOf(event.episode))
                }
            }
        }
    }

    return RecentsAnimeActions(
        openUpdate = { item, altPlayer ->
            val external = context.appGraph.playerPreferences.alwaysUseExternalPlayer().get() != altPlayer
            val update = item.update
            scope.launchIO {
                MainActivity.startPlayerActivity(context, update.animeId, update.episodeId, external, update.sourceId)
            }
        },
        resume = { history.getNextEpisodeForAnime(it.titleId, it.itemId, toCast = cast.castsTappedEpisodes) },
        play = { entries ->
            scope.launch {
                val single = entries.singleOrNull()
                if (single != null) {
                    openEpisode(history.getEpisode(single.itemId))
                } else {
                    val queue = entries.map { it.titleId to it.itemId }
                    context.startActivity(PlayerActivity.newQueueIntent(context, queue))
                }
            }
        },
        castUpdates = { items: List<AnimeUpdatesItem> ->
            scope.launchIO {
                val episodes = updates.castEpisodes(items)
                if (episodes.isNotEmpty()) withUIContext { cast.send(episodes, onDispatched = {}) }
            }
            Unit
        }.takeIf { cast.canSendEpisodes },
        castHistory = { entries: List<HistoryEntry> ->
            scope.launch {
                val episodes = history.castEpisodes(entries)
                if (episodes.isNotEmpty()) cast.send(episodes, onDispatched = {})
            }
            Unit
        }.takeIf { cast.canSendEpisodes },
    )
}
