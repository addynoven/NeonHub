package eu.kanade.tachiyomi.data.track.listimport

import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.items.chapter.interactor.SyncChaptersWithSource
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga

class ImportFetchTest {

    private val manga = Manga.create().copy(id = 1, ogTitle = "Paper Lanterns", url = "/paper")
    private val updateManga = mockk<UpdateManga>(relaxed = true)
    private val sync = mockk<SyncChaptersWithSource> {
        coEvery { await(any(), any(), any(), any(), any()) } returns emptyList()
    }
    private val source = mockk<MangaSource>()
    private val remote = SMangaUpdate(
        SManga.create().apply {
            url = "/paper"
            title = "Paper Lanterns"
        },
        emptyList(),
    )

    @Test
    fun `details come along with the chapter list`() = runBlocking<Unit> {
        coEvery { source.getMangaUpdate(any(), any(), any(), any()) } returns remote

        fetchImportedManga(manga, source, wantDetails = true, updateManga, sync)

        coVerify { source.getMangaUpdate(any(), any(), true, true) }
        coVerify { updateManga.awaitUpdateFromSource(manga, remote.manga, false, any(), true) }
        coVerify { sync.await(any(), manga, source, false, any()) }
    }

    @Test
    fun `failing details still give the chapter list, and nothing is marked as loaded`() = runBlocking<Unit> {
        coEvery { source.getMangaUpdate(any(), any(), true, true) } throws IllegalStateException("no details")
        coEvery { source.getMangaUpdate(any(), any(), false, true) } returns remote

        fetchImportedManga(manga, source, wantDetails = true, updateManga, sync)

        coVerify(exactly = 0) { updateManga.awaitUpdateFromSource(any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { sync.await(any(), manga, source, false, any()) }
    }

    @Test
    fun `a source that gives nothing doesn't stop the title being added`() = runBlocking<Unit> {
        coEvery { source.getMangaUpdate(any(), any(), any(), any()) } throws IllegalStateException("down")

        fetchImportedManga(manga, source, wantDetails = true, updateManga, sync)

        coVerify(exactly = 0) { sync.await(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `an anime falls back to the episode list alone`() = runBlocking<Unit> {
        val anime = Anime.create().copy(id = 1, ogTitle = "Paper Lanterns", url = "/paper")
        val update = mockk<UpdateAnimeFromRemote> {
            coEvery { awaitEpisodesUpdate(any(), any(), true, true, any(), any()) } returns
                Result.failure(IllegalStateException("no details"))
            coEvery { awaitEpisodesUpdate(any(), any(), false, true, any(), any()) } returns
                Result.success(mockk())
        }

        fetchImportedAnime(anime, mockk(), wantDetails = true, update)

        coVerify { update.awaitEpisodesUpdate(any(), anime, false, true, any(), any()) }
    }
}
