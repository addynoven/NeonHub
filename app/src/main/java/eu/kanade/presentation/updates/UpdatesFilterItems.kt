// Follows Komikku's UpdatesFilterDialog (Apache License 2.0)
package eu.kanade.presentation.updates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

// KMK -->
@Composable
fun UpdatesStateFilterItems(
    downloaded: Preference<TriState>,
    unread: Preference<TriState>,
    started: Preference<TriState>,
) {
    listOf(
        MR.strings.label_downloaded to downloaded,
        MR.strings.action_filter_unread to unread,
        MR.strings.label_started to started,
    ).forEach { (label, preference) ->
        val state by preference.collectAsState()
        TriStateItem(
            label = stringResource(label),
            state = state,
            onClick = { _ -> preference.getAndSet { it.next() } },
        )
    }
}

@Composable
fun UpdatesPanoramaCoverItem(preference: Preference<Boolean>) {
    CheckboxItem(
        label = stringResource(TLMR.strings.action_panorama_cover),
        pref = preference,
    )
}
// KMK <--
