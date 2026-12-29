package tachiyomi.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import eu.kanade.tachiyomi.data.backup.create.creators.HomeRowBackupCreator
import eu.kanade.tachiyomi.data.backup.restore.restorers.HomeRowRestorer
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.data.handlers.anime.AndroidAnimeDatabaseHandler
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.home.BecauseLabel
import tachiyomi.domain.home.ForYouCard
import tachiyomi.domain.home.ForYouSaved
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowOrder
import tachiyomi.domain.home.HomeRowType
import tachiyomi.mi.data.AnimeDatabase

/** What "For you" keeps in the database. */
class ForYouStoreTest {

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)

    /** A new store on the same database, as after a restart. */
    private fun store(): HomeStore {
        val database = AnimeDatabase(
            driver = driver,
            animehistoryAdapter = mockk(),
            animesAdapter = mockk(),
            episodesAdapter = mockk(),
        )
        return HomeStore(mockk(), AndroidAnimeDatabaseHandler(db = database, driver = driver))
    }

    private val rows = listOf(
        ForYouSaved(
            "manga|author:1:ada vale",
            position = 0,
            preparedAt = 10,
            cards = listOf(
                ForYouCard("Lantern", false, "cover", 1, "/a", entryId = 3, genres = listOf("Sea", "Night")),
                ForYouCard("Elsewhere", true, null, adult = true, label = BecauseLabel.SEQUEL),
            ),
        ),
        ForYouSaved("manga|tag:1:sea", position = null, preparedAt = 20, retryAt = 30),
    )

    @Test
    fun `prepared rows are still there after a restart`() = runBlocking<Unit> {
        AnimeDatabase.Schema.create(driver).await()

        store().saveForYou(rows)

        store().forYouRows().sortedBy { it.preparedAt } shouldBe rows
    }

    @Test
    fun `a hidden row is backed up, restored and brought back`() = runBlocking<Unit> {
        AnimeDatabase.Schema.create(driver).await()
        val store = store()
        val key = "manga|author:1:ada vale"
        store.remove(HomeRowKeys.spec(HomeRowType.FOR_YOU, 1, person = key))

        val backup = HomeRowBackupCreator(store)()
        store.showHiddenForYou()
        store.rows().shouldBeEmpty()
        HomeRowRestorer(store)(backup)

        val restored = store.rows().single()
        restored.hidden shouldBe true
        restored.person shouldBe key
        // Never a row of the top part
        HomeRowOrder.order(emptyList(), store.rows()).shouldBeEmpty()
    }
}
