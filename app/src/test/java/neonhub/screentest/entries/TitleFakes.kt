package neonhub.screentest.entries

import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaViewModel
import io.mockk.every
import io.mockk.mockk
import neonhub.screentest.Invented
import tachiyomi.domain.entries.manga.model.Manga

object TitleFakes {

    fun mangaSource(id: Long = Invented.MANGA_SOURCE, name: String = Invented.SOURCE_NAME): MangaSource = mockk(
        relaxed = true,
    ) {
        every { this@mockk.id } returns id
        every { this@mockk.name } returns name
        every { lang } returns "en"
    }

    fun chapterItems(mangaId: Long = 1, count: Int = 5, read: Int = 2, selected: Set<Int> = emptySet()) =
        Invented.chapters(count, mangaId, read).map {
            ChapterList.Item(
                chapter = it,
                downloadState = MangaDownload.State.NOT_DOWNLOADED,
                downloadProgress = 0,
                selected = it.chapterNumber.toInt() in selected,
            )
        }

    fun mangaState(
        manga: Manga = Invented.manga(),
        source: MangaSource = mangaSource(),
        chapters: List<ChapterList.Item> = chapterItems(manga.id),
    ) = MangaViewModel.State.Success(
        manga = manga,
        source = source,
        isFromSource = false,
        chapters = chapters,
        availableScanlators = setOf("Harbor Scans"),
        excludedScanlators = emptySet(),
    )
}
