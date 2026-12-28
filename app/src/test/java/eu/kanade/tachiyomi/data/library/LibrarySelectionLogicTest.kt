package eu.kanade.tachiyomi.data.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LibrarySelectionLogicTest {

    private fun plan(selected: List<Long>, merges: Map<Long, List<Long>> = emptyMap()) =
        LibrarySelectionLogic.planMerge(selected) { merges[it].orEmpty() }

    @Test
    fun `the other entries are merged into the first selected one`() {
        plan(listOf(1, 2, 3)) shouldBe LibrarySelectionLogic.MergePlan(1, listOf(2, 3), emptyList())
    }

    @Test
    fun `one entry is nothing to merge`() {
        plan(listOf(1, 1)) shouldBe null
    }

    @Test
    fun `entries already merged into a selected one move along`() {
        plan(listOf(1, 2), mapOf(1L to listOf(4L), 2L to listOf(3L, 4L, 1L))) shouldBe
            LibrarySelectionLogic.MergePlan(1, listOf(2, 3), listOf(2L to 3L, 2L to 4L, 2L to 1L))
    }

    @Test
    fun `empty categories are hidden only while narrowed`() {
        val library = mapOf("a" to listOf(1), "b" to emptyList())

        LibrarySelectionLogic.visibleCategories(library, showEmpty = false, narrowed = false) shouldBe library
        LibrarySelectionLogic.visibleCategories(library, showEmpty = true, narrowed = true) shouldBe library
        LibrarySelectionLogic.visibleCategories(library, showEmpty = false, narrowed = true) shouldBe
            mapOf("a" to listOf(1))
    }

    @Test
    fun `categories stay when nothing matches at all`() {
        val library = mapOf("a" to emptyList<Int>())

        LibrarySelectionLogic.visibleCategories(library, showEmpty = false, narrowed = true) shouldBe library
    }

    @Test
    fun `selection ids survive the round trip to text`() {
        LibraryUpdateSelection.parse("3,1,,x") shouldBe setOf(1L, 3L)
    }
}
