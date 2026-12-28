package eu.kanade.tachiyomi.ui.category.biometric

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.hours

class TimeRangeTest {

    private fun range(start: Int, end: Int) = TimeRange(start.hours, end.hours)

    @Test
    fun `a range over midnight holds both sides of it`() {
        val night = range(22, 6)
        (23.hours in night) shouldBe true
        (0.hours in night) shouldBe true
        (6.hours in night) shouldBe true
        (12.hours in night) shouldBe false
        (12.hours in range(9, 17)) shouldBe true
        (18.hours in range(9, 17)) shouldBe false
    }

    @Test
    fun `overlapping ranges conflict, also when one holds the other or wraps`() {
        range(9, 17).conflictsWith(range(10, 11)) shouldBe true
        range(10, 11).conflictsWith(range(9, 17)) shouldBe true
        range(22, 6).conflictsWith(range(1, 2)) shouldBe true
        range(22, 6).conflictsWith(range(23, 1)) shouldBe true
        range(22, 6).conflictsWith(range(7, 21)) shouldBe false
    }
}
