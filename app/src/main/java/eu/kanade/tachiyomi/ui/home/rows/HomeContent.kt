package eu.kanade.tachiyomi.ui.home.rows

import tachiyomi.domain.entries.EntryCover
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.home.BecauseLabel
import tachiyomi.domain.home.ForYouCandidate
import tachiyomi.domain.home.HomeRowSpec

/** A cover on Home. It opens [entryId] when known, else the [url] of [source], else a search for [title]. */
data class HomeCard(
    val title: String,
    val isAnime: Boolean,
    val coverUrl: String?,
    val entryId: Long? = null,
    val source: Long? = null,
    val url: String? = null,
    val label: BecauseLabel? = null,
    /** The names services know it by, to tell that two covers are one work. */
    val ids: Set<String> = emptySet(),
) {
    val cover: EntryCover
        get() = if (isAnime) {
            AnimeCover(entryId ?: -1, source ?: 0, false, coverUrl, 0)
        } else {
            MangaCover(entryId ?: -1, source ?: 0, false, coverUrl, 0)
        }
}

/** The continue banner. [itemId] is the chapter or episode a tap opens, unless [isFinished]. */
data class HomeBanner(
    val isAnime: Boolean,
    val isNovel: Boolean,
    val entryId: Long,
    val itemId: Long,
    val title: String,
    val itemName: String,
    val itemNumber: Double,
    val cover: EntryCover,
    /** The page a manga chapter was left on, 1-based. */
    val page: Long? = null,
    val minutesLeft: Long? = null,
    val progress: Float? = null,
    /** The chapter or episode was read or seen before and left partway this time: open it where it was left. */
    val resumeAgain: Boolean = false,
    val resumePage: Int? = null,
    /** Nothing left to read or watch: a tap opens the title's page. */
    val isFinished: Boolean = false,
)

data class HomeRow(
    val spec: HomeRowSpec,
    val sourceName: String = "",
    val savedSearchName: String? = null,
    /** The title a "because you read" row is about. */
    val becauseTitle: String = "",
    val becauseIsAnime: Boolean = false,
    /** The first "because you read" row: two lines of three. */
    val grid: Boolean = false,
    /** `null` until an extension row has been asked for the first time. */
    val cards: List<HomeCard>? = emptyList(),
    /** Set for a row of the "For you" part. */
    val forYou: ForYouCandidate? = null,
)

data class HomeContent(
    val banner: HomeBanner?,
    /** Top to bottom; the banner is one of them. */
    val rows: List<HomeRow>,
)
