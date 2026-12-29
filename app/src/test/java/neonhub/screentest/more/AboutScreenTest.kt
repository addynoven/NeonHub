package neonhub.screentest.more

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.more.settings.screen.about.AboutScreen
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.i18n.MR

/** No picture: the page shows the version and the build date, which change with every build. */
class AboutScreenTest : ScreenTest() {

    @Test
    fun `about shows the app and its version`() {
        show { AboutScreen() }

        compose.onNodeWithContentDescription(string(MR.strings.app_name)).assertIsDisplayed()
        compose.onNodeWithText(string(MR.strings.version)).assertIsDisplayed()
        compose.onNodeWithText("Animetail", substring = true, ignoreCase = true).assertDoesNotExist()
    }
}
