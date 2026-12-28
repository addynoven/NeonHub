package neonhub.screentest.settings

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import eu.kanade.presentation.more.settings.screen.SettingsPowerUserScreen
import io.kotest.matchers.shouldBe
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.i18n.tail.TLMR

class SettingsSwitchTest : ScreenTest() {

    @Test
    fun `a switch is stored`() {
        show { SettingsPowerUserScreen.Content() }
        val label = string(TLMR.strings.pref_power_collapsible_categories)

        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
        app.uiPreferences.collapsibleCategories.get() shouldBe true

        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
        app.uiPreferences.collapsibleCategories.get() shouldBe false
    }
}
