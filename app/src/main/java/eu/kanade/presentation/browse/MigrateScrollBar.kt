package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

private val BarElevation = 3.dp

/** Jumps to the top or the bottom of the entries of a source being migrated. Gone when everything fits. */
@Composable
fun MigrateScrollBar(listState: LazyListState) {
    val scope = rememberCoroutineScope()
    val canScrollUp by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val canScrollDown by remember(listState) { derivedStateOf { listState.canScrollForward } }
    if (!canScrollUp && !canScrollDown) return

    Surface(tonalElevation = BarElevation) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconButton(
                onClick = { scope.launch { listState.scrollToItem(0) } },
                enabled = canScrollUp,
            ) {
                Icon(Icons.Outlined.VerticalAlignTop, stringResource(TLMR.strings.action_scroll_to_top))
            }
            IconButton(
                onClick = {
                    scope.launch {
                        listState.scrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                    }
                },
                enabled = canScrollDown,
            ) {
                Icon(Icons.Outlined.VerticalAlignBottom, stringResource(TLMR.strings.action_scroll_to_bottom))
            }
        }
    }
}
// KMK <--
