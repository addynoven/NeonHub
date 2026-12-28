package neonhub.screentest.settings

import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.more.settings.screen.advanced.ExtensionHealthScreen
import eu.kanade.presentation.more.settings.screen.advanced.ExtensionHealthUiState
import eu.kanade.presentation.more.settings.screen.advanced.ExtensionHealthViewModel
import eu.kanade.presentation.more.settings.screen.debug.LogViewerFilter
import eu.kanade.presentation.more.settings.screen.debug.LogViewerScreen
import eu.kanade.presentation.more.settings.screen.debug.LogViewerViewModel
import eu.kanade.presentation.more.settings.screen.debug.WorkerInfoScreen
import eu.kanade.presentation.more.settings.screen.debug.WorkerInfoViewModel
import eu.kanade.tachiyomi.extension.health.ExtensionResult
import eu.kanade.tachiyomi.extension.health.Health
import eu.kanade.tachiyomi.extension.health.HealthTarget
import eu.kanade.tachiyomi.util.system.AppLogEntry
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import mihon.domain.extension.model.ContentWarning
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import neonhub.screentest.WithViewModel
import org.junit.Test
import tachiyomi.i18n.tail.TLMR

class SettingsToolsScreenTest : ScreenTest() {

    private fun target(name: String) = HealthTarget(
        kind = "manga",
        pkg = "invented.manga.${name.filter(Char::isLetter).lowercase()}",
        name = name,
        lang = "en",
        warning = ContentWarning.SAFE,
        version = "1.4.2",
    )

    private fun result(target: HealthTarget, health: Health, error: String? = null) = ExtensionResult(
        kind = target.kind,
        pkg = target.pkg,
        name = target.name,
        lang = target.lang,
        nsfw = false,
        version = target.version,
        health = health,
        error = error,
        totalMs = 1_400,
        testedAt = "2026-03-14T15:09:00Z",
    )

    @Test
    fun `extension health`() {
        val targets = listOf(target(Invented.SOURCE_NAME), target("Quiet Pier"), target("Amber Stacks"))
        val state = ExtensionHealthUiState(
            installed = targets,
            results = listOf(
                result(targets[0], Health.WORKING),
                result(targets[1], Health.SLOW),
                result(targets[2], Health.BROKEN, "HTTP 404"),
            ),
            savedCount = 3,
        )
        val viewModel = mockk<ExtensionHealthViewModel>(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(state)
        }
        show { WithViewModel(viewModel) { ExtensionHealthScreen() } }

        compose.onNodeWithText(string(TLMR.strings.ext_health_title)).assertExists()
        snapshot("settings/extension-health")
    }

    @Test
    fun `log viewer`() {
        val entries = listOf(
            AppLogEntry(1, 'I', "Sync", "03-14 15:09:00.000 I/Sync: Library is up to date"),
            AppLogEntry(2, 'W', "Downloader", "03-14 15:09:01.000 W/Downloader: Waiting for Wi-Fi"),
            AppLogEntry(3, 'E', "Source", "03-14 15:09:02.000 E/Source: HTTP 503 from the invented source"),
        )
        val viewModel = mockk<LogViewerViewModel>(relaxed = true) {
            every { visibleEntries } returns MutableStateFlow(entries)
            every { filter } returns MutableStateFlow(LogViewerFilter.ALL)
            every { query } returns MutableStateFlow<String?>(null)
        }
        show { WithViewModel(viewModel) { LogViewerScreen() } }

        compose.onNodeWithText("Library is up to date", substring = true).assertExists()
        snapshot("settings/log-viewer")
    }

    @Test
    fun `worker info`() {
        val viewModel = mockk<WorkerInfoViewModel>(relaxed = true) {
            every { enqueued } returns MutableStateFlow("Id: 1\nTags:\n - LibraryUpdate\nState: ENQUEUED\n")
            every { finished } returns MutableStateFlow("Id: 2\nTags:\n - BackupCreator\nState: SUCCEEDED\n")
            every { running } returns MutableStateFlow("-\n")
        }
        show { WithViewModel(viewModel) { WorkerInfoScreen() } }

        compose.onNodeWithText("Enqueued").assertExists()
        snapshot("settings/worker-info")
    }
}
