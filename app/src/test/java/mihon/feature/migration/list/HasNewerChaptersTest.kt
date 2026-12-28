package mihon.feature.migration.list

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class HasNewerChaptersTest {

    @Test
    fun `only a match that goes further counts as an update`() {
        hasNewerChapters(current = 10.0, match = 11.0) shouldBe true
        hasNewerChapters(current = 10.0, match = 10.0) shouldBe false
        hasNewerChapters(current = 10.0, match = null) shouldBe false
        hasNewerChapters(current = null, match = 1.0) shouldBe true
    }
}
