package eu.kanade.presentation.track.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** The empty tracker search: says so plainly and offers the trackers in [listedOn] that have the title. */
@Composable
fun TrackNotListed(
    trackerName: String,
    listedOn: List<Pair<Long, String>>,
    onOpenTracker: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(MaterialTheme.padding.large),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(MR.strings.track_not_listed, trackerName),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        if (listedOn.isNotEmpty()) {
            Text(
                text = stringResource(MR.strings.track_listed_on),
                modifier = Modifier.padding(top = MaterialTheme.padding.medium),
                style = MaterialTheme.typography.bodyMedium,
            )
            listedOn.forEach { (id, name) ->
                OutlinedButton(onClick = { onOpenTracker(id) }) { Text(text = name) }
            }
        }
    }
}
