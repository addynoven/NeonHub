package eu.kanade.tachiyomi.data.backup.restore.restorers

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import eu.kanade.tachiyomi.data.backup.create.creators.HomeRowBackupCreator
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupHomeRow
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test
import tachiyomi.data.handlers.anime.AndroidAnimeDatabaseHandler
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.home.HomeRowType
import tachiyomi.mi.data.AnimeDatabase

class HomeRowRestorerTest {

    private val search = BackupSavedSearch("Comedy", "", """[{"state":1}]""", 7)
    private val rows = listOf(
        BackupHomeRow(type = "SEARCH", source = 7, savedSearch = search, position = 0),
        BackupHomeRow(type = "CONTINUE", position = 1),
        BackupHomeRow(type = "POPULAR", source = 8, position = 2),
        BackupHomeRow(type = "AUTHOR", source = 7, person = "Mo Mo", hidden = true, position = -1),
    )

    private suspend fun store(): HomeStore {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AnimeDatabase.Schema.create(driver).await()
        val database = AnimeDatabase(
            driver = driver,
            animehistoryAdapter = mockk(),
            animesAdapter = mockk(),
            episodesAdapter = mockk(),
        )
        return HomeStore(mockk(), AndroidAnimeDatabaseHandler(db = database, driver = driver))
    }

    @Test
    fun `rows and their order survive a backup and a restore`() = runBlocking<Unit> {
        val store = store()
        val encoded = ProtoBuf.encodeToByteArray(Backup.serializer(), Backup(backupHomeRows = rows))

        HomeRowRestorer(store)(ProtoBuf.decodeFromByteArray(Backup.serializer(), encoded).backupHomeRows)

        // The creator lists placed rows first, in their order
        HomeRowBackupCreator(store)() shouldBe rows
    }

    @Test
    fun `restoring changes no row already there and adds none twice`() = runBlocking<Unit> {
        val store = store()
        store.add(HomeRowType.POPULAR, 8)
        val restorer = HomeRowRestorer(store)

        restorer(rows)
        restorer(rows)

        val restored = HomeRowBackupCreator(store)()
        restored.map { it.type to it.position } shouldBe
            listOf("POPULAR" to 0L, "SEARCH" to 1L, "CONTINUE" to 2L, "AUTHOR" to -1L)
    }
}
