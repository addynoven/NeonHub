package exh

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import data.Chapter
import data.History
import data.Manga
import tachiyomi.data.Database
import tachiyomi.data.DateColumnAdapter
import tachiyomi.data.MangaUpdateStrategyColumnAdapter
import tachiyomi.data.MemoColumnAdapter
import tachiyomi.data.StringListColumnAdapter
import tachiyomi.data.handlers.manga.AndroidMangaDatabaseHandler

/** The real schema in memory, with the few rows the E-Hentai tools work on. */
class TestMangaDatabase private constructor(val driver: JdbcSqliteDriver, val db: Database) {
    val handler = AndroidMangaDatabaseHandler(db = db, driver = driver)

    suspend fun execute(sql: String) {
        driver.execute(null, sql, 0).await()
    }

    /** One value of one row per result, as text. */
    fun strings(sql: String): List<String?> = driver.executeQuery(
        null,
        sql,
        { cursor ->
            val rows = mutableListOf<String?>()
            while (cursor.next().value) rows += cursor.getString(0)
            QueryResult.Value(rows)
        },
        0,
    ).value

    suspend fun addGallery(id: Long, gid: String, favorite: Boolean, title: String = "Gallery $gid") {
        execute(
            """
            INSERT INTO manga(
                id, source_id, remote_url, remote_title, remote_status, remote_update_strategy, remote_memo,
                user_favorite_at, user_notes, user_reader_flags, user_chapter_flags, state_chapter_fetch_interval,
                state_cover_last_modified, state_initialized
            )
            VALUES (
                $id, 6907, '/g/$gid/000000000$gid/', '$title', 2, 0, x'7b7d',
                ${if (favorite) "1000" else "NULL"}, '', 0, 0, 0, 0, 1
            )
            """,
        )
    }

    suspend fun addChapter(id: Long, mangaId: Long, read: Boolean = false, bookmark: Boolean = false, page: Int = 0) {
        execute(
            """
            INSERT INTO chapter(
                id, manga_id, remote_url, remote_name, remote_chapter_number, remote_date_upload, remote_order,
                remote_memo, user_read, user_bookmark, user_last_page_read, state_date_fetch
            )
            VALUES (
                $id, $mangaId, '/c/$id', 'Gallery', 1, 0, 0, x'7b7d',
                ${if (read) 1 else 0}, ${if (bookmark) 1 else 0}, $page, 0
            )
            """,
        )
    }

    suspend fun categories(): List<String> =
        db.categoryQueries.getCategories { _, name, _, _, _, _ -> name }.awaitAsList().filter { it.isNotEmpty() }

    companion object {
        suspend fun create(): TestMangaDatabase {
            val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
            Database.Schema.create(driver).await()
            val db = Database(
                driver = driver,
                historyAdapter = History.Adapter(read_atAdapter = DateColumnAdapter),
                mangaAdapter = Manga.Adapter(
                    remote_genreAdapter = StringListColumnAdapter,
                    remote_update_strategyAdapter = MangaUpdateStrategyColumnAdapter,
                    remote_memoAdapter = MemoColumnAdapter,
                ),
                chapterAdapter = Chapter.Adapter(remote_memoAdapter = MemoColumnAdapter),
            )
            return TestMangaDatabase(driver, db).also { it.execute("PRAGMA foreign_keys = ON") }
        }
    }
}
