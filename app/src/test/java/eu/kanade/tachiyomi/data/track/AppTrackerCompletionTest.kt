package eu.kanade.tachiyomi.data.track

import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.service.completedAnimeIds
import tachiyomi.domain.track.anime.model.AnimeTrack

class AppTrackerCompletionTest {

    private fun track(animeId: Long, trackerId: Long, status: Long) = AnimeTrack(
        id = 0,
        animeId = animeId,
        trackerId = trackerId,
        remoteId = 0,
        libraryId = null,
        title = "Paper Lanterns",
        lastEpisodeSeen = 0.0,
        totalEpisodes = 0,
        status = status,
        score = 0.0,
        remoteUrl = "",
        startDate = 0,
        finishDate = 0,
        private = false,
    )

    @Test
    fun `one tracker saying completed is enough`() {
        val tracks = listOf(
            track(1, TrackerManager.ANILIST, Anilist.WATCHING),
            track(1, 1L, MyAnimeList.COMPLETED),
            track(2, TrackerManager.ANILIST, Anilist.DROPPED),
            track(3, TrackerManager.ANILIST, Anilist.COMPLETED),
        )

        AppTrackerCompletion().completedAnimeIds(tracks) shouldBe setOf(1L, 3L)
    }
}
