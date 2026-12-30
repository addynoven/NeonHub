package exh.gallery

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
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.data.library.isCountFinished
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.source.online.ResolvableSource
import eu.kanade.tachiyomi.source.online.UriType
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
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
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
    private val sourcePreferences: SourcePreferences,
    val exhPreferences: ExhPreferences,
) : ViewModel() {

    enum class Status { ADDED, PRESENT, INVALID, UNSUPPORTED, FAILED }

    data class Result(val link: String, val status: Status, val error: String? = null)

    data class State(
        val running: Boolean = false,
        /** Links pasted, 0 while the number isn't known (the favourites of an account). */
        val total: Int = 0,
        val results: List<Result> = emptyList(),
    ) {
        fun count(status: Status) = results.count { it.status == status }

        val failed: Int get() = results.size - count(Status.ADDED) - count(Status.PRESENT)
    }

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()
    private var job: Job? = null

    fun parse(text: String): List<BatchLink> =
        BatchLinkParser.parse(text, visitedOnExhentai = exhPreferences.enableExhentai().get())

    fun addLinks(text: String) {
        val links = parse(text)
        run(links.size) { links.forEach { add(it) } }
    }

    /** Walks every page of the account's favourites. One way: the account is not changed. */
    fun importFavorites() = run(total = 0) {
        val exhentai = exhPreferences.enableExhentai().get()
        val source = ehSource(exhentai) ?: error("E-Hentai source is off")
        var page = source.getFavoritesPage()
        while (true) {
            page.first.forEach { add(BatchLink.Gallery(exhentai, it.url, it.url)) }
            val next = page.second ?: break
            delay(THROTTLE_MS)
            page = source.getFavoritesPage(next)
        }
    }

    fun cancel() {
        job?.cancel()
    }

    private fun run(total: Int, block: suspend () -> Unit) {
        if (job?.isActive == true) return
        _state.value = State(running = true, total = total)
        job = viewModelScope.launch {
            try {
                withIOContext { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                report(Result("", Status.FAILED, e.message))
            } finally {
                _state.update { it.copy(running = false) }
            }
        }
    }

    private suspend fun ehSource(exhentai: Boolean): EHentaiSource? {
        val id = if (exhentai) EHentaiSource.EXHENTAI_SOURCE_ID else EHentaiSource.EHENTAI_SOURCE_ID
        return sourceManager.get(id) as? EHentaiSource
    }

    /** The source that opens [link] and the entry's url in it, `null` when no installed source can. */
    private suspend fun resolve(link: BatchLink): Pair<MangaSource, String>? = when (link) {
        is BatchLink.Gallery -> ehSource(link.exhentai)?.let { it to link.url }

        is BatchLink.Web -> {
            val sources = enabledSources()
            val resolver = sources.filterIsInstance<ResolvableSource>()
                .firstOrNull { it.getUriType(link.text) == UriType.Manga }
            val resolved = resolver?.let { source -> source.getManga(link.text)?.let { source to it.url } }
            resolved ?: link.mangaUrl?.let { url ->
                sources.firstOrNull { it.baseUrl.toHttpUrlOrNull()?.host?.let(BatchLinkParser::siteOf) == link.site }
                    ?.let { it to url }
            }
        }

        is BatchLink.Invalid -> null
    }

    private suspend fun enabledSources(): List<HttpSource> {
        val languages = sourcePreferences.enabledLanguages.get()
        val disabled = sourcePreferences.disabledSources.get()
        return sourceManager.getOnlineSources()
            .filter { it.lang in languages && it.id.toString() !in disabled }
    }

    private suspend fun add(link: BatchLink) {
        if (link is BatchLink.Invalid) return report(Result(link.text, Status.INVALID))
        var lastError: Throwable? = null
        repeat(ATTEMPTS) {
            try {
                val (source, url) = resolve(link) ?: return report(Result(link.text, Status.UNSUPPORTED))
                val added = importer.add(source, url)
                report(Result(link.text, if (added) Status.ADDED else Status.PRESENT))
                // The sites ban clients that ask too quickly.
                if (added) delay(THROTTLE_MS)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Throwable, as in Komikku: an extension may throw an Error, which must only fail this link
                lastError = e
                delay(THROTTLE_MS)
            }
        }
        report(Result(link.text, Status.FAILED, lastError?.message))
    }

    private fun report(result: Result) {
        _state.update { it.copy(results = it.results + result) }
    }

    private companion object {
        const val THROTTLE_MS = 2_000L
        const val ATTEMPTS = 2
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
    val galleryTools by viewModel.exhPreferences.galleryTools().collectAsState()
    var text by rememberSaveable { mutableStateOf("") }
    val linkCount = remember(text) { viewModel.parse(text).size }

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(TLMR.strings.batch_add),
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
                label = { Text(stringResource(TLMR.strings.batch_add_links)) },
                supportingText = { Text(stringResource(TLMR.strings.batch_add_supported)) },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.running) {
                OutlinedButton(onClick = viewModel::cancel) {
                    Text(stringResource(MR.strings.action_cancel))
                }
                if (isCountFinished(state.results.size, state.total)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(stringResource(TLMR.strings.progress_finishing))
                } else if (state.total > 0) {
                    LinearProgressIndicator(
                        progress = { state.results.size.toFloat() / state.total },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(TLMR.strings.batch_add_count, state.results.size, state.total))
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            } else {
                Button(
                    onClick = { viewModel.addLinks(text) },
                    enabled = linkCount > 0,
                ) {
                    Text(stringResource(TLMR.strings.eh_add_to_library))
                }
                // The favourites import is one of the gallery tools, which are off by default
                if (galleryTools && loggedIn) {
                    OutlinedButton(onClick = viewModel::importFavorites) {
                        Text(stringResource(TLMR.strings.eh_import_favorites))
                    }
                }
            }
            Text(
                stringResource(
                    TLMR.strings.eh_import_progress,
                    state.count(EhImportViewModel.Status.ADDED),
                    state.count(EhImportViewModel.Status.PRESENT),
                    state.failed,
                ),
            )
            state.results.forEach { BatchResultRow(it) }
        }
    }
}

@Composable
private fun BatchResultRow(result: EhImportViewModel.Result) {
    val failed = result.status != EhImportViewModel.Status.ADDED && result.status != EhImportViewModel.Status.PRESENT
    val status = when (result.status) {
        EhImportViewModel.Status.ADDED -> stringResource(TLMR.strings.batch_add_added)
        EhImportViewModel.Status.PRESENT -> stringResource(TLMR.strings.batch_add_present)
        EhImportViewModel.Status.INVALID -> stringResource(TLMR.strings.batch_add_invalid)
        EhImportViewModel.Status.UNSUPPORTED -> stringResource(TLMR.strings.batch_add_unsupported)
        EhImportViewModel.Status.FAILED -> stringResource(TLMR.strings.batch_add_failed)
    }
    Column {
        if (result.link.isNotEmpty()) Text(result.link, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = listOfNotNull(status, result.error).joinToString(" "),
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
