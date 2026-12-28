package eu.kanade.presentation.entries.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.entries.MergeEntryDialog
import eu.kanade.tachiyomi.data.library.MergedEntryStore
import eu.kanade.tachiyomi.util.system.toast
import mihon.app.di.appGraph
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/** The overflow entries "Merge settings", "Open folder" and "Clear entry", with their dialogs. */
@Composable
fun entryExtraActions(entryId: Long, isManga: Boolean): List<AppBar.OverflowAction> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showMergeSettings by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }
    val merges by remember { MergedEntryStore.mergesFlow(context) }.collectAsState()
    val isMerged = !merges[MergedEntryStore.key(isManga, entryId)].isNullOrEmpty()

    if (showMergeSettings) {
        MergeEntryDialog(entryId = entryId, isManga = isManga, onDismissRequest = { showMergeSettings = false })
    }
    if (showClear) {
        ClearEntryDialog(
            isManga = isManga,
            onDismissRequest = { showClear = false },
            onConfirm = { downloads, items ->
                scope.launchNonCancellable {
                    context.appGraph.entryTools.clear(entryId, isManga, downloads, items)
                }
            },
        )
    }

    val openFolder = stringResource(TLMR.strings.action_open_folder)
    val clearEntry = stringResource(TLMR.strings.action_clear_entry)
    val mergeSettings = stringResource(TLMR.strings.action_merge_settings)
    return buildList {
        if (isMerged) {
            add(AppBar.OverflowAction(title = mergeSettings, onClick = { showMergeSettings = true }))
        }
        add(
            AppBar.OverflowAction(
                title = openFolder,
                onClick = {
                    scope.launchIO {
                        if (!context.appGraph.entryTools.openFolder(entryId, isManga)) {
                            withUIContext { context.toast(TLMR.strings.error_opening_folder) }
                        }
                    }
                },
            ),
        )
        add(AppBar.OverflowAction(title = clearEntry, onClick = { showClear = true }))
    }
}

@Composable
private fun ClearEntryDialog(
    isManga: Boolean,
    onDismissRequest: () -> Unit,
    onConfirm: (downloads: Boolean, items: Boolean) -> Unit,
) {
    var downloads by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(TLMR.strings.action_clear_entry)) },
        text = {
            Column {
                LabeledCheckbox(
                    label = stringResource(TLMR.strings.clear_entry_downloads),
                    checked = downloads,
                    onCheckedChange = { downloads = it },
                )
                LabeledCheckbox(
                    label = stringResource(
                        if (isManga) TLMR.strings.clear_entry_chapters else TLMR.strings.clear_entry_episodes,
                    ),
                    checked = items,
                    onCheckedChange = { items = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = downloads || items,
                onClick = {
                    onDismissRequest()
                    onConfirm(downloads, items)
                },
            ) {
                Text(stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}
// KMK <--
