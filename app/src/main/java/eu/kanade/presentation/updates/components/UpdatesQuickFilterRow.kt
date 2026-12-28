package eu.kanade.presentation.updates.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.updates.model.UpdatesQuickFilter
import tachiyomi.domain.updates.model.UpdatesStateFilters
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Chips above the updates list, followed by the button to the extra filters. A tap shows only that chip's updates;
 * the chips show the same filters as the filter sheet, so several can be on, or one can exclude.
 *
 * @param unseenLabel what the unseen filter is called: watched for anime, read for manga.
 * @param activeMoreFilters how many of the extra filters are on; the button is highlighted when above 0.
 */
@Composable
fun UpdatesQuickFilterRow(
    filters: UpdatesStateFilters,
    unseenLabel: String,
    activeMoreFilters: Int,
    onSelect: (UpdatesQuickFilter) -> Unit,
    onOpenMoreFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier.padding(top = MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fadeTrailingEdge(visible = scrollState.canScrollForward)
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            UpdatesQuickFilter.entries.forEach { filter ->
                // KMK -->
                val state = filters.chipState(filter)
                // KMK <--
                QuickFilterPill(
                    label = when (filter) {
                        UpdatesQuickFilter.ALL -> stringResource(TLMR.strings.updates_filter_all)
                        UpdatesQuickFilter.UNSEEN -> unseenLabel
                        UpdatesQuickFilter.STARTED -> stringResource(MR.strings.label_started)
                        UpdatesQuickFilter.DOWNLOADED -> stringResource(MR.strings.label_downloaded)
                    }.let {
                        // KMK -->
                        if (state == TriState.ENABLED_NOT) {
                            stringResource(TLMR.strings.updates_filter_excluding, it)
                        } else {
                            it
                        }
                        // KMK <--
                    },
                    selected = state != TriState.DISABLED,
                    onClick = { onSelect(filter) },
                )
            }
        }
        // Pinned outside the scrolling chips: as the last chip it sat off screen and went unnoticed.
        MoreFiltersPill(activeCount = activeMoreFilters, onClick = onOpenMoreFilters, iconOnly = true)
    }
}

private val TrailingFadeWidth = 32.dp

/** Fades the end of a scrolling row while more of it is off screen, hinting that it scrolls. */
private fun Modifier.fadeTrailingEdge(visible: Boolean): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (visible) {
                val fade = TrailingFadeWidth.toPx()
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Black, Color.Transparent),
                        startX = size.width - fade,
                        endX = size.width,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
