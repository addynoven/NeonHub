package neonhub.screentest

import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.source.online.HttpSource
import io.mockk.every
import io.mockk.mockk
import mihon.domain.extension.model.ContentWarning
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.history.anime.model.AnimeHistoryWithRelations
import tachiyomi.domain.history.manga.model.MangaHistoryWithRelations
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.track.anime.model.AnimeTrack
import tachiyomi.domain.track.manga.model.MangaTrack
import tachiyomi.domain.updates.anime.model.AnimeUpdatesWithRelations
import tachiyomi.domain.updates.manga.model.MangaUpdatesWithRelations
import java.util.Date
import kotlin.time.Instant
import tachiyomi.domain.source.anime.model.AnimeSource as AnimeSourceModel
import tachiyomi.domain.source.manga.model.Source as MangaSourceModel

/**
 * Made-up data for every screen test: nothing from anyone's library goes into a test or a picture. Every date is fixed
 * and in the past, so a screen that writes "3 days ago" for recent dates writes the date instead. For a screen that
 * shows today's date, call [ScreenTest.fixToday].
 */
object Invented {
    val NOW: Instant = Instant.parse("2026-03-14T15:09:00Z")
    val NOW_MILLIS = NOW.toEpochMilliseconds()
    private const val DAY = 24 * 60 * 60 * 1000L

    const val MANGA_SOURCE = 4_100L
    const val ANIME_SOURCE = 4_200L

    /** In the id range of LNReader plugins, which is what makes a manga a novel. */
    const val NOVEL_SOURCE = 0x4C4E000000000001L

    const val SOURCE_NAME = "Paper Harbor"
    const val ANIME_SOURCE_NAME = "Lighthouse Reels"
    const val NOVEL_SOURCE_NAME = "Inkwell Press"

    val titles = listOf(
        "The Lantern Keeper's Apprentice",
        "Orchard of Glass",
        "Seven Winters in Vellmar",
        "My Neighbour Is a Retired Comet",
        "Clockwork Tea Society",
        "Saltwater Cartographers",
        "A Quiet Week on the Moon",
        "The Ninth Umbrella",
        "Rooftop Beekeepers",
    )

    const val AUTHOR = "Aki Toru"
    const val ARTIST = "Mira Holm"
    const val DESCRIPTION =
        "A young apprentice tends the last lantern on a foggy coast and learns why it must never go out."
    val genres = listOf("Fantasy", "Slice of Life", "Mystery")

    /** A gallery name as an extension might give it: group, convention, two languages and tags. */
    const val GALLERY_TITLE =
        "[Moon Rabbit Workshop (Aki Toru)] Tsukiakari no Shiori | The Extremely Long Account of a Librarian Who " +
            "Catalogues Moonlight Across Seventeen Provinces (C101) [English] [Digital]"

    fun manga(
        id: Long = 1,
        title: String = titles[((id - 1) % titles.size).toInt()],
        source: Long = MANGA_SOURCE,
        favorite: Boolean = true,
    ): Manga = Manga.create().copy(
        id = id,
        source = source,
        url = "/manga/$id",
        ogTitle = title,
        ogAuthor = AUTHOR,
        ogArtist = ARTIST,
        ogDescription = DESCRIPTION,
        ogGenre = genres,
        ogStatus = 1,
        thumbnailUrl = "fake://manga/$id",
        favoriteAt = NOW_MILLIS.takeIf { favorite },
        initialized = true,
    )

    fun novel(
        id: Long = 21,
        title: String = titles[((id - 1) % titles.size).toInt()],
        favorite: Boolean = true,
    ): Manga = manga(id, title, NOVEL_SOURCE, favorite)

    fun anime(
        id: Long = 1,
        title: String = titles[((id - 1) % titles.size).toInt()],
        source: Long = ANIME_SOURCE,
        favorite: Boolean = true,
    ): Anime = Anime.create().copy(
        id = id,
        source = source,
        url = "/anime/$id",
        ogTitle = title,
        ogAuthor = AUTHOR,
        ogArtist = ARTIST,
        ogDescription = DESCRIPTION,
        ogGenre = genres,
        ogStatus = 1,
        thumbnailUrl = "fake://anime/$id",
        favorite = favorite,
        dateAdded = if (favorite) NOW_MILLIS else 0,
        initialized = true,
    )

    fun chapter(
        number: Int = 1,
        mangaId: Long = 1,
        read: Boolean = false,
        bookmark: Boolean = false,
        lastPageRead: Long = 0,
        scanlator: String? = "Harbor Scans",
    ): Chapter = Chapter.create().copy(
        id = mangaId * 1_000 + number,
        mangaId = mangaId,
        read = read,
        bookmark = bookmark,
        lastPageRead = lastPageRead,
        url = "/chapter/$number",
        name = "Chapter $number",
        chapterNumber = number.toDouble(),
        scanlator = scanlator,
        sourceOrder = -number.toLong(),
        dateUpload = NOW_MILLIS - (100 - number) * DAY,
        dateFetch = NOW_MILLIS - (100 - number) * DAY,
    )

    fun chapters(count: Int = 8, mangaId: Long = 1, read: Int = 3): List<Chapter> =
        (count downTo 1).map { chapter(it, mangaId, read = it <= read) }

    fun episode(
        number: Int = 1,
        animeId: Long = 1,
        seen: Boolean = false,
        bookmark: Boolean = false,
        lastSecondSeen: Long = 0,
        totalSeconds: Long = 24 * 60 * 1000L,
    ): Episode = Episode.create().copy(
        id = animeId * 1_000 + number,
        animeId = animeId,
        seen = seen,
        bookmark = bookmark,
        lastSecondSeen = lastSecondSeen,
        totalSeconds = totalSeconds,
        url = "/episode/$number",
        name = "Episode $number",
        episodeNumber = number.toDouble(),
        sourceOrder = -number.toLong(),
        dateUpload = NOW_MILLIS - (100 - number) * DAY,
        dateFetch = NOW_MILLIS - (100 - number) * DAY,
    )

    fun episodes(count: Int = 8, animeId: Long = 1, seen: Int = 3): List<Episode> =
        (count downTo 1).map { episode(it, animeId, seen = it <= seen) }

    fun category(id: Long = 1, name: String = "Reading", order: Long = id, hidden: Boolean = false) =
        Category(id = id, name = name, order = order, flags = 0, hidden = hidden)

    val categories = listOf(category(0, ""), category(1, "Reading"), category(2, "Finished"))

    fun libraryManga(manga: Manga = manga(), category: Long = 0, total: Long = 24, read: Long = 9) = LibraryManga(
        manga = manga,
        category = category,
        totalChapters = total,
        readCount = read,
        bookmarkCount = 0,
        latestUpload = NOW_MILLIS - DAY * 20,
        chapterFetchedAt = NOW_MILLIS - DAY * 20,
        lastRead = NOW_MILLIS - DAY * 10,
    )

    fun libraryAnime(anime: Anime = anime(), category: Long = 0, total: Long = 12, seen: Long = 4) = LibraryAnime(
        anime = anime,
        category = category,
        totalCount = total,
        seenCount = seen,
        bookmarkCount = 0,
        fillermarkCount = 0,
        latestUpload = NOW_MILLIS - DAY * 20,
        episodeFetchedAt = NOW_MILLIS - DAY * 20,
        lastSeen = NOW_MILLIS - DAY * 10,
    )

    fun mangaHistory(manga: Manga = manga(), chapter: Int = 3, daysAgo: Int = 10) = MangaHistoryWithRelations(
        id = manga.id,
        chapterId = manga.id * 1_000 + chapter,
        mangaId = manga.id,
        title = manga.title,
        chapterNumber = chapter.toDouble(),
        lastPageRead = 0,
        readAt = Date(NOW_MILLIS - DAY * daysAgo),
        readDuration = 0,
        coverData = manga.asMangaCover(),
    )

    fun animeHistory(anime: Anime = anime(), episode: Int = 3, daysAgo: Int = 10) = AnimeHistoryWithRelations(
        id = anime.id,
        episodeId = anime.id * 1_000 + episode,
        animeId = anime.id,
        title = anime.title,
        episodeNumber = episode.toDouble(),
        seenAt = Date(NOW_MILLIS - DAY * daysAgo),
        coverData = anime.asAnimeCover(),
    )

    fun mangaUpdate(manga: Manga = manga(), chapter: Int = 9, daysAgo: Int = 10, read: Boolean = false) =
        MangaUpdatesWithRelations(
            mangaId = manga.id,
            mangaTitle = manga.title,
            chapterId = manga.id * 1_000 + chapter,
            chapterName = "Chapter $chapter",
            scanlator = "Harbor Scans",
            chapterUrl = "/chapter/$chapter",
            read = read,
            bookmark = false,
            lastPageRead = 0,
            sourceId = manga.source,
            dateFetch = NOW_MILLIS - DAY * daysAgo,
            coverData = manga.asMangaCover(),
        )

    fun animeUpdate(anime: Anime = anime(), episode: Int = 9, daysAgo: Int = 10, seen: Boolean = false) =
        AnimeUpdatesWithRelations(
            animeId = anime.id,
            animeTitle = anime.title,
            episodeId = anime.id * 1_000 + episode,
            episodeName = "Episode $episode",
            scanlator = null,
            episodeUrl = "/episode/$episode",
            seen = seen,
            bookmark = false,
            fillermark = false,
            lastSecondSeen = 0,
            totalSeconds = 0,
            sourceId = anime.source,
            dateFetch = NOW_MILLIS - DAY * daysAgo,
            coverData = anime.asAnimeCover(),
        )

    fun mangaTrack(manga: Manga = manga(), trackerId: Long = 2) = MangaTrack(
        id = manga.id,
        mangaId = manga.id,
        trackerId = trackerId,
        remoteId = 500 + manga.id,
        libraryId = null,
        title = manga.title,
        lastChapterRead = 3.0,
        totalChapters = 24,
        status = 1,
        score = 8.0,
        remoteUrl = "https://tracker.invalid/manga/${manga.id}",
        startDate = NOW_MILLIS - DAY * 30,
        finishDate = 0,
        private = false,
    )

    fun animeTrack(anime: Anime = anime(), trackerId: Long = 2) = AnimeTrack(
        id = anime.id,
        animeId = anime.id,
        trackerId = trackerId,
        remoteId = 500 + anime.id,
        libraryId = null,
        title = anime.title,
        lastEpisodeSeen = 3.0,
        totalEpisodes = 12,
        status = 1,
        score = 8.0,
        remoteUrl = "https://tracker.invalid/anime/${anime.id}",
        startDate = NOW_MILLIS - DAY * 30,
        finishDate = 0,
        private = false,
    )

    fun mangaSource(id: Long = MANGA_SOURCE, name: String = SOURCE_NAME, lang: String = "en") =
        MangaSourceModel(id = id, lang = lang, name = name, supportsLatest = true, isStub = false)

    fun animeSource(id: Long = ANIME_SOURCE, name: String = ANIME_SOURCE_NAME, lang: String = "en") =
        AnimeSourceModel(id = id, lang = lang, name = name, supportsLatest = true, isStub = false)

    fun mangaDownload(manga: Manga = manga(), chapter: Int = 4): MangaDownload {
        val source = mockk<HttpSource>(relaxed = true) {
            every { id } returns manga.source
            every { name } returns SOURCE_NAME
        }
        return MangaDownload(source, manga, chapter(chapter, manga.id))
    }

    fun animeDownload(anime: Anime = anime(), episode: Int = 4): AnimeDownload {
        val source = mockk<AnimeHttpSource>(relaxed = true) {
            every { id } returns anime.source
            every { name } returns ANIME_SOURCE_NAME
        }
        return AnimeDownload(source, anime, episode(episode, anime.id))
    }

    fun mangaExtension(name: String = SOURCE_NAME, hasUpdate: Boolean = false) = MangaExtension.Loaded(
        name = name,
        pkgName = "invented.manga.${name.filter(Char::isLetter).lowercase()}",
        versionName = "1.4.2",
        versionCode = 2,
        libVersion = 1.4,
        lang = "en",
        contentWarning = ContentWarning.SAFE,
        isShared = false,
        signatureHash = "invented",
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = hasUpdate,
    )

    fun animeExtension(name: String = ANIME_SOURCE_NAME, hasUpdate: Boolean = false) = AnimeExtension.Loaded(
        name = name,
        pkgName = "invented.anime.${name.filter(Char::isLetter).lowercase()}",
        versionName = "14.2",
        versionCode = 2,
        libVersion = 14.0,
        lang = "en",
        contentWarning = ContentWarning.SAFE,
        isTorrent = false,
        isShared = false,
        signatureHash = "invented",
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = hasUpdate,
    )
}
