package eu.kanade.presentation.entries.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun DeadLinkDialog(
    onDismissRequest: () -> Unit,
    onFindNewLink: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        text = { Text(text = stringResource(MR.strings.dead_link_message)) },
        confirmButton = {
            TextButton(onClick = {
                onDismissRequest()
                onFindNewLink()
            }) {
                Text(text = stringResource(MR.strings.dead_link_find_new))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_not_now))
            }
        },
    )
}
