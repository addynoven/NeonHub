// Follows Komikku's HistoryFilterDialog (Apache License 2.0)
package eu.kanade.presentation.history

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.updates.UpdatesPanoramaCoverItem
import mihon.app.di.appGraph
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Filters shared by the watch and read history. */
@Composable
fun HistoryFilterDialog(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.libraryPreferences }

    @Composable
    fun Item(label: String, preference: Preference<TriState>) {
        val state by preference.collectAsState()
        TriStateItem(label = label, state = state, onClick = { _ -> preference.getAndSet { it.next() } })
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(onClick = onDismissRequest) { Text(stringResource(MR.strings.action_ok)) }
        },
        title = { Text(stringResource(MR.strings.action_filter)) },
        text = {
            Column {
                Item(stringResource(TLMR.strings.history_filter_unfinished_title), preferences.historyUnfinishedTitle)
                Item(stringResource(TLMR.strings.history_filter_unfinished_item), preferences.historyUnfinishedItem)
                Item(stringResource(TLMR.strings.history_filter_not_in_library), preferences.historyNotInLibrary)
                // KMK -->
                UpdatesPanoramaCoverItem(preferences.historyUsePanoramaCover)
                // KMK <--
            }
        },
    )
}
