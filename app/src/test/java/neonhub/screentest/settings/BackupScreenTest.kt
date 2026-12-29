package neonhub.screentest.settings

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.more.settings.screen.data.CreateBackupScreen
import eu.kanade.presentation.more.settings.screen.data.CreateBackupViewModel
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupViewModel
import eu.kanade.presentation.more.settings.screen.data.SyncOptionsScreenModel
import eu.kanade.presentation.more.settings.screen.data.SyncSettingsSelector
import eu.kanade.presentation.more.settings.screen.data.SyncSettingsSelectorModel
import eu.kanade.presentation.more.settings.screen.data.SyncTriggerOptionsScreen
import eu.kanade.tachiyomi.data.backup.BackupFileValidator
import io.mockk.coEvery
import io.mockk.mockk
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.WithViewModel
import org.junit.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR

class BackupScreenTest : ScreenTest() {

    @Test
    fun `create backup`() {
        val viewModel = CreateBackupViewModel()
        show { WithViewModel(viewModel) { CreateBackupScreen() } }

        compose.onAllNodesWithText(string(MR.strings.pref_create_backup))[0].assertExists()
        snapshot("settings/backup-create")
    }

    @Test
    fun `restore backup with things missing`() {
        val validator = mockk<BackupFileValidator> {
            coEvery { validate(any()) } returns
                BackupFileValidator.Results(listOf(Invented.SOURCE_NAME), listOf("AniList"))
        }
        val viewModel = RestoreBackupViewModel("content://invented/backup.tachibk", validator, app)
        show { WithViewModel(viewModel) { RestoreBackupScreen("content://invented/backup.tachibk") } }

        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodes(hasText(Invented.SOURCE_NAME, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(string(MR.strings.action_restore)).assertExists()
        snapshot("settings/backup-restore")
    }

    @Test
    fun `sync triggers`() {
        val viewModel = SyncOptionsScreenModel(app.syncPreferences)
        show { WithViewModel(viewModel) { SyncTriggerOptionsScreen() } }

        compose.onNodeWithText(string(TLMR.strings.pref_sync_options)).assertExists()
        snapshot("settings/sync-triggers")
    }

    @Test
    fun `choose what to sync`() {
        val viewModel = SyncSettingsSelectorModel(app.syncPreferences)
        show { WithViewModel(viewModel) { SyncSettingsSelector() } }

        compose.onNodeWithText(string(TLMR.strings.pref_choose_what_to_sync)).assertExists()
        snapshot("settings/sync-selector")
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
