package eu.kanade.domain.track.anime.interactor

import android.content.Context
import eu.kanade.domain.track.anime.store.DelayedAnimeTrackingStore
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.util.system.isOnline
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import tachiyomi.domain.track.anime.model.AnimeTrack

class TrackEpisodeTest {

    private val track = AnimeTrack(
        id = 7L,
        animeId = 3L,
        trackerId = 1L,
        remoteId = 1L,
        libraryId = null,
        title = "Frieren",
        lastEpisodeSeen = 1.0,
        totalEpisodes = 28L,
        status = 1L,
        score = 0.0,
        remoteUrl = "",
        startDate = 0L,
        finishDate = 0L,
        private = false,
    )

    @AfterEach
    fun tearDown() = unmockkAll()

    @Test
    fun `queues an update that fails while online`() {
        mockkStatic("eu.kanade.tachiyomi.util.system.NetworkExtensionsKt")
        val context = mockk<Context>()
        every { context.isOnline() } returns true
        val getTracks = mockk<GetAnimeTracks>()
        coEvery { getTracks.await(3L) } returns listOf(track)
        val trackerManager = mockk<TrackerManager>(relaxed = true)
        every { trackerManager.get(1L) } returns mockk {
            every { isLoggedIn } returns true
            every { animeService } returns mockk {
                coEvery { refresh(any()) } throws IllegalStateException("HTTP 500")
            }
        }
        val store = mockk<DelayedAnimeTrackingStore>(relaxed = true)
        val trackEpisode = TrackEpisode(getTracks, trackerManager, mockk<InsertAnimeTrack>(), store)

        runBlocking { trackEpisode.await(context, 3L, 2.0, setupJobOnFailure = false) }

        verify { store.addAnime(7L, 2.0) }
    }
}
