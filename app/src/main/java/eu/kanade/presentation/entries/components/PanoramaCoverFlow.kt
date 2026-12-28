package eu.kanade.presentation.entries.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mihon.app.di.appGraph
import tachiyomi.presentation.core.util.collectAsState

// KMK -->

/** A cover at least this wide for its height (height / width) is shown as a panorama, as in Komikku. */
private const val RATIO_SWITCH_TO_PANORAMA = 0.75f

private val PANORAMA_FLOW_CARD_WIDTH = 205.dp

fun isPanoramaCover(width: Int, height: Int): Boolean = width > 0 && height <= width * RATIO_SWITCH_TO_PANORAMA

/** The state of one card in a horizontal row of covers: it widens once its cover turns out to be wide. */
class PanoramaCoverFlowState(private val enabled: Boolean) {
    private var isWide by mutableStateOf(false)

    val cover: ItemCover
        get() = if (enabled && isWide) ItemCover.Panorama else ItemCover.Book

    fun cardWidth(default: Dp): Dp = if (enabled && isWide) PANORAMA_FLOW_CARD_WIDTH else default

    fun onCoverLoaded(width: Int, height: Int) {
        isWide = isPanoramaCover(width, height)
    }
}

@Composable
fun rememberPanoramaCoverFlow(data: Any?): PanoramaCoverFlowState {
    val context = LocalContext.current
    val preference = remember(context) { context.appGraph.uiPreferences.usePanoramaCoverFlow }
    val enabled by preference.collectAsState()
    return remember(data, enabled) { PanoramaCoverFlowState(enabled) }
}
// KMK <--
