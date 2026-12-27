package eu.kanade.tachiyomi.source.novel

import org.jsoup.Jsoup
import org.jsoup.nodes.Entities
import org.jsoup.parser.Parser
import java.net.URI

/** The text handling behind [LocalNovelSource], kept apart so it can be tested without a device. */
object LocalBookText {

    private val BLANK_LINE = Regex("\\n\\s*\\n")

    /** Plain text as paragraphs: split on blank lines, or on every line when the file has none. */
    fun txtToHtml(text: String): String {
        val clean = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n').trim()
        val blocks = if (BLANK_LINE.containsMatchIn(clean)) clean.split(BLANK_LINE) else clean.split('\n')
        return blocks
            .map { block -> block.lines().joinToString(" ") { it.trim() }.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("") { "<p>${Entities.escape(it)}</p>" }
    }

    /** The paths of the text documents of an EPUB in reading order, from its package document [opf]. */
    fun spinePaths(opf: String, opfPath: String): List<String> {
        val doc = Jsoup.parse(opf, "", Parser.xmlParser())
        val pages = doc.select("manifest > item")
            .filter { it.attr("media-type") == "application/xhtml+xml" }
            .associate { it.attr("id") to it.attr("href") }
        val base = URI(null, null, "/$opfPath", null)
        return doc.select("spine > itemref")
            .mapNotNull { pages[it.attr("idref")] }
            .map { base.resolve(it.replace(" ", "%20")).path.removePrefix("/") }
    }

    /** The heading of an EPUB document, or `null` when it has no text to read (a cover, say). */
    fun documentTitle(html: String, fallback: String): String? {
        val doc = Jsoup.parse(html)
        if (doc.body().text().isBlank()) return null
        return doc.selectFirst("h1, h2, h3")?.text()?.takeIf { it.isNotBlank() } ?: fallback
    }
}
