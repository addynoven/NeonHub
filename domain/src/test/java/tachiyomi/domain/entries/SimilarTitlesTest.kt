package tachiyomi.domain.entries

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SimilarTitlesTest {

    private fun find(title: String, vararg entries: String) = SimilarTitles.find(title, entries.toList()) { it }

    @Test
    fun `titles containing each other are similar`() {
        find("Naruto", "naruto", "Naruto Shippuden", "Naru", "Bleach") shouldBe
            listOf("naruto", "Naruto Shippuden", "Naru")
    }

    @Test
    fun `short titles only match exactly`() {
        find("Ao", "ao", "Ao Haru Ride") shouldBe listOf("ao")
    }
}
