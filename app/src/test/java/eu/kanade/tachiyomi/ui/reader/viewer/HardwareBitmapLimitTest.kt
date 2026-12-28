package eu.kanade.tachiyomi.ui.reader.viewer

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class HardwareBitmapLimitTest {

    @Test
    fun `no limit keeps hardware bitmaps for any size`() {
        fitsHardwareBitmapLimit(800, 30000, 0) shouldBe true
    }

    @Test
    fun `the longer side decides`() {
        fitsHardwareBitmapLimit(800, 4096, 4096) shouldBe true
        fitsHardwareBitmapLimit(800, 4097, 4096) shouldBe false
        fitsHardwareBitmapLimit(4097, 800, 4096) shouldBe false
    }
}
