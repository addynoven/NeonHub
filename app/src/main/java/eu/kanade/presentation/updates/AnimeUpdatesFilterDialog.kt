package eu.kanade.presentation.updates

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.updates.service.UpdatesPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Extra filters of the anime updates that the quick filter chips don't cover. */
@Composable
fun AnimeUpdatesFilterDialog(
    onDismissRequest: () -> Unit,
    preferences: UpdatesPreferences,
) {
    val bookmarked by preferences.animeFilterBookmarked.collectAsState()
    val fillermarked by preferences.animeFilterFillermarked.collectAsState()

    TabbedDialog(
        onDismissRequest = onDismissRequest,
        tabTitles = listOf(stringResource(TLMR.strings.updates_more_filters)),
    ) {
        Column(modifier = Modifier.padding(vertical = TabbedDialogPaddings.Vertical)) {
            // KMK -->
            UpdatesStateFilterItems(
                downloaded = preferences.animeFilterDownloaded,
                unread = preferences.animeFilterUnread,
                started = preferences.animeFilterStarted,
            )
            // KMK <--
            TriStateItem(
                label = stringResource(MR.strings.action_filter_bookmarked),
                state = bookmarked,
                onClick = { preferences.animeFilterBookmarked.getAndSet { it.next() } },
            )
            TriStateItem(
                label = stringResource(AYMR.strings.action_filter_fillermarked),
                state = fillermarked,
                onClick = { preferences.animeFilterFillermarked.getAndSet { it.next() } },
            )
            // KMK -->
            UpdatesPanoramaCoverItem(preferences.usePanoramaCover)
            // KMK <--
        }
    }
}
