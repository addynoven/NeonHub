package exh.favorites

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.util.asJsoup
import exh.gallery.EhFavoritesFolder
import exh.gallery.EhGalleryParser
import exh.gallery.EhPageException
import okhttp3.CacheControl
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.jsoup.nodes.Document

/** All of an account's favourites: the folder names and every gallery in them. */
data class AccountFavorites(val folders: List<String>, val entries: List<EhFavorite>)

/** The favourites pages of one site. [headers] carry the login, so they are never logged or sent elsewhere. */
class EhFavoritesApi(
    private val client: OkHttpClient,
    private val baseUrl: String,
    private val headers: Headers,
) {
    /**
     * Every page, or an exception: a logged out, unreadable or incomplete list is never returned, since a
     * missing gallery would look like one that was removed.
     */
    suspend fun fetchAll(throttle: suspend () -> Unit): AccountFavorites {
        var url = "$baseUrl/favorites.php"
        var folders: List<EhFavoritesFolder>? = null
        val entries = mutableListOf<EhFavorite>()
        val visited = mutableSetOf<String>()

        while (visited.add(url)) {
            throttle()
            val page = EhGalleryParser.parseFavorites(get(url))
            if (folders == null) folders = page.folders
            entries += page.entries
            val next = page.next ?: break
            if (next.toHttpUrl().host != baseUrl.toHttpUrl().host) throw EhPageException("Unexpected next page")
            url = next
        }

        val names = folders!!
        val distinct = entries.distinctBy { it.id }
        val expected = names.sumOf { it.count }
        if (distinct.size < expected) {
            throw EhPageException("Only ${distinct.size} of $expected favourites were listed")
        }
        return AccountFavorites(names.map { it.name }, distinct)
    }

    /** Adds a gallery to a folder, or moves it there. The note written on the site is kept. */
    suspend fun put(id: GalleryId, folder: Int) {
        val url = "$baseUrl/gallerypopups.php?gid=${id.gid}&t=${id.token}&act=addfav"
        val note = get(url).selectFirst("textarea[name=favnote]")
            ?: throw EhPageException("The favourite form was not shown")
        val body = FormBody.Builder()
            .add("favcat", folder.toString())
            .add("favnote", note.wholeText())
            .add("apply", "Apply Changes")
            .add("update", "1")
            .build()
        client.newCall(POST(url, headers, body)).awaitSuccess().close()
    }

    suspend fun remove(ids: List<GalleryId>) {
        val body = FormBody.Builder()
            .add("ddact", "delete")
            .add("apply", "Apply")
        ids.forEach { body.add("modifygids[]", it.gid) }
        client.newCall(POST("$baseUrl/favorites.php", headers, body.build())).awaitSuccess().close()
    }

    private suspend fun get(url: String): Document =
        client.newCall(GET(url, headers, CacheControl.FORCE_NETWORK)).awaitSuccess().asJsoup()
}
