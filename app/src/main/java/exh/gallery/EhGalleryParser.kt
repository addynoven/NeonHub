package exh.gallery

import exh.favorites.EhFavorite
import exh.favorites.GalleryId
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** One thumbnail: a whole image, or a [width] x [height] slice of a sprite sheet starting at [offsetX]. */
data class EhPreview(val url: String, val offsetX: Int, val width: Int, val height: Int)

data class EhGalleryInfo(
    val title: String,
    val japaneseTitle: String,
    val category: String,
    val uploader: String,
    val rating: String,
    /** Rows of the gallery's own table, such as Posted, Language, File Size, Length and Favorited. */
    val details: List<Pair<String, String>>,
    val tags: List<Pair<String, List<String>>>,
    val previews: List<EhPreview>,
    val previewPages: Int,
)

/** A page that is not what was asked for: logged out, an error page or a changed layout. */
class EhPageException(message: String) : Exception(message)

data class EhFavoritesFolder(val name: String, val count: Int)

data class EhFavoritesPage(val folders: List<EhFavoritesFolder>, val entries: List<EhFavorite>, val next: String?)

/** What the update checker needs of a gallery page. */
data class EhGalleryVersion(
    /** The newest version of this gallery, `null` when this is it. */
    val newerUrl: String?,
    val pages: Int?,
    /** The "Posted" date as written, `yyyy-MM-dd HH:mm` in UTC. */
    val posted: String?,
)

object EhGalleryParser {
    private val GALLERY_LINK = Regex("""(?:https?://)?(e-hentai|exhentai)\.org/g/(\d+)/([0-9a-f]{10})""")
    private val SPRITE = Regex(
        """width:\s*(\d+)px;\s*height:\s*(\d+)px;[^"]*?url\(([^)]+)\)\s*(?:(-?\d+)(?:px)?)?""",
    )

    /** Gallery links found in pasted text, as (is ExHentai, source url), without duplicates. */
    fun parseLinks(text: String): List<Pair<Boolean, String>> {
        return GALLERY_LINK.findAll(text)
            .map { (it.groupValues[1] == "exhentai") to "/g/${it.groupValues[2]}/${it.groupValues[3]}/" }
            .distinctBy { it.second }
            .toList()
    }

    /** The colour of a favourite's mark, by folder number. */
    private val FOLDER_COLORS = listOf("000", "f00", "fa0", "dd0", "080", "9f4", "4bf", "00f", "508", "e8e")
    private val BORDER_COLOR = Regex("""border-color:\s*#([0-9a-fA-F]{3})\b""")

    /** One page of favorites.php. Throws rather than skip anything it cannot read. */
    fun parseFavorites(document: Document): EhFavoritesPage {
        val folders = document.select("div.fp:not(.fps)").map { folder ->
            val count = folder.children().firstOrNull()?.text()?.replace(",", "")?.trim()?.toIntOrNull()
            val name = folder.children().lastOrNull()?.text()?.trim().orEmpty()
            if (count == null || name.isEmpty()) throw EhPageException("Unreadable favourites folder")
            EhFavoritesFolder(name, count)
        }
        // Only a logged in favourites page lists the ten folders
        if (folders.size != FOLDER_COLORS.size) throw EhPageException("Not logged in to the favourites page")

        val rows: List<Element> = if (document.selectFirst("table.itg") != null) {
            document.select("table.itg > tbody > tr")
                .toList()
                .filter { it.selectFirst("> th") == null && it.selectFirst(".itd") == null }
        } else {
            document.select(".itg .gl1t")
        }
        if (rows.isEmpty() && !document.text().contains("No hits found")) {
            throw EhPageException("No favourites list on the page")
        }
        val entries = rows.map { row ->
            val link = row.selectFirst("a[href*=/g/]") ?: throw EhPageException("Favourite without a gallery link")
            val id = GalleryId.fromUrl(link.attr("href")) ?: throw EhPageException("Unreadable gallery link")
            val title = row.selectFirst(".glink")?.text()?.trim().orEmpty()
            val color = BORDER_COLOR.find(row.selectFirst("[id=posted_${id.gid}]")?.attr("style").orEmpty())
            val folder = FOLDER_COLORS.indexOf(color?.groupValues?.get(1)?.lowercase())
            if (title.isEmpty() || folder < 0) throw EhPageException("Unreadable favourite")
            EhFavorite(id, title, folder)
        }
        val next = document.selectFirst("a#dnext")?.let { it.absUrl("href").ifBlank { it.attr("href") } }
        return EhFavoritesPage(folders, entries, next?.ifBlank { null })
    }

    fun parseVersion(document: Document): EhGalleryVersion {
        if (document.selectFirst("#gn") == null || document.selectFirst("#gdd") == null) {
            throw EhPageException("Not a gallery page")
        }
        fun detail(name: String) = document.select("#gdd tr")
            .firstOrNull { it.selectFirst("td.gdt1")?.text()?.trim()?.startsWith(name, ignoreCase = true) == true }
            ?.selectFirst("td.gdt2")?.text()?.trim()
        // Newer versions are listed oldest first
        val newer = document.select("#gnd a").lastOrNull()?.attr("href")
        return EhGalleryVersion(
            newerUrl = newer?.let { GalleryId.fromUrl(it) ?: throw EhPageException("Unreadable version link") }?.url,
            pages = detail("Length")?.substringBefore(' ')?.toIntOrNull(),
            posted = detail("Posted"),
        )
    }

    fun parsePreviews(document: Document): List<EhPreview> {
        return document.select("#gdt a").mapNotNull { link ->
            val style = link.select("[style*=url(]").first()?.attr("style") ?: return@mapNotNull null
            val match = SPRITE.find(style) ?: return@mapNotNull null
            val (width, height, url, offset) = match.destructured
            EhPreview(
                url = url.trim('\'', '"'),
                offsetX = -(offset.toIntOrNull() ?: 0),
                width = width.toInt(),
                height = height.toInt(),
            )
        }
    }

    fun parsePreviewPageCount(document: Document): Int {
        return document.select("table.ptt td a").mapNotNull { it.text().trim().toIntOrNull() }.maxOrNull() ?: 1
    }

    fun parseInfo(document: Document): EhGalleryInfo {
        fun text(selector: String) = document.selectFirst(selector)?.text()?.trim().orEmpty()
        return EhGalleryInfo(
            title = text("#gn"),
            japaneseTitle = text("#gj"),
            category = text("#gdc"),
            uploader = text("#gdn a"),
            rating = text("#rating_label"),
            details = document.select("#gdd tr").mapNotNull { row ->
                val key = row.selectFirst("td.gdt1")?.text()?.trim()?.removeSuffix(":").orEmpty()
                val value = row.selectFirst("td.gdt2")?.text()?.trim().orEmpty()
                (key to value).takeIf { key.isNotEmpty() && value.isNotEmpty() }
            },
            tags = document.select("#taglist tr").mapNotNull { row ->
                val namespace = row.selectFirst("td.tc")?.text()?.trim()?.removeSuffix(":").orEmpty()
                val tags = row.select("td:nth-child(2) a").map { it.text().trim() }.filter { it.isNotEmpty() }
                (namespace to tags).takeIf { tags.isNotEmpty() }
            },
            previews = parsePreviews(document),
            previewPages = parsePreviewPageCount(document),
        )
    }
}
