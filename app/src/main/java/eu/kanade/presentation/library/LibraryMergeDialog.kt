package eu.kanade.presentation.library

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import eu.kanade.presentation.entries.MergeEntryDialog
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/** One selected entry: pick what to merge into it. Several: merge them into the first one. */
@Composable
fun LibraryMergeDialog(
    entryIds: List<Long>,
    primaryTitle: String,
    isManga: Boolean,
    onDismissRequest: () -> Unit,
    onConfirm: (removeFromLibrary: Boolean) -> Unit,
) {
    if (entryIds.size == 1) {
        MergeEntryDialog(entryId = entryIds.first(), isManga = isManga, onDismissRequest = onDismissRequest)
        return
    }
    var removeFromLibrary by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(TLMR.strings.action_merge)) },
        text = {
            Column {
                Text(stringResource(TLMR.strings.merge_selection_message, entryIds.size, primaryTitle))
                LabeledCheckbox(
                    label = stringResource(TLMR.strings.merge_selection_remove),
                    checked = removeFromLibrary,
                    onCheckedChange = { removeFromLibrary = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onConfirm(removeFromLibrary)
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
