package neonhub.screentest.entries

import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaViewModel
import io.mockk.every
import io.mockk.mockk
import neonhub.screentest.Invented
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.related.model.RelatedKind
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.model.RelatedTitles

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
        related: RelatedTitles = RelatedTitles.EMPTY,
    ) = MangaViewModel.State.Success(
        manga = manga,
        source = source,
        isFromSource = false,
        chapters = chapters,
        availableScanlators = setOf("Harbor Scans"),
        excludedScanlators = emptySet(),
        relatedTitles = related,
    )

    /** A series with a part before this one, a part after it, an adaptation and a side story. */
    fun related(format: String = "MANGA"): RelatedTitles {
        fun media(id: Int, title: String, kind: RelatedKind, year: Int) =
            RelatedMedia("anilist", "$id", title, "fake://related/$id", format, year, kind = kind)
        val current = media(1, "The Lantern Keeper's Apprentice", RelatedKind.CURRENT, 2022)
        return RelatedTitles(
            chain = listOf(
                media(2, "Embers of the Lantern", RelatedKind.PREQUEL, 2020),
                current,
                media(3, "The Lighthouse Year", RelatedKind.SEQUEL, 2024),
            ),
            adaptations = listOf(media(4, "Lantern Keeper: The Animation", RelatedKind.ADAPTATION, 2025)),
            sideStories = listOf(media(5, "Moth Days", RelatedKind.SIDE_STORY, 2023)),
        )
    }
}
