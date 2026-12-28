// Follows the link handling of Komikku's Batch Add (exh/ui/batchadd, exh/GalleryAdder.kt, Apache License 2.0).
package exh.gallery

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** One link pasted into Batch Add. */
sealed interface BatchLink {
    /** What the user pasted, shown beside its result. */
    val text: String

    data class Gallery(val exhentai: Boolean, val url: String, override val text: String) : BatchLink

    /**
     * A link of another site. [mangaUrl] is the entry's url inside that site's extension, `null` when only a source
     * that resolves links itself can open it.
     */
    data class Web(override val text: String, val site: String, val mangaUrl: String?) : BatchLink

    data class Invalid(override val text: String) : BatchLink
}

object BatchLinkParser {
    /** An entry of the site's "ehvisited" export: `gid.token:`. */
    private val VISITED = Regex("""(\d+)\.([0-9a-f]{10}):""")
    private val WHITESPACE = Regex("""\s+""")

    /**
     * Reads pasted text: links separated by lines or spaces, each once. A line without any link is reported as
     * invalid. An "ehvisited" export is read as galleries of the site [visitedOnExhentai] names.
     */
    fun parse(text: String, visitedOnExhentai: Boolean): List<BatchLink> {
        if (VISITED.containsMatchIn(text)) {
            return VISITED.findAll(text)
                .map { BatchLink.Gallery(visitedOnExhentai, "/g/${it.groupValues[1]}/${it.groupValues[2]}/", it.value) }
                .distinctBy { it.url }
                .toList()
        }
        return text.lines()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .flatMap { line ->
                line.split(WHITESPACE).mapNotNull(::parseToken).ifEmpty { listOf(BatchLink.Invalid(line)) }
            }
            .distinctBy { if (it is BatchLink.Gallery) it.url else it.text }
    }

    private fun parseToken(token: String): BatchLink? {
        EhGalleryParser.parseLinks(token).firstOrNull()?.let { (exhentai, url) ->
            return BatchLink.Gallery(exhentai, url, token)
        }
        if ('.' !in token || '/' !in token) return null
        val url = (if ("://" in token) token else "https://$token").toHttpUrlOrNull() ?: return null
        val site = siteOf(url.host)
        return BatchLink.Web(token, site, mangaUrl(site, url.pathSegments.filter(String::isNotEmpty)))
    }

    /** The name a link and an extension's address are matched on. */
    fun siteOf(host: String): String {
        val name = host.removePrefix("www.")
        return when {
            name == "8muses.com" || name.endsWith(".8muses.com") -> "8muses.com"
            name.startsWith("pururin.") -> "pururin"
            else -> name
        }
    }

    /** The entry url of the sites Komikku's Batch Add opens besides E-Hentai. */
    private fun mangaUrl(site: String, path: List<String>): String? {
        val kind = path.getOrNull(0)?.lowercase() ?: return null
        val id = path.getOrNull(1) ?: return null
        return when (site) {
            "nhentai.net" -> "/g/$id/".takeIf { kind == "g" }
            "mangadex.org" -> "/manga/$id".takeIf { kind == "title" || kind == "manga" }
            "pururin" -> "/gallery/$id/${path.last()}".takeIf { kind == "gallery" && path.size > 2 }
            "8muses.com" -> eightMusesUrl(path)
            else -> null
        }
    }

    private fun eightMusesUrl(path: List<String>): String? {
        if (path[0] !in setOf("comics", "porn")) return null
        val album = when (path[1]) {
            "album" -> path.drop(2)

            // A picture belongs to the album above it
            "picture" -> path.drop(2).dropLast(1)

            else -> return null
        }
        return "/${path[0]}/album/${album.joinToString("/")}".takeIf { album.isNotEmpty() }
    }
}
