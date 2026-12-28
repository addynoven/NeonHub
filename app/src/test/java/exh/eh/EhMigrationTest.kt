package exh.eh

import exh.TestMangaDatabase
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.data.Database

class EhMigrationTest {
    private val tables = listOf("eh_favorites", "eh_favorites_alternatives", "eh_favorites_folders", "eh_gallery")

    private fun TestMangaDatabase.definitions() = strings(
        "SELECT replace(replace(sql, ' ', ''), char(10), '') FROM sqlite_master " +
            "WHERE name LIKE 'eh\\_%' ESCAPE '\\' ORDER BY name",
    )

    @Test
    fun `migrating from the previous version adds the tables of a new install and keeps the data`() =
        runBlocking<Unit> {
            val database = TestMangaDatabase.create()
            val fresh = database.definitions()
            fresh.size shouldBe tables.size
            database.addGallery(1, "1", favorite = true)
            // Version 50 is this schema without the new tables
            tables.forEach { database.execute("DROP TABLE $it") }

            Database.Schema.migrate(database.driver, 50, 51).await()

            database.definitions() shouldBe fresh
            database.strings("SELECT remote_title FROM manga") shouldBe listOf("Gallery 1")
        }

    @Test
    fun `the new migration is the last one`() {
        Database.Schema.version shouldBe 51L
    }
}
