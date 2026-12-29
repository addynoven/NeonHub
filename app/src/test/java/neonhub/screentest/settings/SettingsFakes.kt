package neonhub.screentest.settings

import android.graphics.Color
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.connections.discord.Discord
import eu.kanade.tachiyomi.data.download.DownloadEncryption
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.comick.Comick
import eu.kanade.tachiyomi.data.track.hikka.Hikka
import eu.kanade.tachiyomi.data.track.kitsu.Kitsu
import eu.kanade.tachiyomi.data.track.mangabaka.MangaBaka
import eu.kanade.tachiyomi.data.track.mangaupdates.MangaUpdates
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import eu.kanade.tachiyomi.data.track.shikimori.Shikimori
import eu.kanade.tachiyomi.data.track.simkl.Simkl
import eu.kanade.tachiyomi.data.track.tmdb.Tmdb
import eu.kanade.tachiyomi.data.track.trakt.Trakt
import eu.kanade.tachiyomi.live.LiveSourceStore
import eu.kanade.tachiyomi.util.LocalHttpServerHolder
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTestApp

/** What the settings pages ask the app graph for, beyond the preference classes. */
fun ScreenTestApp.stubSettings() {
    val app = this
    every { app.graph.getMangaCategories } returns mockk {
        every { subscribe() } returns flowOf(Invented.categories)
        coEvery { await() } returns Invented.categories
    }
    every { app.graph.getAnimeCategories } returns mockk {
        every { subscribe() } returns flowOf(Invented.categories)
        coEvery { await() } returns Invented.categories
    }
    every { app.graph.getMangaExtensionStoreCountAsFlow } returns mockk { every { subscribe() } returns flowOf(2L) }
    every { app.graph.getAnimeExtensionStoreCountAsFlow } returns mockk { every { subscribe() } returns flowOf(1L) }
    every { app.graph.getMangaFavorites } returns mockk { coEvery { await() } returns emptyList() }
    every { app.graph.getAnimeFavorites } returns mockk { coEvery { await() } returns emptyList() }
    every { app.graph.lnReaderPluginStore } returns mockk(relaxed = true) {
        every { storesFlow } returns MutableStateFlow(emptyList())
    }
    every { app.graph.liveSourceStore } returns LiveSourceStore(app.preferenceStore)
    every { app.graph.localHttpServerHolder } returns LocalHttpServerHolder(app.preferenceStore)
    every { app.graph.downloadEncryption } returns DownloadEncryption(app.preferenceStore)
    every { app.graph.chapterCache } returns mockk(relaxed = true) { coEvery { readableSize() } returns "12 MB" }

    val discord = mockk<Discord>(relaxed = true) {
        every { id } returns 201L
        every { nameRes() } returns R.string.connections_discord
        every { getLogo() } returns R.drawable.ic_discord_24dp
        every { getLogoColor() } returns Color.rgb(88, 101, 242)
    }
    every { app.graph.connectionsManager } returns mockk { every { this@mockk.discord } returns discord }

    val mangaBaka = tracker<MangaBaka>(1, "MangaBaka", R.drawable.brand_mangabaka)
    val myAnimeList = tracker<MyAnimeList>(2, "MyAnimeList", R.drawable.ic_tracker_mal)
    val aniList = tracker<Anilist>(3, "AniList", R.drawable.ic_tracker_anilist)
    val kitsu = tracker<Kitsu>(4, "Kitsu", R.drawable.ic_tracker_kitsu)
    val mangaUpdates = tracker<MangaUpdates>(5, "MangaUpdates", R.drawable.ic_manga_updates)
    val shikimori = tracker<Shikimori>(6, "Shikimori", R.drawable.ic_tracker_shikimori)
    val simkl = tracker<Simkl>(7, "Simkl", R.drawable.ic_tracker_simkl)
    val tmdb = tracker<Tmdb>(8, "TMDB", R.drawable.ic_tracker_tmdb)
    val trakt = tracker<Trakt>(9, "Trakt", R.drawable.ic_tracker_trakt)
    val hikka = tracker<Hikka>(10, "Hikka", R.drawable.brand_hikka)
    val comick = tracker<Comick>(11, "Comick", R.drawable.brand_comick)
    every { app.graph.trackerManager } returns mockk {
        every { trackers } returns emptyList()
        every { this@mockk.mangaBaka } returns mangaBaka
        every { this@mockk.myAnimeList } returns myAnimeList
        every { this@mockk.aniList } returns aniList
        every { this@mockk.kitsu } returns kitsu
        every { this@mockk.mangaUpdates } returns mangaUpdates
        every { this@mockk.shikimori } returns shikimori
        every { this@mockk.simkl } returns simkl
        every { this@mockk.tmdb } returns tmdb
        every { this@mockk.trakt } returns trakt
        every { this@mockk.hikka } returns hikka
        every { this@mockk.comick } returns comick
    }
}

/** A tracker nobody is logged in to. */
private inline fun <reified T : Tracker> tracker(trackerId: Long, label: String, logo: Int): T =
    mockk<T>(relaxed = true) {
        every { id } returns trackerId
        every { name } returns label
        every { getLogo() } returns logo
        every { getLogoColor() } returns Color.rgb(40, 40, 60)
        every { isLoggedIn } returns false
        every { isLoggedInFlow } returns flowOf(false)
        every { isRefreshingFlow } returns MutableStateFlow(false)
        every { refreshResultFlow } returns MutableSharedFlow()
    }
