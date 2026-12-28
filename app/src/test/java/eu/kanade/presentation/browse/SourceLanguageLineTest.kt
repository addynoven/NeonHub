package eu.kanade.presentation.browse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SourceLanguageLineTest {

    @Test
    fun `the flag of the language goes before its name`() {
        assertEquals("🇺🇸 English", languageWithFlag("en", "English"))
        assertEquals("🇯🇵 日本語", languageWithFlag("ja", "日本語"))
    }

    @Test
    fun `a language without a country gets the globe`() {
        assertEquals("🌎 Other", languageWithFlag("other", "Other"))
    }
}
