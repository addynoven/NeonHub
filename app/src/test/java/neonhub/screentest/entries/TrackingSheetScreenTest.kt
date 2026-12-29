package neonhub.screentest.entries

import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import eu.kanade.presentation.track.anime.AnimeTrackInfoDialogHome
import eu.kanade.presentation.track.manga.MangaTrackInfoDialogHome
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.ui.entries.anime.track.AnimeTrackItem
import eu.kanade.tachiyomi.ui.entries.manga.track.MangaTrackItem
import io.mockk.every
import io.mockk.mockk
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The tracking sheet with one tracker that has the title and one that does not. */
class TrackingSheetScreenTest : ScreenTest() {

    private val tracked = tracker(id = 2, name = "Example Tracker")
    private val untracked = tracker(id = 3, name = "Other Tracker")
    private val dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

    /** One service for both manga and anime, as AniList and MyAnimeList are. */
    private fun tracker(id: Long, name: String): Tracker = mockk<Tracker>(
        relaxed = true,
        moreInterfaces = arrayOf(MangaTracker::class, AnimeTracker::class),
    ) {
        val manga = this as MangaTracker
        val anime = this as AnimeTracker
        every { this@mockk.id } returns id
        every { this@mockk.name } returns name
        every { getLogo() } returns R.drawable.ic_tracker_anilist
        every { getLogoColor() } returns Color.rgb(18, 25, 35)
        every { supportsReadingDates } returns true
        every { mangaService } returns manga
        every { animeService } returns anime
        every { manga.getScoreList() } returns listOf("0", "8")
        every { anime.getScoreList() } returns listOf("0", "8")
        every { manga.getStatusForManga(any()) } returns MR.strings.reading
        every { anime.getStatusForAnime(any()) } returns AYMR.strings.watching
        every { manga.displayScore(any()) } returns "8"
        every { anime.displayScore(any()) } returns "8"
    }

    @Test
    fun `manga tracking sheet`() {
        val items = listOf(MangaTrackItem(Invented.mangaTrack(), tracked), MangaTrackItem(null, untracked))
        show {
            MangaTrackInfoDialogHome(
                trackItems = items,
                dateFormat = dates,
                onStatusClick = {},
                onChapterClick = {},
                onScoreClick = {},
                onStartDateEdit = {},
                onEndDateEdit = {},
                onNewSearch = {},
                onOpenInBrowser = {},
                onRemoved = {},
                onCopyLink = {},
                onTogglePrivate = {},
            )
        }

        compose.onAllNodesWithText(Invented.titles[0])[0].assertIsDisplayed()
        snapshot("entries/tracking-manga")
    }

    @Test
    fun `anime tracking sheet`() {
        val items = listOf(AnimeTrackItem(Invented.animeTrack(), tracked), AnimeTrackItem(null, untracked))
        show {
            AnimeTrackInfoDialogHome(
                trackItems = items,
                dateFormat = dates,
                onStatusClick = {},
                onEpisodeClick = {},
                onScoreClick = {},
                onStartDateEdit = {},
                onEndDateEdit = {},
                onNewSearch = {},
                onOpenInBrowser = {},
                onRemoved = {},
                onCopyLink = {},
                onTogglePrivate = {},
            )
        }

        compose.onAllNodesWithText(Invented.titles[0])[0].assertIsDisplayed()
        snapshot("entries/tracking-anime")
    }
}
