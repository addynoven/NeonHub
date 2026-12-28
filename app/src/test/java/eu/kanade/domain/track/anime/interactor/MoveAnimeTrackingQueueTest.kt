package eu.kanade.domain.track.anime.interactor

import android.content.Context
import eu.kanade.domain.track.anime.service.DelayedAnimeTrackingUpdateJob
import eu.kanade.domain.track.anime.store.DelayedAnimeTrackingStore
import eu.kanade.domain.track.anime.store.MoveAnimeTrackingQueue
import eu.kanade.domain.track.manga.store.DelayedMangaTrackingStore
import eu.kanade.domain.track.manga.store.DelayedMangaTrackingStore.DelayedTrackingItem
import io.mockk.coEvery
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.model.AnimeTrack
import tachiyomi.domain.track.manga.interactor.GetMangaTracks

class MoveAnimeTrackingQueueTest {

    @AfterEach
    fun tearDown() = unmockkAll()

    @Test
    fun `moves anime updates, shares ambiguous ones and leaves manga ones`() {
        mockkObject(DelayedAnimeTrackingUpdateJob.Companion)
        justRun { DelayedAnimeTrackingUpdateJob.setupTask(any()) }
        val oldQueue = mockk<DelayedMangaTrackingStore>(relaxed = true)
        every { oldQueue.getMangaItems() } returns listOf(
            DelayedTrackingItem(trackId = 1L, lastChapterRead = 3f),
            DelayedTrackingItem(trackId = 2L, lastChapterRead = 4f),
            DelayedTrackingItem(trackId = 3L, lastChapterRead = 5f),
            DelayedTrackingItem(trackId = 4L, lastChapterRead = 200f),
        )
        val animeQueue = mockk<DelayedAnimeTrackingStore>(relaxed = true)
        val animeTrack = mockk<AnimeTrack> { every { totalEpisodes } returns 24L }
        val getAnimeTracks = mockk<GetAnimeTracks> {
            coEvery { awaitOne(any()) } returns animeTrack
            coEvery { awaitOne(3L) } returns null
        }
        val getMangaTracks = mockk<GetMangaTracks> {
            coEvery { awaitOne(any()) } returns null
            coEvery { awaitOne(2L) } returns mockk()
            coEvery { awaitOne(4L) } returns mockk()
        }
        val move = MoveAnimeTrackingQueue(
            oldQueue,
            animeQueue,
            getAnimeTracks,
            getMangaTracks,
            InMemoryPreferenceStore(),
        )

        runBlocking { move.await(mockk<Context>()) }

        verify { animeQueue.addAnime(1L, 3.0) }
        verify { oldQueue.removeMangaItem(1L) }
        verify { animeQueue.addAnime(2L, 4.0) }
        verify(exactly = 0) { oldQueue.removeMangaItem(2L) }
        verify(exactly = 0) { animeQueue.addAnime(3L, any()) }
        verify(exactly = 0) { animeQueue.addAnime(4L, any()) }
    }
}
