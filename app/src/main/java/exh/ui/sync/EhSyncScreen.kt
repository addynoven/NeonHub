package exh.ui.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.network.HttpException
import exh.favorites.EhFavorite
import exh.favorites.EhFavoritesStore
import exh.favorites.EhFavoritesSync
import exh.favorites.EhMultipleFoldersException
import exh.favorites.EhSyncProgress
import exh.favorites.EhSyncResult
import exh.favorites.EhToolsLock
import exh.gallery.EhGalleryImporter
import exh.source.EHentaiSource
import exh.source.ExhPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.core.navigation.LocalNavigator
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class EhSyncViewModel(
    private val exhPreferences: ExhPreferences,
    private val store: EhFavoritesStore,
    private val importer: EhGalleryImporter,
    private val sourceManager: MangaSourceManager,
    private val getMangaByUrlAndSourceId: GetMangaByUrlAndSourceId,
) : ViewModel() {

    sealed interface State {
        data object Idle : State
        data class Running(val progress: EhSyncProgress) : State
        data class Done(val result: EhSyncResult) : State
        data class Failed(val error: Throwable) : State
        data object Busy : State
    }

    val uploads = exhPreferences.favoritesUpload()

    private val _state = MutableStateFlow<State>(State.Idle)
    val state = _state.asStateFlow()
    private var job: Job? = null

    fun sync() {
        if (job?.isActive == true) return
        if (!exhPreferences.favoritesSync().get() || !exhPreferences.toolsAvailable()) return
        job = viewModelScope.launch {
            if (!EhToolsLock.mutex.tryLock()) {
                _state.value = State.Busy
                return@launch
            }
            try {
                _state.value = State.Running(EhSyncProgress.Downloading)
                _state.value = State.Done(withIOContext { run() })
            } catch (e: CancellationException) {
                _state.value = State.Idle
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "E-Hentai favourites sync stopped" }
                _state.value = State.Failed(e)
            } finally {
                EhToolsLock.mutex.unlock()
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    private suspend fun run(): EhSyncResult {
        // Another account's saved state would read as everything having been removed
        val owner = exhPreferences.favoritesSnapshotOwner()
        val member = exhPreferences.ipbMemberId().get()
        if (owner.get() != member) {
            store.reset()
            owner.set(member)
        }

        val id = if (exhPreferences.enableExhentai().get()) {
            EHentaiSource.EXHENTAI_SOURCE_ID
        } else {
            EHentaiSource.EHENTAI_SOURCE_ID
        }
        val source = sourceManager.get(id) as? EHentaiSource ?: error("The E-Hentai source is not ready")
        return EhFavoritesSync(
            api = source.favoritesApi(),
            store = store,
            addGallery = { addGallery(source, it) },
        ).run(
            upload = uploads.get(),
            lenient = exhPreferences.favoritesLenientSync().get(),
            onProgress = { _state.value = State.Running(it) },
        )
    }

    private suspend fun addGallery(source: EHentaiSource, favorite: EhFavorite): Long? {
        try {
            importer.add(source, favorite.id.url)
        } catch (e: HttpException) {
            // Removed from the site: there is nothing to add
            if (e.code == 404) return null
            throw e
        }
        return getMangaByUrlAndSourceId.await(favorite.id.url, source.id)?.id
    }
}

@Composable
fun EhSyncScreen() {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<EhSyncViewModel>()
    val state by viewModel.state.collectAsState()
    val uploads by viewModel.uploads.collectAsState()

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(TLMR.strings.eh_sync_title),
                navigateUp = navigator::pop,
                scrollBehavior = it,
            )
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .padding(contentPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(TLMR.strings.eh_sync_help))
            Text(
                stringResource(if (uploads) TLMR.strings.eh_sync_uploads_on else TLMR.strings.eh_sync_read_only),
                style = MaterialTheme.typography.labelLarge,
            )
            val current = state
            if (current is EhSyncViewModel.State.Running) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(progressText(current.progress))
                OutlinedButton(onClick = viewModel::cancel) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            } else {
                Button(onClick = viewModel::sync) {
                    Text(stringResource(TLMR.strings.eh_sync_now))
                }
            }
            when (current) {
                is EhSyncViewModel.State.Done -> SyncResult(current.result)
                is EhSyncViewModel.State.Failed -> Text(
                    text = errorText(current.error),
                    color = MaterialTheme.colorScheme.error,
                )
                EhSyncViewModel.State.Busy -> Text(stringResource(TLMR.strings.eh_sync_busy))
                else -> Unit
            }
        }
    }
}

@Composable
private fun progressText(progress: EhSyncProgress): String = when (progress) {
    EhSyncProgress.Downloading -> stringResource(TLMR.strings.eh_sync_downloading)
    EhSyncProgress.Checking -> stringResource(TLMR.strings.eh_sync_checking)
    is EhSyncProgress.AddingToLibrary ->
        stringResource(TLMR.strings.eh_sync_adding, progress.index, progress.total, progress.title)
    is EhSyncProgress.Uploading ->
        stringResource(TLMR.strings.eh_sync_uploading, progress.index, progress.total, progress.title)
}

@Composable
private fun errorText(error: Throwable): String = when (error) {
    is EhMultipleFoldersException ->
        stringResource(TLMR.strings.eh_sync_multiple_folders, error.title, error.categories.joinToString())
    else -> stringResource(TLMR.strings.eh_sync_stopped, error.message.orEmpty())
}

@Composable
private fun SyncResult(result: EhSyncResult) {
    Text(
        stringResource(
            TLMR.strings.eh_sync_done,
            result.addedToLibrary,
            result.movedInLibrary,
            result.removedFromLibrary,
            result.uploaded,
        ),
    )
    if (result.notUploaded > 0) Text(stringResource(TLMR.strings.eh_sync_not_uploaded, result.notUploaded))
    if (result.errors.isNotEmpty()) {
        Text(
            text = stringResource(TLMR.strings.eh_sync_errors, result.errors.joinToString("\n")),
            color = MaterialTheme.colorScheme.error,
        )
    }
}
