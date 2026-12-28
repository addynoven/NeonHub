package eu.kanade.tachiyomi.data.library

import android.content.Context
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class MergedSourceSettingsTest {

    @TempDir
    lateinit var dir: File

    @Test
    fun `both switches are on until toggled and toggling twice turns one on again`() {
        val context = mockk<Context> { every { filesDir } returns dir }
        fun flags() = MergedSourceSettings.flags(context, isManga = true, primaryId = 901, secondaryId = 902)

        flags() shouldBe 0
        MergedSourceSettings.toggle(context, true, 901, 902, MergedSourceSettings.NO_UPDATES)
        MergedSourceSettings.toggle(context, true, 901, 902, MergedSourceSettings.NO_DOWNLOADS)
        MergedSourceSettings.toggle(context, true, 901, 902, MergedSourceSettings.NO_UPDATES)
        flags() shouldBe MergedSourceSettings.NO_DOWNLOADS
    }
}
