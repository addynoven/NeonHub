package eu.kanade.presentation.recents

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.updates.CategoryFilterSheet
import eu.kanade.presentation.updates.UpdatesPanoramaCoverItem
import eu.kanade.tachiyomi.ui.updates.UpdatesSettingsViewModel
import mihon.app.di.appGraph
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.updates.service.UpdatesPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** One filter of the sheet and the preference it has for each side that is shown. */
private class RecentsFilter(val label: StringResource, val preferences: List<Preference<TriState>>)

/** Manga and novels share one set of update filters, anime has its own; only the sides listed are touched. */
private fun updateFilters(preferences: UpdatesPreferences, shown: Set<RecentsKind>): List<RecentsFilter> {
    val anime = RecentsKind.ANIME in shown
    val read = shown.any { it != RecentsKind.ANIME }
    fun filter(label: StringResource, animeFilter: Preference<TriState>, readFilter: Preference<TriState>) =
        RecentsFilter(label, listOfNotNull(readFilter.takeIf { read }, animeFilter.takeIf { anime }))

    return listOfNotNull(
        filter(MR.strings.label_downloaded, preferences.animeFilterDownloaded, preferences.filterDownloaded),
        filter(MR.strings.action_filter_unread, preferences.animeFilterUnread, preferences.filterUnread),
        filter(MR.strings.label_started, preferences.animeFilterStarted, preferences.filterStarted),
        filter(MR.strings.action_filter_bookmarked, preferences.animeFilterBookmarked, preferences.filterBookmarked),
        RecentsFilter(AYMR.strings.action_filter_fillermarked, listOf(preferences.animeFilterFillermarked))
            .takeIf { anime },
    )
}

private fun historyFilters(preferences: LibraryPreferences): List<Preference<TriState>> = listOf(
    preferences.historyUnfinishedTitle,
    preferences.historyUnfinishedItem,
    preferences.historyNotInLibrary,
)

@Composable
fun rememberUpdatesFiltering(shown: Set<RecentsKind>): Boolean {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.updatesPreferences }
    var filtering = false
    updateFilters(preferences, shown).forEach { filter ->
        filter.preferences.forEach {
            val state by it.collectAsState()
            if (state != TriState.DISABLED) filtering = true
        }
    }
    if (shown.any { it != RecentsKind.ANIME }) {
        val scanlators by preferences.filterExcludedScanlators.collectAsState()
        val included by preferences.filterIncludedCategories.collectAsState()
        val excluded by preferences.filterExcludedCategories.collectAsState()
        if (scanlators || included.isNotEmpty() || excluded.isNotEmpty()) filtering = true
    }
    return filtering
}

@Composable
fun rememberHistoryFiltering(): Boolean {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.libraryPreferences }
    var filtering = false
    historyFilters(preferences).forEach {
        val state by it.collectAsState()
        if (state != TriState.DISABLED) filtering = true
    }
    return filtering
}

fun clearUpdatesFilters(preferences: UpdatesPreferences, shown: Set<RecentsKind>) {
    updateFilters(preferences, shown).forEach { filter -> filter.preferences.forEach { it.set(TriState.DISABLED) } }
    if (shown.any { it != RecentsKind.ANIME }) {
        preferences.filterExcludedScanlators.set(false)
        preferences.filterIncludedCategories.set(emptyList())
        preferences.filterExcludedCategories.set(emptyList())
    }
}

fun clearHistoryFilters(preferences: LibraryPreferences) {
    historyFilters(preferences).forEach { it.set(TriState.DISABLED) }
}

/** The update filters of the kinds shown. A filter both sides have shows one state and sets both. */
@Composable
fun RecentsUpdatesFilterSheet(shown: Set<RecentsKind>, onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.updatesPreferences }
    val read = shown.any { it != RecentsKind.ANIME }
    val settingsViewModel = metroViewModel<UpdatesSettingsViewModel>()

    TabbedDialog(
        onDismissRequest = onDismissRequest,
        tabTitles = listOfNotNull(
            stringResource(TLMR.strings.updates_more_filters),
            stringResource(MR.strings.categories).takeIf { read },
        ),
    ) { page ->
        Column(
            modifier = Modifier
                .padding(vertical = TabbedDialogPaddings.Vertical)
                .verticalScroll(rememberScrollState()),
        ) {
            if (page == 1) {
                CategoryFilterSheet(viewModel = settingsViewModel)
                return@Column
            }
            updateFilters(preferences, shown).forEach { filter ->
                val state by filter.preferences.first().collectAsState()
                TriStateItem(
                    label = stringResource(filter.label),
                    state = state,
                    onClick = { _ ->
                        val next = state.next()
                        filter.preferences.forEach { it.set(next) }
                    },
                )
            }
            if (read) ScanlatorItem(preferences.filterExcludedScanlators)
            UpdatesPanoramaCoverItem(preferences.usePanoramaCover)
        }
    }
}

@Composable
private fun ScanlatorItem(preference: Preference<Boolean>) {
    val checked by preference.collectAsState()
    val toggle = { preference.getAndSet { !it } }
    Row(
        modifier = Modifier
            .clickable(onClick = { toggle() })
            .fillMaxWidth()
            .padding(horizontal = SettingsItemsPaddings.Horizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(MR.strings.action_filter_excluded_scanlators),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Switch(checked = checked, onCheckedChange = { toggle() })
    }
}
