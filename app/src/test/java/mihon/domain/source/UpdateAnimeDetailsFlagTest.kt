package mihon.domain.source

import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SAnimeEpisodeUpdate
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.runBlocking
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository

class UpdateAnimeDetailsFlagTest {

    private val written = slot<AnimeUpdate>()
    private val anime = Anime.create().copy(id = 1, ogTitle = "Paper Lanterns", url = "/paper")
    private val repository = mockk<AnimeRepository> {
        coEvery { updateAnime(capture(written)) } returns true
        coEvery { getAnimeById(1) } returns anime
    }
    private val source = mockk<AnimeSource> {
        coEvery { getAnimeEpisodeUpdate(any(), any(), any(), any()) } returns
            SAnimeEpisodeUpdate(
                SAnime.create().apply {
                    url = "/paper"
                    title = "Paper Lanterns"
                },
                emptyList(),
            )
    }
    private val update = UpdateAnimeFromRemote(
        sourceManager = mockk(),
        episodeRepository = mockk { coEvery { getEpisodeByAnimeId(any()) } returns emptyList() },
        animeRepository = repository,
        syncEpisodesWithSource = mockk { coEvery { await(any(), any(), any(), any(), any()) } returns emptyList() },
        syncSeasonsWithSource = mockk(),
        coverCache = mockk(),
        backgroundCache = mockk(),
    )

    @Test
    fun `an episode check does not say the details are loaded`() = runBlocking<Unit> {
        update.awaitEpisodesUpdate(source, anime, fetchEpisodes = true).getOrThrow()

        written.captured.initialized shouldBe null
    }

    @Test
    fun `a details refresh says the details are loaded`() = runBlocking<Unit> {
        update.awaitEpisodesUpdate(source, anime, fetchDetails = true).getOrThrow()

        written.captured.initialized shouldBe true
    }
}
