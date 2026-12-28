package eu.kanade.tachiyomi.ui.stats

import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.manga.LibraryManga

// SY --> an entry outside the library, counted by Statistics' "Include all read entries"

fun nonLibraryManga(manga: Manga, chapters: List<Chapter>) = LibraryManga(
    manga = manga,
    category = 0L,
    totalChapters = chapters.size.toLong(),
    readCount = chapters.count { it.read }.toLong(),
    bookmarkCount = chapters.count { it.bookmark }.toLong(),
    latestUpload = chapters.maxOfOrNull { it.dateUpload } ?: 0L,
    chapterFetchedAt = chapters.maxOfOrNull { it.dateFetch } ?: 0L,
    lastRead = 0L,
)

fun nonLibraryAnime(anime: Anime, episodes: List<Episode>) = LibraryAnime(
    anime = anime,
    category = 0L,
    totalCount = episodes.size.toLong(),
    seenCount = episodes.count { it.seen }.toLong(),
    bookmarkCount = episodes.count { it.bookmark }.toLong(),
    fillermarkCount = episodes.count { it.fillermark }.toLong(),
    latestUpload = episodes.maxOfOrNull { it.dateUpload } ?: 0L,
    episodeFetchedAt = episodes.maxOfOrNull { it.dateFetch } ?: 0L,
    lastSeen = 0L,
)
// SY <--
