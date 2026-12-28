package eu.kanade.presentation.entries.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SuggestionsPlacementTest {

    @Test
    fun `expanded suggestions are a row whatever the overflow setting says`() {
        SuggestionsPlacement.of(expanded = true, inOverflow = false) shouldBe SuggestionsPlacement.ROW
        SuggestionsPlacement.of(expanded = true, inOverflow = true) shouldBe SuggestionsPlacement.ROW
    }

    @Test
    fun `collapsed suggestions are a button or an overflow item`() {
        SuggestionsPlacement.of(expanded = false, inOverflow = false) shouldBe SuggestionsPlacement.BUTTON
        SuggestionsPlacement.of(expanded = false, inOverflow = true) shouldBe SuggestionsPlacement.OVERFLOW
    }
}
