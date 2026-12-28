package exh.gallery

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class EhPreviewColumnsTest {
    @Test
    fun `fits whole previews and never none`() {
        previewColumns(widthDp = 380, previewWidthDp = 96) shouldBe 3
        previewColumns(widthDp = 50, previewWidthDp = 96) shouldBe 1
    }
}
