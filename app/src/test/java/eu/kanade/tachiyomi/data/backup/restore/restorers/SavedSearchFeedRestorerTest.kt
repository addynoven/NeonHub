package eu.kanade.tachiyomi.data.backup.restore.restorers

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import eu.kanade.tachiyomi.data.backup.create.creators.SavedSearchFeedBackupCreator
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.data.handlers.anime.AndroidAnimeDatabaseHandler
import tachiyomi.mi.data.AnimeDatabase

class SavedSearchFeedRestorerTest {

    private val animeId = 10L
    private val mangaId = 20L
    private val novelId = LnReaderNovelSource.sourceIdFor("a-novel-plugin")

    private val search = BackupSavedSearch("Finished", "query", "[]", mangaId)
    private val feeds = listOf(
        BackupFeed(source = novelId),
        BackupFeed(source = animeId),
        BackupFeed(source = mangaId, savedSearch = search),
        // A row on the manga source's own page
        BackupFeed(source = mangaId, global = false, savedSearch = search),
    )

    private suspend fun database(): AndroidAnimeDatabaseHandler {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AnimeDatabase.Schema.create(driver).await()
        // Only the two feed tables are used, which have no column adapters of their own
        val database = AnimeDatabase(
            driver = driver,
            animehistoryAdapter = mockk(),
            animesAdapter = mockk(),
            episodesAdapter = mockk(),
        )
        return AndroidAnimeDatabaseHandler(db = database, driver = driver)
    }

    @Test
    fun `feeds of every kind come back in order and survive another backup`() = runBlocking<Unit> {
        val handler = database()

        SavedSearchFeedRestorer(handler)(listOf(search), feeds)

        val creator = SavedSearchFeedBackupCreator(handler)
        creator.feeds() shouldBe feeds
        creator.savedSearches() shouldBe listOf(search)
    }

    @Test
    fun `restoring keeps the feeds already there and adds none twice`() = runBlocking<Unit> {
        val handler = database()
        val restorer = SavedSearchFeedRestorer(handler)
        val existing = BackupFeed(source = 99)
        restorer(emptyList(), listOf(existing))

        restorer(listOf(search), feeds)
        restorer(listOf(search), feeds)

        SavedSearchFeedBackupCreator(handler).feeds() shouldBe listOf(existing) + feeds
    }
}
