package neonhub.screentest.entries

import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.tachiyomi.ui.entries.manga.EditMangaDialog
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The edit info dialog. Its fields are Android views, so it needs the app's kind of activity, and the dark picture
 * needs a dark phone and not only a dark Compose theme.
 */
class EditInfoScreenTest : ScreenTest(AppCompatActivity::class.java) {

    private fun picture(night: Boolean) {
        show {
            EditMangaDialog(manga = Invented.manga(), onDismissRequest = {}, onPositiveClick = { _, _, _, _, _, _ -> })
        }

        compose.onNodeWithText(app.getString(android.R.string.cancel)).assertIsDisplayed()
        snapshot("entries/edit-info", wholeScreen = true, nights = listOf(night))
    }

    @Test
    fun `edit info dialog`() = picture(night = false)

    @Test
    @Config(qualifiers = "+night")
    fun `edit info dialog in the dark`() = picture(night = true)
}
