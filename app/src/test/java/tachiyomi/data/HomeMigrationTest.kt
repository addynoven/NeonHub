package tachiyomi.data

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.mi.data.AnimeDatabase

/** The migrations of the Home page must leave a database like a freshly created one. */
class HomeMigrationTest {

    private suspend fun driver(): SqlDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)

    private suspend fun SqlDriver.tables(names: List<String>): List<String> = executeQuery(
        identifier = null,
        sql = "SELECT sql FROM sqlite_master WHERE name IN (${names.joinToString { "'$it'" }}) ORDER BY name",
        // Read inside the mapper: the JDBC cursor is closed as soon as it returns
        mapper = { cursor ->
            QueryResult.Value(
                buildList {
                    while (cursor.next().value) add(cursor.getString(0)!!.replace(Regex("\\s+"), " "))
                },
            )
        },
        parameters = 0,
    ).await()

    private suspend fun check(
        schema: SqlSchema<QueryResult.AsyncValue<Unit>>,
        from: Long,
        names: List<String>,
    ) {
        val fresh = driver().also { schema.create(it).await() }
        val migrated = driver().also { schema.migrate(it, from, from + 1).await() }

        (schema.version > from) shouldBe true
        migrated.tables(names) shouldBe fresh.tables(names)
        migrated.tables(names).size shouldBe names.size
    }

    @Test
    fun `manga migration 50 adds the saved suggestions`() = runBlocking<Unit> {
        check(Database.Schema, 50, listOf("manga_source_suggestions"))
    }

    @Test
    fun `anime migration 152 adds the Home tables`() = runBlocking<Unit> {
        check(
            AnimeDatabase.Schema,
            152,
            listOf("home_row", "home_row_item", "home_row_fetch", "anime_source_suggestions"),
        )
    }

    @Test
    fun `anime migration 153 adds the For you tables`() = runBlocking<Unit> {
        check(AnimeDatabase.Schema, 153, listOf("home_for_you", "home_for_you_item"))
    }
}
