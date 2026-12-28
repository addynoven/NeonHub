package eu.kanade.tachiyomi.ui.recents

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.manga.DuplicateMangaDialog
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialog
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialogScreenModel
import eu.kanade.tachiyomi.ui.category.CategoriesShowMangaEvent
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryViewModel
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.launch
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

/** The dialogs and events of the manga history view model, for manga and novels. */
@Composable
fun RecentsMangaHistoryEffects(
    context: Context,
    snackbarHostState: SnackbarHostState,
    removals: RecentsRemovals,
) {
    val navigator = LocalNavigator.current
    val resultEventBus = LocalResultEventBus.current
    val history = metroViewModel<MangaHistoryViewModel>()
    val state by history.state.collectAsStateWithLifecycle()

    val dismiss = { history.setDialog(null) }
    when (val dialog = state.dialog) {
        is MangaHistoryViewModel.Dialog.DuplicateManga -> DuplicateMangaDialog(
            manga = dialog.manga,
            onOpenDuplicate = { navigator.push(MangaRoute(it)) },
            onDismissRequest = dismiss,
            onConfirm = { history.addFavorite(dialog.manga) },
            onOpenManga = { navigator.push(MangaRoute(dialog.duplicate.id)) },
            onMigrate = { history.showMigrateDialog(dialog.manga, dialog.duplicate) },
        )

        is MangaHistoryViewModel.Dialog.ChangeCategory -> ChangeCategoryDialog(
            initialSelection = dialog.initialSelection,
            onDismissRequest = dismiss,
            onEditCategories = {
                navigator.push(CategoryRoute)
                resultEventBus.sendResult(result = CategoriesShowMangaEvent)
            },
            onConfirm = { include, _ -> history.moveMangaToCategoriesAndAddToLibrary(dialog.manga, include) },
        )

        is MangaHistoryViewModel.Dialog.Migrate -> MigrateMangaDialog(
            oldManga = dialog.oldManga,
            newManga = dialog.newManga,
            screenModel = metroViewModel<MigrateMangaDialogScreenModel>(),
            onDismissRequest = dismiss,
            onClickTitle = { navigator.push(MangaRoute(dialog.oldManga.id)) },
            onPopScreen = { navigator.replace(MangaRoute(dialog.newManga.id)) },
        )

        // Recents asks before clearing on its own, for every kind it shows
        is MangaHistoryViewModel.Dialog.DeleteAll, null -> {}
    }

    LaunchedEffect(Unit) {
        history.events.collect { event ->
            when (event) {
                MangaHistoryViewModel.Event.InternalError ->
                    launch { snackbarHostState.showOnce(context.stringResource(MR.strings.internal_error)) }

                MangaHistoryViewModel.Event.HistoryCleared ->
                    launch { snackbarHostState.showOnce(context.stringResource(MR.strings.clear_history_completed)) }

                is MangaHistoryViewModel.Event.EntriesRemoved -> removals.add(
                    message = context.stringResource(MR.strings.history_removed),
                    undoLabel = context.stringResource(MR.strings.history_undo),
                    undo = { history.restoreHistory(event.historyIds) },
                    commit = { history.commitRemoval(event.historyIds) },
                )

                is MangaHistoryViewModel.Event.OpenChapter -> {
                    val chapter = event.chapter
                    if (chapter == null) {
                        launch { snackbarHostState.showOnce(context.stringResource(MR.strings.no_next_chapter)) }
                    } else {
                        context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id))
                    }
                }
            }
        }
    }
}
