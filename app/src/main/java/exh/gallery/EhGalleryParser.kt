package exh.gallery

import org.jsoup.nodes.Document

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
