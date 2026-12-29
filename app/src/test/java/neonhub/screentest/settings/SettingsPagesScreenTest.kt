package neonhub.screentest.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEventBus
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsAdvancedScreen
import eu.kanade.presentation.more.settings.screen.SettingsBrowseScreen
import eu.kanade.presentation.more.settings.screen.SettingsConnectionsScreen
import eu.kanade.presentation.more.settings.screen.SettingsContentModeScreen
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import eu.kanade.presentation.more.settings.screen.SettingsDiscordScreen
import eu.kanade.presentation.more.settings.screen.SettingsDownloadScreen
import eu.kanade.presentation.more.settings.screen.SettingsEhScreen
import eu.kanade.presentation.more.settings.screen.SettingsLibraryScreen
import eu.kanade.presentation.more.settings.screen.SettingsNovelsScreen
import eu.kanade.presentation.more.settings.screen.SettingsPowerUserScreen
import eu.kanade.presentation.more.settings.screen.SettingsReaderScreen
import eu.kanade.presentation.more.settings.screen.SettingsSecurityScreen
import eu.kanade.presentation.more.settings.screen.SettingsTrackingScreen
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsAdvancedScreen
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsAudioScreen
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsDecoderScreen
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsGesturesScreen
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsPlayerScreen
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsSubtitleScreen
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsTorrentScreen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.storage.DiskUtil
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import neonhub.screentest.ScreenTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.tail.TLMR
import java.io.File

/** Every settings page with the shared layout. Appearance has its own test. */
@RunWith(ParameterizedRobolectricTestRunner::class)
class SettingsPagesScreenTest(private val page: Page) : ScreenTest() {

    class Page(val name: String, val screen: SearchableSettings, val first: ScreenTest.() -> String) {
        override fun toString() = name
    }

    // The Data page draws the disk's free space, which differs from machine to machine
    @Before
    fun fakes() {
        app.stubSettings()
        mockkObject(DiskUtil)
        every { DiskUtil.getExternalStorages(any()) } returns listOf(File("/storage/emulated/0"))
        every { DiskUtil.getAvailableStorageSpace(any<File>()) } returns 40_000_000_000L
        every { DiskUtil.getTotalStorageSpace(any<File>()) } returns 128_000_000_000L
    }

    @After
    fun realDisk() = unmockkObject(DiskUtil)

    @Test
    fun `settings page`() {
        val bus = ResultEventBus()
        show {
            CompositionLocalProvider(LocalResultEventBus.provides(bus)) { page.screen.Content() }
        }

        compose.onAllNodesWithText(page.first(this))[0].assertIsDisplayed()
        snapshot("settings/page-${page.name}")

        scrollToEnd()
    }

    private fun scrollToEnd() {
        val list = compose.onAllNodes(hasScrollAction())[0]
        fun atEnd(): Boolean {
            val range = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            return range.value() >= range.maxValue()
        }
        var tries = 0
        while (!atEnd() && tries++ < 60) {
            list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 2_000f) }
            compose.waitForIdle()
        }
        check(atEnd()) { "${page.name} did not reach its end" }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun pages(): List<Array<Any>> = listOf(
            Page("advanced", SettingsAdvancedScreen) { string(MR.strings.pref_dump_crash_logs) },
            Page("browse", SettingsBrowseScreen) { string(MR.strings.label_sources) },
            Page("connections", SettingsConnectionsScreen) { app.getString(R.string.special_services) },
            Page("content", SettingsContentModeScreen) { string(TLMR.strings.pref_content_types) },
            Page("data", SettingsDataScreen) { string(MR.strings.pref_storage_location) },
            Page("discord", SettingsDiscordScreen) { app.getString(R.string.discord_accounts) },
            Page("download", SettingsDownloadScreen) { string(MR.strings.connected_to_wifi) },
            Page("eh", SettingsEhScreen) { string(TLMR.strings.pref_eh_enable_ehentai) },
            Page("library", SettingsLibraryScreen) { string(AYMR.strings.general_categories) },
            Page("novels", SettingsNovelsScreen) { string(TLMR.strings.label_novel_stores) },
            Page("power-user", SettingsPowerUserScreen) {
                string(TLMR.strings.pref_power_collapsible_categories)
            },
            Page("reader", SettingsReaderScreen) { string(MR.strings.pref_viewer_type) },
            Page("security", SettingsSecurityScreen) { string(MR.strings.hide_notification_content) },
            // Written out in the app too, not a string resource
            Page("tracking", SettingsTrackingScreen) { "Import your AniList or MyAnimeList list" },
            Page("player", PlayerSettingsPlayerScreen) { string(AYMR.strings.pref_progress_mark_as_seen) },
            Page("player-gestures", PlayerSettingsGesturesScreen) {
                string(AYMR.strings.pref_category_player_sliders)
            },
            Page("player-decoder", PlayerSettingsDecoderScreen) { string(AYMR.strings.pref_try_hw) },
            Page("player-subtitles", PlayerSettingsSubtitleScreen) {
                string(AYMR.strings.pref_player_subtitle_lang)
            },
            Page("player-audio", PlayerSettingsAudioScreen) {
                string(TLMR.strings.pref_player_audio_default_language)
            },
            Page("player-torrents", PlayerSettingsTorrentScreen) {
                string(AYMR.strings.pref_player_torrents_enable)
            },
            Page("player-advanced", PlayerSettingsAdvancedScreen) { string(AYMR.strings.pref_mpv_user_files) },
        ).map { arrayOf<Any>(it) }
    }
}
