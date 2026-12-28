// The preview rows of the entry page and their own cache follow Komikku (exh/pagepreview, Apache License 2.0).
package exh.gallery

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.imageLoader
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.settings.Preference
import exh.source.EHentaiSource
import mihon.app.di.appGraph
import mihon.core.navigation.EhGalleryRoute
import mihon.core.navigation.LocalNavigator
import okio.Path.Companion.toOkioPath
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as preferenceAsState

/** Page previews are kept apart from the covers, so that they can be cleared on their own. */
object EhPreviewCache {
    private const val DIRECTORY = "eh_page_previews"
    private const val MAX_BYTES = 64L * 1024 * 1024

    private var instance: ImageLoader? = null

    /** One loader per process: a disk cache directory must not be opened twice. */
    @Synchronized
    fun loader(context: Context): ImageLoader {
        val app = context.applicationContext
        return instance ?: app.imageLoader.newBuilder()
            .diskCache(
                DiskCache.Builder()
                    .directory(app.cacheDir.resolve(DIRECTORY).toOkioPath())
                    .maxSizeBytes(MAX_BYTES)
                    .build(),
            )
            .build()
            .also { instance = it }
    }
}

private val PreviewWidth = 96.dp

/** How many previews fit beside each other, at least one. */
fun previewColumns(widthDp: Int, previewWidthDp: Int): Int = (widthDp / previewWidthDp).coerceAtLeast(1)

/**
 * The first page previews of an E-Hentai gallery on its entry page. Draws nothing for other sources, while the
 * gallery tools are off (the default) or with no rows chosen, so nothing is requested then.
 */
@Composable
fun EhPreviewRows(mangaId: Long, sourceId: Long) {
    if (sourceId != EHentaiSource.EHENTAI_SOURCE_ID && sourceId != EHentaiSource.EXHENTAI_SOURCE_ID) return

    val context = LocalContext.current
    val preferences = remember(context) { context.appGraph.exhPreferences }
    val enabled by preferences.galleryTools().preferenceAsState()
    val rows by preferences.previewRows().preferenceAsState()
    if (!enabled || rows <= 0) return

    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<EhGalleryViewModel>(key = "eh-gallery-$mangaId")
    val state by viewModel.state.collectAsState()
    LaunchedEffect(mangaId) {
        if (viewModel.state.value.info == null) viewModel.load(mangaId)
    }
    state.error?.let {
        Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
    }
    if (state.previews.isEmpty()) return

    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val columns = previewColumns(maxWidth.value.toInt(), PreviewWidth.value.toInt())
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.previews.take(rows * columns).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { PreviewImage(it, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            TextButton(onClick = { navigator.push(EhGalleryRoute(mangaId)) }) {
                Text(stringResource(TLMR.strings.eh_more_previews))
            }
        }
    }
}

/** "Clear page preview cache" in Data and storage. */
@Composable
fun ehPreviewCachePreference(): Preference.PreferenceItem.TextPreference {
    val context = LocalContext.current
    var clears by remember { mutableIntStateOf(0) }
    val cache = remember { EhPreviewCache.loader(context).diskCache }
    val size = remember(clears) { Formatter.formatFileSize(context, cache?.size ?: 0) }
    return Preference.PreferenceItem.TextPreference(
        title = stringResource(TLMR.strings.eh_clear_preview_cache),
        subtitle = stringResource(MR.strings.used_cache, size),
        onClick = {
            cache?.clear()
            clears++
        },
    )
}
