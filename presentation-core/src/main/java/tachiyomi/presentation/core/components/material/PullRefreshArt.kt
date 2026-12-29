package tachiyomi.presentation.core.components.material

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** Takes over how a [PullRefresh] looks. */
interface PullRefreshArt {
    /**
     * @param items how many things the screen lists, null when it cannot tell whether a refresh
     * brought anything new.
     */
    @Composable
    fun PullRefresh(
        refreshing: Boolean,
        enabled: Boolean,
        onRefresh: () -> Unit,
        modifier: Modifier,
        indicatorPadding: PaddingValues,
        items: Int?,
        content: @Composable () -> Unit,
    )
}

/** Null keeps the plain circle. */
val LocalPullRefreshArt = staticCompositionLocalOf<PullRefreshArt?> { null }
