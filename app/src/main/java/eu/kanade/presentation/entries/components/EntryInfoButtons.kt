package eu.kanade.presentation.entries.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.entries.MergeEntryDialog
import eu.kanade.presentation.entries.anime.components.OutlinedButtonWithArrow
import mihon.app.di.appGraph
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.RecommendsRoute
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

// SY -->

/**
 * "See Recommendations" on the entry page, from Komikku's MangaInfoButtons. Draws nothing when the user keeps
 * recommendations in the overflow menu.
 */
@Composable
fun EntryRecommendsButton(
    title: String,
    isManga: Boolean,
    sourceId: Long,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val preference = remember(context) { context.appGraph.uiPreferences.recommendsInOverflow }
    val inOverflow by preference.collectAsState()
    if (inOverflow) return

    OutlinedButtonWithArrow(
        text = stringResource(TLMR.strings.az_recommends),
        onClick = { navigator.push(RecommendsRoute(title = title, isManga = isManga, sourceId = sourceId)) },
        modifier = modifier,
    )
}

/**
 * The merge action for the entry's action row. `null` when merge stays in the overflow menu or the entry is not
 * in the library (the overflow menu offers it only for library entries too).
 */
@Composable
fun rememberEntryMergeAction(
    entryId: Long,
    isManga: Boolean,
    favorite: Boolean,
): (() -> Unit)? {
    val context = LocalContext.current
    val preference = remember(context) { context.appGraph.uiPreferences.mergeInOverflow }
    val inOverflow by preference.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        MergeEntryDialog(
            entryId = entryId,
            isManga = isManga,
            onDismissRequest = { showDialog = false },
        )
    }

    return if (!inOverflow && favorite) ({ showDialog = true }) else null
}
// SY <--
