package eu.kanade.presentation.entries.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import mihon.app.di.appGraph
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

// KMK -->

/** Where the entry page puts the source's suggestions, following Komikku's two "Suggestions" settings. */
enum class SuggestionsPlacement {
    ROW,
    BUTTON,
    OVERFLOW,
    ;

    companion object {
        fun of(expanded: Boolean, inOverflow: Boolean) = when {
            expanded -> ROW
            inOverflow -> OVERFLOW
            else -> BUTTON
        }
    }
}

@Composable
fun rememberSuggestionsPlacement(): SuggestionsPlacement {
    val context = LocalContext.current
    val uiPreferences = remember(context) { context.appGraph.uiPreferences }
    val expanded by uiPreferences.expandRelatedEntries.collectAsState()
    val inOverflow by uiPreferences.relatedEntriesInOverflow.collectAsState()
    return SuggestionsPlacement.of(expanded, inOverflow)
}

/** Opens the suggestions when they are not shown on the entry page. */
@Composable
fun SuggestionsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium),
    ) {
        Text(stringResource(TLMR.strings.action_see_suggestions))
    }
}
// KMK <--
