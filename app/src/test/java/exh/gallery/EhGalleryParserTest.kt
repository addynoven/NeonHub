package exh.gallery

import io.kotest.matchers.shouldBe
import org.jsoup.Jsoup
import org.junit.jupiter.api.Test

class EhGalleryParserTest {
    @Test
    fun `finds gallery links once each`() {
        val text = """
            https://e-hentai.org/g/123/0123456789/ junk
            exhentai.org/g/456/abcdef0123?p=2
            https://e-hentai.org/g/123/0123456789/
            https://example.org/g/789/0123456789/
        """.trimIndent()

        EhGalleryParser.parseLinks(text) shouldBe listOf(
            false to "/g/123/0123456789/",
            true to "/g/456/abcdef0123/",
        )
    }

    @Test
    fun `reads sprite and whole previews`() {
        val html = """
            <div id="gdt">
              <a href="/s/a"><div style="width:100px;height:142px;background:transparent url(https://t/a.webp) -200px 0 no-repeat"></div></a>
              <a href="/s/b"><div><div style="width:200px;height:283px;background:transparent url(https://t/b.webp) 0 0 no-repeat"></div></div></a>
            </div>
        """.trimIndent()

        EhGalleryParser.parsePreviews(Jsoup.parse(html)) shouldBe listOf(
            EhPreview("https://t/a.webp", 200, 100, 142),
            EhPreview("https://t/b.webp", 0, 200, 283),
        )
    }

    @Test
    fun `reads gallery info`() {
        val html = """
            <h1 id="gn">Title</h1><div id="gdc">Manga</div><div id="gdn"><a>someone</a></div>
            <div id="gdd"><table><tr><td class="gdt1">Length:</td><td class="gdt2">20 pages</td></tr></table></div>
            <div id="taglist"><table><tr><td class="tc">artist:</td><td><div><a>abc</a></div></td></tr></table></div>
            <table class="ptt"><tr><td><a>1</a></td><td><a>3</a></td><td><a>&gt;</a></td></tr></table>
        """.trimIndent()

        val info = EhGalleryParser.parseInfo(Jsoup.parse(html))

        info.title shouldBe "Title"
        info.uploader shouldBe "someone"
        info.details shouldBe listOf("Length" to "20 pages")
        info.tags shouldBe listOf("artist" to listOf("abc"))
        info.previewPages shouldBe 3
    }
}
