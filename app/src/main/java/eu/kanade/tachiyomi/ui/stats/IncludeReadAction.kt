package eu.kanade.tachiyomi.ui.stats

import androidx.compose.runtime.Composable
import eu.kanade.presentation.components.AppBar
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

// SY -->
@Composable
fun includeReadAction(includesRead: Boolean, onClick: () -> Unit) = AppBar.OverflowAction(
    title = stringResource(
        if (includesRead) {
            TLMR.strings.ignore_non_library_entries
        } else {
            TLMR.strings.include_all_read_entries
        },
    ),
    onClick = onClick,
)
// SY <--
