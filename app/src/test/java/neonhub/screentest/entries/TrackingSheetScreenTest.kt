package neonhub.screentest.entries

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import eu.kanade.presentation.track.anime.AnimeTrackInfoDialogHome
import eu.kanade.presentation.track.manga.MangaTrackInfoDialogHome
import eu.kanade.tachiyomi.ui.entries.anime.track.AnimeTrackItem
import eu.kanade.tachiyomi.ui.entries.manga.track.MangaTrackItem
import eu.kanade.test.DummyTracker
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The tracking sheet with one tracker that has the title and one that does not. */
class TrackingSheetScreenTest : ScreenTest() {

    private val tracked = DummyTracker(id = 2, name = "Example Tracker")
    private val untracked = DummyTracker(id = 3, name = "Other Tracker")
    private val dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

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
