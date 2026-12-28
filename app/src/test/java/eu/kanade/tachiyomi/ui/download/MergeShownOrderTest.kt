package eu.kanade.tachiyomi.ui.download

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MergeShownOrderTest {

    @Test
    fun `reordering the shown items leaves the hidden ones in place`() {
        val merged = mergeShownOrder(listOf("n2", "n1"), listOf("m1", "n1", "m2", "n2")) { it.startsWith("n") }
        assertEquals(listOf("m1", "n2", "m2", "n1"), merged)
    }
}
