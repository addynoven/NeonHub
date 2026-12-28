package exh.gallery

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BatchLinkParserTest {
    private fun parse(text: String) = BatchLinkParser.parse(text, visitedOnExhentai = false)

    private fun mangaUrl(link: String) = (parse(link).single() as BatchLink.Web).mangaUrl

    @Test
    fun `reads many links, each gallery once`() {
        val links = parse(
            """
            https://e-hentai.org/g/123/0123456789/  exhentai.org/g/456/abcdef0123

            https://e-hentai.org/g/123/0123456789/?p=1
            """.trimIndent(),
        )

        links.map { (it as BatchLink.Gallery).url } shouldBe listOf("/g/123/0123456789/", "/g/456/abcdef0123/")
        links.map { (it as BatchLink.Gallery).exhentai } shouldBe listOf(false, true)
    }

    @Test
    fun `reports a line without a link`() {
        parse("not a link\nnhentai.net/g/5/") shouldBe listOf(
            BatchLink.Invalid("not a link"),
            BatchLink.Web("nhentai.net/g/5/", "nhentai.net", "/g/5/"),
        )
    }

    @Test
    fun `reads an ehvisited export for the chosen site`() {
        val links = BatchLinkParser.parse("123.0123456789:456.abcdef0123:", visitedOnExhentai = true)

        links.map { (it as BatchLink.Gallery).url } shouldBe listOf("/g/123/0123456789/", "/g/456/abcdef0123/")
        links.all { (it as BatchLink.Gallery).exhentai } shouldBe true
    }

    @Test
    fun `maps the links of the other sites`() {
        mangaUrl("https://mangadex.org/title/a-b-c/some-name") shouldBe "/manga/a-b-c"
        mangaUrl("https://pururin.me/gallery/7/name") shouldBe "/gallery/7/name"
        mangaUrl("https://www.8muses.com/comics/album/A/B") shouldBe "/comics/album/A/B"
        mangaUrl("https://comics.8muses.com/comics/picture/A/B/1") shouldBe "/comics/album/A/B"
    }

    @Test
    fun `leaves other links to sources that resolve them`() {
        mangaUrl("https://mangadex.org/chapter/a-b-c") shouldBe null
        mangaUrl("https://example.org/title/1") shouldBe null
    }
}
