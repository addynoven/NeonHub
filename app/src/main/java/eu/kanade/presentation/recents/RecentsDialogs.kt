package eu.kanade.presentation.recents

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.updates.components.UpdatesDisplaySheet
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** List or cover cards, and for cards how many fit in a row. */
@Composable
fun RecentsDisplaySheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val preference = remember { context.appGraph.uiPreferences.recentsCards }
    val cards by preference.collectAsState()
    var showColumns by remember { mutableStateOf(false) }

    if (showColumns) {
        UpdatesDisplaySheet(onDismissRequest = onDismissRequest)
        return
    }
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.padding(vertical = MaterialTheme.padding.small)) {
            RadioItem(label = stringResource(TLMR.strings.recents_display_list), selected = !cards) {
                preference.set(false)
            }
            RadioItem(label = stringResource(TLMR.strings.recents_display_cards), selected = cards) {
                preference.set(true)
            }
            if (cards) {
                TextButton(
                    onClick = { showColumns = true },
                    modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
                ) {
                    Text(stringResource(TLMR.strings.recents_cards_per_row))
                }
            }
        }
    }
}

/** The two upcoming calendars, when both sides are shown. */
@Composable
fun RecentsUpcomingDialog(
    onDismissRequest: () -> Unit,
    onAnime: () -> Unit,
    onManga: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(MR.strings.action_view_upcoming)) },
        text = {
            Column {
                TextButton(onClick = onAnime, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(TLMR.strings.recents_kind_anime))
                }
                TextButton(onClick = onManga, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(TLMR.strings.library_tab_manga))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}
