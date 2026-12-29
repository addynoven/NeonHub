package eu.kanade.tachiyomi.data.library.details

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.data.Database
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.mi.data.AnimeDatabase

class DetailsRepairTest {

    private val installed = 7L
    private val uninstalled = 8L
    private val local = 0L

    private val mangaDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
    private val animeDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)

    private val mangaSources = mockk<MangaSourceManager> {
        coEvery { getCatalogueSources() } returns listOf(source(installed), source(local))
        coEvery { getOnlineSources() } returns emptyList()
    }
    private val animeSources = mockk<AnimeSourceManager> {
        every { isInitialized } returns MutableStateFlow(true)
        every { getAll() } returns listOf(animeSource(installed), animeSource(local))
    }

    private fun source(id: Long) = mockk<eu.kanade.tachiyomi.source.CatalogueSource> {
        every { this@mockk.id } returns
            id
    }

    private fun animeSource(id: Long) =
        mockk<eu.kanade.tachiyomi.animesource.AnimeSource> { every { this@mockk.id } returns id }

    // id to (source, in library, description, status)
    private val rows = mapOf(
        1L to Row(installed),
        2L to Row(installed, description = "A keeper of lanterns."),
        3L to Row(installed, status = 2),
        4L to Row(uninstalled),
        5L to Row(local),
        6L to Row(installed, favorite = false),
        7L to Row(installed, description = "", genre = ""),
        8L to Row(installed, genre = "Drama"),
        9L to Row(installed, author = "Mo"),
    )

    private data class Row(
        val source: Long,
        val favorite: Boolean = true,
        val description: String? = null,
        val genre: String? = null,
        val author: String? = null,
        val status: Int = 0,
    )

    private fun sql(value: String?) = value?.let { "'$it'" } ?: "NULL"

    /** Notes how many values each statement binds. */
    private class CountingDriver(private val driver: SqlDriver) : SqlDriver by driver {
        val bound = mutableListOf<Int>()

        override fun execute(
            identifier: Int?,
            sql: String,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<Long> {
            bound += parameters
            return driver.execute(identifier, sql, parameters, binders)
        }
    }

    private val countedManga = CountingDriver(mangaDriver)
    private val countedAnime = CountingDriver(animeDriver)

    private suspend fun repair(): DetailsRepair {
        Database.Schema.create(mangaDriver).await()
        AnimeDatabase.Schema.create(animeDriver).await()
        rows.forEach { (id, row) ->
            mangaDriver.execute(
                null,
                "INSERT INTO manga(id, source_id, remote_url, remote_title, remote_author, remote_description, " +
                    "remote_genre, remote_status, remote_update_strategy, remote_memo, user_favorite_at, " +
                    "user_notes, user_reader_flags, user_chapter_flags, state_chapter_fetch_interval, " +
                    "state_cover_last_modified, state_initialized) VALUES ($id, ${row.source}, '/$id', 'T$id', " +
                    "${sql(row.author)}, ${sql(row.description)}, ${sql(row.genre)}, ${row.status}, 0, X'7B7D', " +
                    "${if (row.favorite) 1 else "NULL"}, '', 0, 0, 0, 0, 1)",
                0,
            )
            animeDriver.execute(
                null,
                "INSERT INTO animes(_id, source, url, title, author, description, genre, status, favorite, " +
                    "initialized, viewer, episode_flags, cover_last_modified, date_added, season_flags, " +
                    "season_number, season_source_order, background_last_modified) VALUES ($id, ${row.source}, " +
                    "'/$id', 'T$id', ${sql(row.author)}, ${sql(row.description)}, ${sql(row.genre)}, ${row.status}, " +
                    "${if (row.favorite) 1 else 0}, 1, 0, 0, 0, 0, 0, 0, 0, 0)",
                0,
            )
        }
        return DetailsRepair(
            Database(
                driver = countedManga,
                mangaAdapter = mockk(relaxed = true),
                historyAdapter = mockk(),
                chapterAdapter = mockk(),
            ),
            AnimeDatabase(
                driver = countedAnime,
                animehistoryAdapter = mockk(),
                animesAdapter = mockk(relaxed = true),
                episodesAdapter = mockk(),
            ),
            mangaSources,
            animeSources,
        )
    }

    private fun SqlDriver.longs(query: String): List<Long> = executeQuery(
        null,
        query,
        { cursor ->
            val result = mutableListOf<Long>()
            while (cursor.next().value) result += cursor.getLong(0)!!
            QueryResult.Value(result)
        },
        0,
    ).value

    @Test
    fun `only library titles of installed sources with nothing to show are marked as missing details`() =
        runBlocking<Unit> {
            repair().await()

            mangaDriver.longs("SELECT id FROM manga WHERE state_initialized = 0 ORDER BY id") shouldBe listOf(1L, 7L)
            animeDriver.longs("SELECT _id FROM animes WHERE initialized = 0 ORDER BY _id") shouldBe listOf(1L, 7L)
        }

    @Test
    fun `no version or favorite date moves`() = runBlocking<Unit> {
        repair().await()

        animeDriver.longs("SELECT version FROM animes WHERE version != 0") shouldBe emptyList()
        animeDriver.longs("SELECT _id FROM animes WHERE favorite_modified_at IS NOT NULL") shouldBe emptyList()
    }

    @Test
    fun `more sources than one statement can take are sent in parts`() = runBlocking<Unit> {
        // The installed source comes last, so it is only reached if every part is sent
        val ids = (100L..1300L).toList() + installed
        coEvery { mangaSources.getCatalogueSources() } returns ids.map { source(it) }
        every { animeSources.getAll() } returns ids.map { animeSource(it) }

        repair().await()

        mangaDriver.longs("SELECT id FROM manga WHERE state_initialized = 0 ORDER BY id") shouldBe listOf(1L, 7L)
        animeDriver.longs("SELECT _id FROM animes WHERE initialized = 0 ORDER BY _id") shouldBe listOf(1L, 7L)
        (countedManga.bound + countedAnime.bound).max() shouldBe 500
    }
}
