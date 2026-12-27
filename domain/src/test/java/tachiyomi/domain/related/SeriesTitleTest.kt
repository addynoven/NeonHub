package tachiyomi.domain.related

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SeriesTitleTest {

    @Test
    fun `entries of one series match`() {
        listOf(
            "Yuragi-sou no Yuuna-san" to "Yuragi-sou no Yuuna-san OVA",
            "Heaven's Lost Property: Forte" to "Heaven's Lost Property",
            "To LOVE-Ru Darkness 2nd OVA" to "To LOVE-Ru",
            "Overlord III" to "Overlord II",
        ).map { (a, b) -> SeriesTitle.isSameSeries(a, b) } shouldBe List(4) { true }
    }

    @Test
    fun `other shows do not match`() {
        listOf("Trinity Seven", "Negima!", "Heaven's Lost Property: Forte", "Val x Love", "")
            .map { SeriesTitle.isSameSeries("Yuragi-sou no Yuuna-san", it) } shouldBe List(5) { false }
    }
}
