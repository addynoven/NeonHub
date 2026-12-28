package neonhub.screentest

import android.app.Application
import aniyomi.core.common.torrent.TorrentPreferences
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.connections.service.ConnectionsPreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.domain.ui.ModePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.core.security.PrivacyPreferences
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.library.LibraryJobProgress
import eu.kanade.tachiyomi.extension.health.ExtensionHealthPreferences
import eu.kanade.tachiyomi.network.NetworkPreferences
import eu.kanade.tachiyomi.ui.player.settings.AdvancedPlayerPreferences
import eu.kanade.tachiyomi.ui.player.settings.AudioPreferences
import eu.kanade.tachiyomi.ui.player.settings.DecoderPreferences
import eu.kanade.tachiyomi.ui.player.settings.GesturePreferences
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import exh.source.ExhPreferences
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import mihon.app.di.AppGraph
import mihon.core.metro.GraphProvider
import tachiyomi.core.common.storage.FolderProvider
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.storage.service.StoragePreferences
import tachiyomi.domain.updates.service.UpdatesPreferences

/**
 * Stands in for [eu.kanade.tachiyomi.App] so nothing of the real app starts: no database, no extensions, no jobs.
 * Screens that read `context.appGraph` get a mock: real preference classes that live in memory, source managers with
 * nothing installed, and a relaxed mock for everything else. A test that needs more stubs it on the same mock:
 * `every { app.graph.trackerManager } returns ...`.
 */
class ScreenTestApp :
    Application(),
    GraphProvider<AppGraph> {

    val preferenceStore = FakePreferenceStore()

    val basePreferences by lazy { BasePreferences(this, preferenceStore) }
    val uiPreferences = UiPreferences(preferenceStore)
    val modePreferences = ModePreferences(preferenceStore)
    val extensionHealthPreferences = ExtensionHealthPreferences(preferenceStore)
    val exhPreferences = ExhPreferences(preferenceStore)
    val readerPreferences = ReaderPreferences(preferenceStore)
    val playerPreferences = PlayerPreferences(preferenceStore)
    val gesturePreferences = GesturePreferences(preferenceStore)
    val advancedPlayerPreferences = AdvancedPlayerPreferences(preferenceStore)
    val decoderPreferences = DecoderPreferences(preferenceStore)
    val audioPreferences = AudioPreferences(preferenceStore)
    val subtitlePreferences = SubtitlePreferences(preferenceStore)
    val torrentPreferences = TorrentPreferences(preferenceStore)
    val connectionsPreferences = ConnectionsPreferences(preferenceStore)
    val syncPreferences = SyncPreferences(preferenceStore)
    val networkPreferences = NetworkPreferences(preferenceStore)
    val libraryPreferences = LibraryPreferences(preferenceStore)
    val updatesPreferences = UpdatesPreferences(preferenceStore)
    val sourcePreferences = SourcePreferences(preferenceStore)
    val trackPreferences = TrackPreferences(preferenceStore)
    val backupPreferences = BackupPreferences(preferenceStore)
    val storagePreferences = StoragePreferences(
        mockk<FolderProvider> { every { path() } returns "file:///storage/emulated/0/NeonHub" },
        preferenceStore,
    )
    val privacyPreferences = PrivacyPreferences(preferenceStore)
    val securityPreferences = SecurityPreferences(preferenceStore)
    val downloadPreferences = DownloadPreferences(preferenceStore)

    val mangaSourceManager: MangaSourceManager = mockk(relaxed = true) {
        every { catalogueSources } returns flowOf(emptyList())
        coEvery { this@mockk.get(any()) } returns null
        coEvery { getOnlineSources() } returns emptyList()
        coEvery { getCatalogueSources() } returns emptyList()
        coEvery { getStubSources() } returns emptyList()
    }
    val animeSourceManager: AnimeSourceManager = mockk(relaxed = true) {
        every { isInitialized } returns MutableStateFlow(true)
        every { sources } returns flowOf(emptyList())
        every { this@mockk.get(any()) } returns null
    }

    override val graph: AppGraph by lazy {
        val app = this
        mockk<AppGraph>(relaxed = true) {
            every { context } returns app
            every { preferenceStore } returns app.preferenceStore
            every { basePreferences } returns app.basePreferences
            every { uiPreferences } returns app.uiPreferences
            every { modePreferences } returns app.modePreferences
            every { extensionHealthPreferences } returns app.extensionHealthPreferences
            every { exhPreferences } returns app.exhPreferences
            every { readerPreferences } returns app.readerPreferences
            every { playerPreferences } returns app.playerPreferences
            every { gesturePreferences } returns app.gesturePreferences
            every { advancedPlayerPreferences } returns app.advancedPlayerPreferences
            every { decoderPreferences } returns app.decoderPreferences
            every { audioPreferences } returns app.audioPreferences
            every { subtitlePreferences } returns app.subtitlePreferences
            every { torrentPreferences } returns app.torrentPreferences
            every { connectionsPreferences } returns app.connectionsPreferences
            every { syncPreferences } returns app.syncPreferences
            every { networkPreferences } returns app.networkPreferences
            every { libraryPreferences } returns app.libraryPreferences
            every { updatesPreferences } returns app.updatesPreferences
            every { sourcePreferences } returns app.sourcePreferences
            every { trackPreferences } returns app.trackPreferences
            every { backupPreferences } returns app.backupPreferences
            every { storagePreferences } returns app.storagePreferences
            every { privacyPreferences } returns app.privacyPreferences
            every { securityPreferences } returns app.securityPreferences
            every { downloadPreferences } returns app.downloadPreferences
            every { mangaSourceManager } returns app.mangaSourceManager
            every { animeSourceManager } returns app.animeSourceManager
            every { libraryJobProgress } returns LibraryJobProgress()
            every { json } returns Json { ignoreUnknownKeys = true }
        }
    }
}
