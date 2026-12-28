package neonhub.screentest.settings

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import eu.kanade.presentation.more.settings.screen.SettingsAppearanceScreen
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkObject
import neonhub.screentest.ScreenTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import kotlin.time.Clock
import kotlin.time.Instant

class AppearanceSettingsScreenTest : ScreenTest() {

    // The page previews the date formats with today's date
    @Before
    fun fixToday() {
        mockkObject(Clock.System)
        every { Clock.System.now() } returns Instant.parse("2026-03-14T15:09:00Z")
    }

    @After
    fun freeToday() = unmockkObject(Clock.System)

    // The adult switch is only listed while Home is on
    @Before
    fun homeOn() = app.uiPreferences.showHomeTab.set(true)

    @Test
    fun `appearance settings`() {
        show { SettingsAppearanceScreen.Content() }

        compose.onNodeWithText(string(MR.strings.pref_category_theme)).assertExists()
        snapshot("settings/appearance")

        compose.onAllNodes(hasScrollAction())[0]
            .performScrollToNode(hasText(string(TLMR.strings.pref_home_show_adult)))
        snapshot("settings/appearance-home")
    }

    @Test
    fun `the adult titles switch is stored`() {
        show { SettingsAppearanceScreen.Content() }
        val label = string(TLMR.strings.pref_home_show_adult)
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(label))

        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()

        app.uiPreferences.showHomeAdult.get() shouldBe true
    }
}
