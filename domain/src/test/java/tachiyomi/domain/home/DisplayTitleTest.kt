package tachiyomi.domain.home

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DisplayTitleTest {

    @Test
    fun `gallery tags are left out`() {
        DisplayTitle.of("(C92) [Paper Lantern (Mori Kei)] Tea After Rain [English]") shouldBe "Tea After Rain"
    }

    @Test
    fun `the last of two names is shown`() {
        DisplayTitle.of("[Mori Kei] Ame no Ato | Tea After Rain [English]") shouldBe "Tea After Rain"
        DisplayTitle.of("Ame no Ato ｜ Tea After Rain") shouldBe "Tea After Rain"
    }

    @Test
    fun `a slash is part of the name`() {
        DisplayTitle.of("Night / Day") shouldBe "Night / Day"
    }

    @Test
    fun `a title is never emptied`() {
        DisplayTitle.of("[Lantern]") shouldBe "Lantern"
        DisplayTitle.of("Lantern |") shouldBe "Lantern"
    }
}
