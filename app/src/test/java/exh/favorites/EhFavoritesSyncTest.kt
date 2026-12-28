package exh.favorites

import exh.TestMangaDatabase
import exh.gallery.EhPageException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test

/** A stand-in for the site: no test here ever reaches a real account. */
private class FakeSite(val favorites: MutableMap<String, Int>) {
    val writes = mutableListOf<String>()
    var loggedOut = false

    /** Status of the second page of the list, or 0 to list everything on one page. */
    var secondPageStatus = 0

    /** Answers 200 to a write without doing it. */
    var ignoreWrites = false

    val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            val url = request.url
            val body = request.body as? FormBody
            val form = body?.let { b -> (0 until b.size).map { b.name(it) to b.value(it) } }.orEmpty()
            var code = 200
            val html = when {
                url.encodedPath == "/gallerypopups.php" && request.method == "GET" ->
                    "<form><textarea name=\"favnote\">my note</textarea></form>"
                url.encodedPath == "/gallerypopups.php" -> {
                    val gid = url.queryParameter("gid")!!
                    writes += "put $gid ${form.toMap()["favcat"]} ${form.toMap()["favnote"]}"
                    if (!ignoreWrites) favorites[gid] = form.toMap()["favcat"]!!.toInt()
                    "ok"
                }
                request.method == "POST" -> {
                    val gids = form.filter { it.first == "modifygids[]" }.map { it.second }
                    writes += "remove ${gids.joinToString()}"
                    if (!ignoreWrites) gids.forEach(favorites::remove)
                    "ok"
                }
                url.queryParameter("next") != null -> {
                    code = secondPageStatus
                    page(favorites.entries.drop(1), next = false)
                }
                else -> if (secondPageStatus == 0) {
                    page(favorites.entries.toList(), next = false)
                } else {
                    page(favorites.entries.take(1), next = true)
                }
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("")
                .body(html.toResponseBody())
                .build()
        }
        .build()

    private fun page(entries: List<Map.Entry<String, Int>>, next: Boolean): String {
        if (loggedOut) return "<p>This page requires you to log on.</p>"
        val colors = listOf("000", "f00", "fa0", "dd0", "080", "9f4", "4bf", "00f", "508", "e8e")
        val folders = (0..9).joinToString("") { folder ->
            val count = favorites.values.count { it == folder }
            "<div class=\"fp\"><div>$count</div><div></div><div>Folder $folder</div></div>"
        }
        val rows = entries.joinToString("") { (gid, folder) ->
            "<tr><td><div id=\"posted_$gid\" style=\"border-color:#${colors[folder]}\">date</div>" +
                "<a href=\"https://e-hentai.org/g/$gid/000000000$gid/\"><div class=\"glink\">g$gid</div></a></td></tr>"
        }
        val list = if (entries.isEmpty()) "<p>No hits found</p>" else "<table class=\"itg\">$rows</table>"
        val link = if (next) "<a id=\"dnext\" href=\"https://e-hentai.org/favorites.php?next=1\">&gt;</a>" else ""
        return "$folders$list$link"
    }
}

class EhFavoritesSyncTest {

    private class Setup(val database: TestMangaDatabase, val site: FakeSite) {
        val store = EhFavoritesStore(database.handler)
        private var nextId = 100L

        suspend fun sync(upload: Boolean) = EhFavoritesSync(
            api = EhFavoritesApi(site.client, "https://e-hentai.org", Headers.headersOf()),
            store = store,
            addGallery = { favorite ->
                val id = nextId++
                database.addGallery(id, favorite.id.gid, favorite = true)
                id
            },
            throttle = {},
        ).run(upload = upload, lenient = false)

        fun library() = database.strings("SELECT remote_title FROM manga WHERE user_favorite_at IS NOT NULL ORDER BY id")

        suspend fun unfavorite(gid: String) =
            database.execute("UPDATE manga SET user_favorite_at = NULL WHERE remote_url LIKE '/g/$gid/%'")
    }

    private suspend fun setup(vararg favorites: Pair<String, Int>) =
        Setup(TestMangaDatabase.create(), FakeSite(linkedMapOf(*favorites)))

    @Test
    fun `read-only sync adds to the library and writes nothing`() = runBlocking<Unit> {
        val setup = setup("1" to 0, "2" to 3)

        setup.sync(upload = false).addedToLibrary shouldBe 2
        setup.database.categories() shouldBe listOf("Folder 0", "Folder 3")

        setup.unfavorite("1")
        setup.sync(upload = false).notUploaded shouldBe 1
        // Seen again next time, and not turned into a removal here
        setup.sync(upload = false).notUploaded shouldBe 1
        setup.site.writes shouldBe emptyList()
        setup.library() shouldBe listOf("Gallery 2")
    }

    @Test
    fun `removals and moves are uploaded and notes kept`() = runBlocking<Unit> {
        val setup = setup("1" to 0, "2" to 0, "3" to 1)
        setup.sync(upload = true)

        setup.unfavorite("1")
        // Gallery 2 moves from the Folder 0 category to the Folder 1 one
        setup.database.execute(
            "UPDATE manga_category SET category_id = (SELECT id FROM category WHERE name = 'Folder 1') " +
                "WHERE manga_id = (SELECT id FROM manga WHERE remote_url LIKE '/g/2/%')",
        )
        val result = setup.sync(upload = true)

        setup.site.writes shouldBe listOf("remove 1", "put 2 1 my note")
        result.uploaded shouldBe 2
        result.errors shouldBe emptyList()
        setup.store.snapshot().map { it.id.gid to it.folder }.sortedBy { it.first } shouldBe listOf("2" to 1, "3" to 1)
    }

    @Test
    fun `a failed or partial fetch changes nothing`() = runBlocking<Unit> {
        val setup = setup("1" to 0, "2" to 0)
        setup.sync(upload = true)
        val saved = setup.store.snapshot()

        setup.site.secondPageStatus = 503
        shouldThrow<Exception> { setup.sync(upload = true) }

        setup.site.secondPageStatus = 0
        setup.site.loggedOut = true
        shouldThrow<EhPageException> { setup.sync(upload = true) }

        setup.store.snapshot() shouldBe saved
        setup.library() shouldBe listOf("Gallery 1", "Gallery 2")
        setup.site.writes shouldBe emptyList()
    }

    @Test
    fun `a reset forgets removals instead of repeating them`() = runBlocking<Unit> {
        val setup = setup("1" to 0, "2" to 0)
        setup.sync(upload = true)

        // As after restoring a backup
        setup.unfavorite("1")
        setup.store.reset()
        setup.database.execute("DELETE FROM manga WHERE remote_url LIKE '/g/1/%'")
        setup.sync(upload = true)

        setup.site.writes shouldBe emptyList()
        setup.library() shouldBe listOf("Gallery 2", "Gallery 1")
    }

    @Test
    fun `a write the site ignored is reported and tried again`() = runBlocking<Unit> {
        val setup = setup("1" to 0, "2" to 0)
        setup.sync(upload = true)
        setup.unfavorite("1")

        setup.site.ignoreWrites = true
        setup.sync(upload = true).errors shouldBe listOf("g1")

        setup.site.ignoreWrites = false
        setup.sync(upload = true).uploaded shouldBe 1
        setup.site.favorites.keys shouldBe setOf("2")
    }
}
