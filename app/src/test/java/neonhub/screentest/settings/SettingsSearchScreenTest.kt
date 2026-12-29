package neonhub.screentest.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsPowerUserScreen
import eu.kanade.presentation.more.settings.screen.SettingsSearchScreen
import io.kotest.matchers.shouldBe
import io.mockk.verify
import neonhub.screentest.ScreenTest
import neonhub.screentest.library.WithViewModels
import org.junit.After
import org.junit.Before
import org.junit.Test
import tachiyomi.i18n.tail.TLMR

class SettingsSearchScreenTest : ScreenTest() {

    @Before
    fun fakes() = app.stubSettings()

    @After
    fun forgetHighlight() {
        SearchableSettings.highlightKey = null
    }

    private fun showSearch() = show { WithViewModels { SettingsSearchScreen() } }

    private fun field() = compose.onNode(hasSetTextAction())

    private fun waitForResult(title: String) = compose.waitUntil(TIMEOUT_MILLIS) {
        compose.onAllNodes(hasText(title)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `settings search`() {
        showSearch()
        val title = string(TLMR.strings.pref_power_collapsible_categories)

        field().performTextInput("collapsible")
        // Drops the focus, so no cursor blinks in the picture
        field().performImeAction()
        waitForResult(title)

        compose.onNodeWithText(title).assertIsDisplayed()
        snapshot("settings/search")
    }

    @Test
    fun `the field keeps every typed letter`() {
        showSearch()

        for (letter in "collapsible") field().performTextInput(letter.toString())

        field().assertTextContains("collapsible")
    }

    @Test
    fun `a result opens its page`() {
        showSearch()
        val title = string(TLMR.strings.pref_power_collapsible_categories)
        field().performTextInput("collapsible")
        waitForResult(title)

        compose.onNodeWithText(title).performClick()

        verify { navigator.replace(SettingsPowerUserScreen) }
        SearchableSettings.highlightKey shouldBe title
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
