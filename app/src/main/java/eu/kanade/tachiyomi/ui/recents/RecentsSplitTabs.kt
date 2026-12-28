package eu.kanade.tachiyomi.ui.recents

import androidx.compose.runtime.Composable
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.RecentsSection
import eu.kanade.domain.ui.model.currentNavigationStyle
import mihon.core.navigation.LocalNavigator

/** Updates as its own tab, or pushed from More, when the two are split. */
@Composable
fun SplitUpdatesTab() {
    val navigator = LocalNavigator.current
    val fromMore = currentNavigationStyle() == NavStyle.MOVE_UPDATES_TO_MORE
    val up: () -> Unit = { navigator.pop() }
    RecentsScreen(RecentsSection.UPDATES, navigateUp = up.takeIf { fromMore })
}

/** History as its own tab, or pushed from More, when the two are split. */
@Composable
fun SplitHistoryTab() {
    val navigator = LocalNavigator.current
    val fromMore = currentNavigationStyle() == NavStyle.MOVE_HISTORY_TO_MORE
    val up: () -> Unit = { navigator.pop() }
    RecentsScreen(RecentsSection.HISTORY, navigateUp = up.takeIf { fromMore })
}
