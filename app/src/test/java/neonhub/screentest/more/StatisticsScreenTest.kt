package neonhub.screentest.more

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.more.stats.AnimeStatsScreenContent
import eu.kanade.presentation.more.stats.MangaStatsScreenContent
import eu.kanade.presentation.more.stats.StatsScreenState
import eu.kanade.presentation.more.stats.data.StatsData
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.i18n.MR

class StatisticsScreenTest : ScreenTest() {

    private val duration = 37 * 60 * 60 * 1000L
    private val trackers = StatsData.Trackers(trackedTitleCount = 9, meanScore = 7.6, trackerCount = 2)

    @Test
    fun `manga statistics`() {
        show {
            MangaStatsScreenContent(
                state = StatsScreenState.SuccessManga(
                    overview = StatsData.MangaOverview(42, 11, duration),
                    titles = StatsData.MangaTitles(17, 23, 2),
                    chapters = StatsData.Chapters(1_240, 610, 85),
                    trackers = trackers,
                ),
                paddingValues = PaddingValues(),
            )
        }

        compose.onNodeWithText(string(MR.strings.label_overview_section)).assertIsDisplayed()
        snapshot("more/statistics-manga")
    }

    @Test
    fun `anime statistics`() {
        show {
            AnimeStatsScreenContent(
                state = StatsScreenState.SuccessAnime(
                    overview = StatsData.AnimeOverview(28, 7, duration),
                    titles = StatsData.AnimeTitles(12, 19, 1),
                    episodes = StatsData.Episodes(540, 260, 31),
                    trackers = trackers,
                ),
                paddingValues = PaddingValues(),
            )
        }

        compose.onNodeWithText(string(MR.strings.label_overview_section)).assertIsDisplayed()
        snapshot("more/statistics-anime")
    }
}
