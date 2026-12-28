package tachiyomi.data

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.SqlDriver
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.data.handlers.anime.AndroidAnimeDatabaseHandler
import tachiyomi.mi.data.AnimeDatabase

class AnimeLibraryNotifyTest {

    @Test
    fun `notifying a library change reaches everything the library query listens to`() {
        val listened = mutableListOf<String>()
        val notified = mutableListOf<String>()
        val driver = mockk<SqlDriver> {
            every { addListener(*anyVararg(), listener = any()) } answers {
                listened += firstArg<Array<String>>()
            }
            every { notifyListeners(*anyVararg()) } answers {
                notified += firstArg<Array<String>>()
            }
        }
        val database = AnimeDatabase(driver, mockk(), mockk(), mockk())

        database.animelibViewQueries.animelib().addListener(mockk<Query.Listener>())
        AndroidAnimeDatabaseHandler(database, driver).notifyLibraryChanged()

        listened.isEmpty() shouldBe false
        notified shouldContainAll listened
    }
}
