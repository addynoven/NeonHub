package neonhub.screentest.more

import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.presentation.more.MoreScreen
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import neonhub.screentest.ScreenTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import java.time.LocalTime

class MoreScreenTest : ScreenTest() {

    @Before
    fun holdStill() {
        // "Remove animations": the monster behind the logo and the sleeping one stand still
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After
    fun releaseTheClock() = unmockkStatic(LocalTime::class)

    private fun showMore(time: LocalTime) {
        mockkStatic(LocalTime::class)
        every { LocalTime.now() } returns time
        show {
            MoreScreen(
                downloadQueueStateProvider = { DownloadQueueState.Stopped },
                downloadedOnly = false,
                onDownloadedOnlyChange = {},
                incognitoMode = false,
                onIncognitoModeChange = {},
                showNavUpdates = false,
                showNavHistory = false,
                navStyle = NavStyle.entries.first(),
                showMovedTab = true,
                onClickAlt = {},
                onClickDownloads = {},
                onClickDownloadQueue = {},
                onClickCategories = {},
                onClickStats = {},
                onClickLibraryUpdateErrors = {},
                onClickStorage = {},
                onClickDataAndStorage = {},
                onClickBatchAdd = {},
                onClickSettings = {},
                onClickAbout = {},
            )
        }
    }

    @Test
    fun `more page`() {
        val noon = LocalTime.of(12, 0)
        showMore(noon)

        compose.onNodeWithText(string(MR.strings.label_downloaded_only)).assertIsDisplayed()
        compose.onNodeWithText(string(TLMR.strings.night_owl_line)).assertDoesNotExist()
        snapshot("more/page")
    }

    @Test
    fun `more page in the small hours`() {
        val night = LocalTime.of(3, 0)
        showMore(night)

        compose.onNodeWithText(string(TLMR.strings.night_owl_line)).assertIsDisplayed()
        snapshot("more/page-night-owl")
    }
}
