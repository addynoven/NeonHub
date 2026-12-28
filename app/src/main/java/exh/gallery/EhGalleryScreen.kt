package exh.gallery

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import exh.source.EHentaiSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mihon.core.navigation.LocalNavigator
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class EhGalleryViewModel(
    private val getManga: GetManga,
    private val sourceManager: MangaSourceManager,
) : ViewModel() {

    data class State(
        val loading: Boolean = true,
        val info: EhGalleryInfo? = null,
        val previews: List<EhPreview> = emptyList(),
        val loadedPages: Int = 0,
        val error: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()

    private var job: Job? = null

    /** Loads the gallery, then one more page of previews on each later call. */
    fun load(mangaId: Long) {
        // One page at a time, or a second call would add the same previews again
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                withIOContext {
                    val manga = getManga.await(mangaId) ?: error("Not found")
                    val source = sourceManager.get(manga.source) as? EHentaiSource ?: error("Source is disabled")
                    val page = _state.value.loadedPages
                    val document = source.getDocument("${source.baseUrl}${manga.url}?p=$page")
                    val info = EhGalleryParser.parseInfo(document)
                    _state.update {
                        it.copy(info = info, previews = it.previews + info.previews, loadedPages = page + 1)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message.orEmpty()) }
            }
            _state.update { it.copy(loading = false) }
        }
    }
}

@Composable
fun EhGalleryScreen(mangaId: Long) {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<EhGalleryViewModel>(key = "eh-gallery-$mangaId")
    val state by viewModel.state.collectAsState()
    LaunchedEffect(mangaId) {
        if (viewModel.state.value.info == null) viewModel.load(mangaId)
    }

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(TLMR.strings.eh_gallery_info),
                navigateUp = navigator::pop,
                scrollBehavior = it,
            )
        },
    ) { contentPadding ->
        val info = state.info
        if (info == null && state.loading) {
            LoadingScreen(Modifier.padding(contentPadding))
            return@Scaffold
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            modifier = Modifier.padding(contentPadding),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (info != null) {
                item(span = { GridItemSpan(maxLineSpan) }) { Details(info) }
                items(state.previews) { PreviewImage(it) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    val more = info == null || state.loadedPages < info.previewPages
                    if (!state.loading && (more || state.error != null)) {
                        TextButton(onClick = { viewModel.load(mangaId) }) {
                            Text(
                                stringResource(
                                    if (state.error != null) MR.strings.action_retry else TLMR.strings.eh_more_previews,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Details(info: EhGalleryInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(info.title, style = MaterialTheme.typography.titleMedium)
        if (info.japaneseTitle.isNotEmpty()) Text(info.japaneseTitle)
        Text(listOf(info.category, info.uploader, info.rating).filter { it.isNotEmpty() }.joinToString(" • "))
        info.details.forEach { (key, value) -> Text("$key: $value", style = MaterialTheme.typography.bodySmall) }
        info.tags.forEach { (namespace, tags) ->
            Text("$namespace: ${tags.joinToString()}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun PreviewImage(preview: EhPreview, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AsyncImage(
        // KMK -->
        imageLoader = remember(context) { EhPreviewCache.loader(context) },
        // KMK <--
        model = ImageRequest.Builder(LocalContext.current)
            .data(preview.url)
            .size(Size.ORIGINAL)
            .transformations(SpriteCrop(preview))
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(preview.width.toFloat() / preview.height.coerceAtLeast(1)),
    )
}

private class SpriteCrop(private val preview: EhPreview) : Transformation() {
    override val cacheKey = "eh-sprite-${preview.offsetX}-${preview.width}-${preview.height}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val x = preview.offsetX.coerceIn(0, input.width - 1)
        val width = preview.width.coerceIn(1, input.width - x)
        val height = preview.height.coerceIn(1, input.height)
        return Bitmap.createBitmap(input, x, 0, width, height)
    }
}
