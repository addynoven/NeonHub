package neonhub.screentest.recents

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.presentation.history.HistoryDeleteAllDialog
import eu.kanade.presentation.history.HistoryFilterDialog
import eu.kanade.presentation.recents.RecentsDisplaySheet
import eu.kanade.presentation.recents.RecentsUpcomingDialog
import eu.kanade.presentation.recents.RecentsUpdatesFilterSheet
import eu.kanade.tachiyomi.ui.updates.UpdatesSettingsViewModel
import io.mockk.mockk
import neonhub.screentest.ScreenTest
import neonhub.screentest.library.WithViewModels
import org.junit.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR

class RecentsSheetsScreenTest : ScreenTest() {

    @Test
    fun `updates filter sheet`() {
        val settings = UpdatesSettingsViewModel(app.updatesPreferences, mockk(relaxed = true))
        show {
            WithViewModels(settings) {
                RecentsUpdatesFilterSheet(shown = RecentsKind.entries.toSet(), onDismissRequest = {})
            }
        }

        compose.onNodeWithText(string(MR.strings.action_filter_unread)).assertIsDisplayed()
        snapshot("recents/updates-filter", wholeScreen = true)
    }

    @Test
    fun `history filter sheet`() {
        show { HistoryFilterDialog(onDismissRequest = {}) }

        compose.onNodeWithText(string(TLMR.strings.history_filter_unfinished_title)).assertIsDisplayed()
        snapshot("recents/history-filter", wholeScreen = true)
    }

    @Test
    fun `display sheet`() {
        show { RecentsDisplaySheet(onDismissRequest = {}) }

        compose.onNodeWithText(string(TLMR.strings.recents_display_list)).assertIsDisplayed()
        snapshot("recents/display", wholeScreen = true)
    }

    @Test
    fun `upcoming dialog`() {
        show { RecentsUpcomingDialog(onDismissRequest = {}, onAnime = {}, onManga = {}) }

        compose.onNodeWithText(string(MR.strings.action_view_upcoming)).assertIsDisplayed()
        snapshot("recents/upcoming", wholeScreen = true)
    }

    @Test
    fun `clear history dialog`() {
        show { HistoryDeleteAllDialog(onDismissRequest = {}, onDelete = {}) }

        compose.onNodeWithText(string(MR.strings.clear_history_confirmation)).assertIsDisplayed()
        snapshot("recents/clear-history", wholeScreen = true)
    }
}
