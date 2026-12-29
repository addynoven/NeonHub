package neonhub.screentest.monster

import android.net.ConnectivityManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import neonhub.screentest.ScreenTest
import neonmanga.feature.mascot.MonsterLoading
import neonmanga.feature.mascot.ProvideMonster
import neonmanga.feature.mascot.WhatsNewCard
import neonmanga.feature.mascot.whatsNewFor
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenKind
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.screens.LocalLoadingArt

/** The monster on empty and loading screens, and on the card after an update. */
class MonsterScreensTest : ScreenTest() {

    /** "Remove animations": the monster strikes its pose and stays there. */
    private fun holdStill() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private fun showStill(content: @Composable () -> Unit) {
        holdStill()
        show { ProvideMonster(content) }
    }

    private fun emptyScreen(name: String, kind: EmptyScreenKind) {
        showStill { EmptyScreen(MR.strings.no_results_found, kind = kind) }

        compose.onNodeWithText(string(MR.strings.no_results_found)).assertIsDisplayed()
        snapshot("monster/$name")
    }

    @Test
    fun `an empty list has the sleeping monster`() = emptyScreen("empty", EmptyScreenKind.Empty)

    @Test
    fun `a search without results has the monster looking`() = emptyScreen("no-results", EmptyScreenKind.NoResults)

    @Test
    fun `an error without a network says the phone is offline`() {
        shadowOf(app.getSystemService(ConnectivityManager::class.java)).setActiveNetworkInfo(null)
        showStill { EmptyScreen(MR.strings.unknown_error, kind = EmptyScreenKind.Error) }

        compose.onNodeWithText(string(MR.strings.exception_offline)).assertIsDisplayed()
        snapshot("monster/offline")
    }

    @Test
    fun `a long load has the monster turning pages`() {
        holdStill()
        // With animations off the app keeps the plain circle, so the monster's loader is handed over here
        show { CompositionLocalProvider(LocalLoadingArt provides { MonsterLoading() }) { LoadingScreen() } }
        compose.mainClock.advanceTimeBy(1_500)

        compose.onNodeWithText(string(MR.strings.loading)).assertIsDisplayed()
        snapshot("monster/loading")
    }

    @Test
    fun `the card after an update`() {
        // Animations stay on, or the monster is left off the card. The clock is moved by hand instead.
        compose.mainClock.autoAdvance = false
        show { WhatsNewCard(whatsNewFor(169)!!) {} }
        compose.mainClock.advanceTimeBy(3_000)

        compose.onNodeWithText(string(TLMR.strings.whats_new_got_it)).assertIsDisplayed()
        snapshot("monster/update-card")
    }
}
