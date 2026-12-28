package mihon.feature.migration.config

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MigrationSourceSectionsTest {

    private val sources = listOf(1L to "Alpha", 2L to "Beta", 3L to "Gamma")

    private fun sections(included: List<Long>, query: String) =
        migrationSourceSections(sources, included, query, id = { it.first }, name = { it.second })

    @Test
    fun `selected sources follow the migration order`() {
        val (selected, available) = sections(listOf(3L, 1L), "")

        selected.map { it.first } shouldBe listOf(3L, 1L)
        available.map { it.first } shouldBe listOf(2L)
    }

    @Test
    fun `search matches any name or id`() {
        val (selected, available) = sections(listOf(1L), "alp, 3")

        selected.map { it.first } shouldBe listOf(1L)
        available.map { it.first } shouldBe listOf(3L)
    }

    @Test
    fun `only selected sources can be reordered`() {
        moveMigrationSource(listOf(1L, 2L, 3L), fromId = 3L, toId = 1L) shouldBe listOf(3L, 1L, 2L)
        moveMigrationSource(listOf(1L, 2L), fromId = 3L, toId = 1L) shouldBe listOf(1L, 2L)
    }
}
