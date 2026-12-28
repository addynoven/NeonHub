package eu.kanade.presentation.browse

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RedundantExtensionsTest {

    @Test
    fun `only extensions with a built-in replacement are redundant`() {
        isRedundantExtension("eu.kanade.tachiyomi.extension.all.ehentai") shouldBe true
        isRedundantExtension("eu.kanade.tachiyomi.extension.all.mangadex") shouldBe false
    }
}
