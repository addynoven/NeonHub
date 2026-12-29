package eu.kanade.domain.track.auto

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AutoTrackStartTest {

    private val start = AutoTrackStart()

    @Test
    fun `manga starts at the third different page, once`() {
        start.page(1, 10, 0, 20) shouldBe false
        start.page(1, 10, 1, 20) shouldBe false
        start.page(1, 10, 1, 20) shouldBe false
        start.page(1, 10, 2, 20) shouldBe true
        start.page(1, 10, 3, 20) shouldBe false
    }

    @Test
    fun `pages of different chapters do not add up`() {
        start.page(1, 10, 0, 20) shouldBe false
        start.page(1, 11, 0, 20) shouldBe false
        start.page(1, 12, 0, 20) shouldBe false
    }

    @Test
    fun `a chapter shorter than three pages needs its last page`() {
        start.page(1, 10, 0, 2) shouldBe false
        start.page(1, 10, 1, 2) shouldBe true
    }

    @Test
    fun `a novel starts at a tenth of a chapter, never just by opening it`() {
        start.paragraph(1, 0, 5) shouldBe false
        start.paragraph(1, 8, 100) shouldBe false
        start.paragraph(1, 9, 100) shouldBe true
        start.paragraph(1, 20, 100) shouldBe false
    }

    @Test
    fun `anime starts after two minutes played, not counting the resumed position or seeks`() {
        (600..660).forEach { start.second(1, 10, it) shouldBe false }
        start.second(1, 10, 1200) shouldBe false
        (1201..1259).forEach { start.second(1, 10, it) shouldBe false }
        start.second(1, 10, 1260) shouldBe true
        start.second(1, 10, 1261) shouldBe false
    }

    @Test
    fun `another episode starts counting again`() {
        (0..100).forEach { start.second(1, 10, it) }
        (0..100).forEach { start.second(1, 11, it) shouldBe false }
    }
}
