package tachiyomi.domain.library.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LewdCheckerTest {

    @Test
    fun `a lewd tag makes an entry lewd whatever its case`() {
        LewdChecker.isLewd("some source", listOf("Action", "Erotica")) shouldBe true
        LewdChecker.isLewd(null, listOf("NSFW")) shouldBe true
        LewdChecker.isLewd(null, listOf("18+")) shouldBe true
    }

    @Test
    fun `a source named after adult content makes its entries lewd`() {
        LewdChecker.isLewd("NHentai", emptyList()) shouldBe true
        LewdChecker.isLewd("Tsumino", null) shouldBe true
    }

    @Test
    fun `ordinary entries are not lewd`() {
        LewdChecker.isLewd("MangaDex", listOf("Action", "Romance")) shouldBe false
        LewdChecker.isLewd(null, null) shouldBe false
        LewdChecker.isLewd(null, listOf("Young Adult", "Adult Cast")) shouldBe false
    }
}
