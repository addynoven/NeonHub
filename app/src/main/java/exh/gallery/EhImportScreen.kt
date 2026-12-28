package exh.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import exh.source.EHentaiSource
import exh.source.ExhPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class EhImportViewModel(
    private val importer: EhGalleryImporter,
    private val sourceManager: MangaSourceManager,
    val exhPreferences: ExhPreferences,
) : ViewModel() {

    data class State(
        val running: Boolean = false,
        val added: Int = 0,
        val present: Int = 0,
        val failed: List<String> = emptyList(),
    )

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()
    private var job: Job? = null

    fun addLinks(text: String) = run {
        EhGalleryParser.parseLinks(text).forEach { (exhentai, url) -> add(exhentai, url) }
    }

    /** Walks every page of the account's favourites. One way: the account is not changed. */
    fun importFavorites() = run {
        val exhentai = exhPreferences.enableExhentai().get()
        var page = source(exhentai).getFavoritesPage()
        while (true) {
            page.first.forEach { add(exhentai, it.url) }
            val next = page.second ?: break
            delay(THROTTLE_MS)
            page = source(exhentai).getFavoritesPage(next)
        }
    }

    fun cancel() {
        job?.cancel()
    }

    private fun run(block: suspend () -> Unit) {
        if (job?.isActive == true) return
        _state.value = State(running = true)
        job = viewModelScope.launch {
            try {
                withIOContext { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(failed = it.failed + e.message.orEmpty()) }
            } finally {
                _state.update { it.copy(running = false) }
            }
        }
    }

    private suspend fun source(exhentai: Boolean): EHentaiSource {
        val id = if (exhentai) EHentaiSource.EXHENTAI_SOURCE_ID else EHentaiSource.EHENTAI_SOURCE_ID
        return sourceManager.get(id) as? EHentaiSource ?: error("Enable the source first")
    }

    private suspend fun add(exhentai: Boolean, url: String) {
        try {
            val added = importer.add(source(exhentai), url)
            _state.update {
                if (added) it.copy(added = it.added + 1) else it.copy(present = it.present + 1)
            }
            // The site bans clients that ask too quickly.
            if (added) delay(THROTTLE_MS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(failed = it.failed + "$url ${e.message.orEmpty()}") }
        }
    }

    private companion object {
        const val THROTTLE_MS = 2_000L
    }
}

@Composable
fun EhImportScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = metroViewModel<EhImportViewModel>()
    val state by viewModel.state.collectAsState()
    val memberId by viewModel.exhPreferences.ipbMemberId().collectAsState()
    val loggedIn = remember(memberId) { viewModel.exhPreferences.isLoggedIn() }
    var text by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(TLMR.strings.eh_add_galleries),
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
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(TLMR.strings.eh_gallery_links)) },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.running) {
                OutlinedButton(onClick = viewModel::cancel) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            } else {
                Button(
                    onClick = { viewModel.addLinks(text) },
                    enabled = EhGalleryParser.parseLinks(text).isNotEmpty(),
                ) {
                    Text(stringResource(TLMR.strings.eh_add_to_library))
                }
                if (loggedIn) {
                    OutlinedButton(onClick = viewModel::importFavorites) {
                        Text(stringResource(TLMR.strings.eh_import_favorites))
                    }
                }
            }
            Text(stringResource(TLMR.strings.eh_import_progress, state.added, state.present, state.failed.size))
            state.failed.forEach { Text(it) }
        }
    }
}
