package exh.eh

import exh.TestMangaDatabase
import exh.favorites.EhFavoritesStore
import exh.favorites.GalleryId
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class EhGalleryMoverTest {
    private val old = GalleryId("1", "0000000001")
    private val new = GalleryId("2", "0000000002")

    private suspend fun database(): TestMangaDatabase {
        val database = TestMangaDatabase.create()
        database.addGallery(1, "1", favorite = true)
        database.addGallery(2, "2", favorite = false)
        database.addChapter(11, mangaId = 1, read = true, bookmark = true, page = 19)
        database.addChapter(22, mangaId = 2)
        database.execute("INSERT INTO category(id, name, `order`, flags) VALUES (5, 'Kept', 1, 0)")
        database.execute("INSERT INTO manga_category(manga_id, category_id) VALUES (1, 5)")
        database.execute("INSERT INTO history(manga_id, chapter_id, read_at, read_duration) VALUES (1, 11, 500, 60)")
        database.execute(
            "INSERT INTO manga_track(manga_id, tracker_id, remote_id, remote_url, title, last_chapter_read, " +
                "total_chapters, status, score, start_date, finish_date) VALUES (1, 3, 9, 'u', 't', 1, 1, 1, 8, 0, 0)",
        )
        database.execute("UPDATE manga SET user_notes = 'mine', user_reader_flags = 4 WHERE id = 1")
        return database
    }

    private fun TestMangaDatabase.state() = listOf(
        "SELECT id || ':' || coalesce(user_favorite_at, '-') || ':' || user_notes || ':' || user_reader_flags " +
            "FROM manga ORDER BY id",
        "SELECT manga_id || ':' || user_read || user_bookmark || ':' || user_last_page_read FROM chapter ORDER BY id",
        "SELECT manga_id || ':' || category_id FROM manga_category",
        "SELECT manga_id || ':' || chapter_id || ':' || read_at || ':' || read_duration FROM history",
        "SELECT manga_id || ':' || tracker_id || ':' || score FROM manga_track",
        "SELECT gid || '>' || other_gid FROM eh_favorites_alternatives",
    ).map { strings(it) }

    @Test
    fun `everything moves to the newer version`() = runBlocking<Unit> {
        val database = database()

        EhGalleryMover(database.handler).move(1, 2, old, new, carryRead = false, now = 0)

        database.state() shouldBe listOf(
            listOf("1:-:mine:4", "2:1000:mine:4"),
            // Unread, as it has new pages, but opened where the old one was left
            listOf("1:11:19", "2:01:19"),
            listOf("2:5"),
            listOf("2:22:500:60"),
            listOf("2:3:8.0"),
            listOf("1>2"),
        )
        EhFavoritesStore(database.handler).aliases() shouldBe mapOf(old to new)
    }

    @Test
    fun `a failure half way leaves the old entry as it was`() = runBlocking<Unit> {
        val database = database()
        val before = database.state()
        // Fails at the last step, after everything else has been moved
        database.execute(
            "CREATE TRIGGER fail_removal BEFORE UPDATE OF user_favorite_at ON manga WHEN new.user_favorite_at IS NULL " +
                "AND old.id = 1 BEGIN SELECT RAISE(ABORT, 'boom'); END",
        )

        shouldThrow<Exception> {
            EhGalleryMover(database.handler).move(1, 2, old, new, carryRead = true, now = 0)
        }

        database.state() shouldBe before
    }

    @Test
    fun `a newer version without a chapter is refused`() = runBlocking<Unit> {
        val database = database()
        database.execute("DELETE FROM chapter WHERE id = 22")
        val before = database.state()

        shouldThrow<IllegalStateException> {
            EhGalleryMover(database.handler).move(1, 2, old, new, carryRead = true, now = 0)
        }

        database.state() shouldBe before
    }
}
