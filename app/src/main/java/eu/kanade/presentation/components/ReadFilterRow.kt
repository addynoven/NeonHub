package eu.kanade.presentation.components

import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.ui.model.ReadSubTab
import eu.kanade.domain.ui.model.readFilter
import mihon.app.di.appGraph
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

/** The All / Manga / Novels switch. */
@Composable
fun ReadSubTabRow(
    subTabs: List<ReadSubTab>,
    selected: ReadSubTab,
    onSelect: (ReadSubTab) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
) {
    val tabs: @Composable () -> Unit = {
        subTabs.forEach { subTab ->
            Tab(
                selected = subTab == selected,
                onClick = { onSelect(subTab) },
                text = {
                    Text(
                        stringResource(
                            when (subTab) {
                                ReadSubTab.ALL -> TLMR.strings.library_tab_all
                                ReadSubTab.MANGA -> TLMR.strings.library_tab_manga
                                ReadSubTab.NOVELS -> TLMR.strings.label_novels
                            },
                        ),
                    )
                },
            )
        }
    }
    val index = subTabs.indexOf(selected).coerceAtLeast(0)
    if (containerColor == Color.Unspecified) {
        SecondaryTabRow(selectedTabIndex = index, modifier = modifier) { tabs() }
    } else {
        SecondaryTabRow(selectedTabIndex = index, modifier = modifier, containerColor = containerColor) { tabs() }
    }
}

/** [ReadSubTabRow] bound to the remembered choice. Draws nothing while only manga or only novels are switched on. */
@Composable
fun ReadFilterRow(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
) {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.modePreferences }
    val visibility by remember { preferences.visibilityFlow() }
        .collectAsState(initial = remember { preferences.visibility() })
    val stored by preferences.readFilter.collectPreferenceAsState()

    val subTabs = visibility.readSubTabs
    if (subTabs.size < 2) return
    ReadSubTabRow(
        subTabs = subTabs,
        selected = visibility.readFilter(stored),
        onSelect = preferences.readFilter::set,
        modifier = modifier,
        containerColor = containerColor,
    )
}
