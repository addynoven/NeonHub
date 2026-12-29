package eu.kanade.tachiyomi.ui.home.rows

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** The line that parts the user's rows from the ones below. */
@Composable
fun ForYouHeading() {
    Column(modifier = Modifier.padding(top = MaterialTheme.padding.medium)) {
        HorizontalDivider()
        Column(
            modifier = Modifier
                .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Text(
                text = stringResource(TLMR.strings.home_for_you),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(TLMR.strings.home_for_you_from),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The end of the list, or a small circle while more is on the way. */
@Composable
fun ForYouFooter(loading: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.padding.large),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (loading) {
            val label = stringResource(TLMR.strings.home_for_you_loading)
            CircularProgressIndicator(
                modifier = Modifier
                    .size(24.dp)
                    .semantics { contentDescription = label },
                strokeWidth = 2.dp,
            )
        } else {
            Text(
                text = stringResource(TLMR.strings.home_for_you_end),
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(TLMR.strings.home_for_you_end_more),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun HideForYouRowDialog(row: HomeRow, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(TLMR.strings.home_hide_row)) },
        text = { Text(stringResource(TLMR.strings.home_hide_row_confirm, homeRowTitle(row).first)) },
        confirmButton = {
            Row {
                TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
                TextButton(
                    onClick = {
                        onConfirm()
                        onDismiss()
                    },
                ) { Text(stringResource(TLMR.strings.home_hide)) }
            }
        },
    )
}
