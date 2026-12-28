package exh.source

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SourceBlacklistTest {
    private val eh = "eu.kanade.tachiyomi.extension.all.ehentai"

    @Test
    fun `hides the doubled extension only with the blacklist and a built-in source on`() {
        isBlacklistedExtension(eh, blacklistOn = true, builtInOn = true) shouldBe true
        isBlacklistedExtension(eh, blacklistOn = false, builtInOn = true) shouldBe false
        isBlacklistedExtension(eh, blacklistOn = true, builtInOn = false) shouldBe false
    }

    @Test
    fun `keeps every other extension`() {
        isBlacklistedExtension("some.other.extension", blacklistOn = true, builtInOn = true) shouldBe false
    }
}
