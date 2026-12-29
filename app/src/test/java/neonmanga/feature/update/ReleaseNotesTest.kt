package neonmanga.feature.update

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReleaseNotesTest {

    // The layout of the published notes of v1.0.0-custom
    private val notes = """
        |Anime, manga and novels in one app.
        |
        |## New
        |- **Home page (off by default):** a banner with the last thing you opened.
        |
        |## Good to know
        |- Update over your current version.
        |
        |$WHICH_FILE
        |
        |**Checksums (SHA-256)**
        |```
        |7b399dc8  app-arm64-v8a-release.apk
        |7c8e9467  app-universal-release.apk
        |```
        |
        |$CHANGELOG
    """.trimMargin()

    private val shown = """
        |Anime, manga and novels in one app.
        |
        |## New
        |- **Home page (off by default):** a banner with the last thing you opened.
        |
        |## Good to know
        |- Update over your current version.
        |
        |$CHANGELOG
    """.trimMargin()

    @Test
    fun `which file and the checksums are left out`() {
        assertEquals(shown, releaseNotesForDisplay(notes))
    }

    @Test
    fun `notes from GitHub with Windows line ends are trimmed too`() {
        assertEquals(shown.crlf(), releaseNotesForDisplay(notes.crlf()))
    }

    @Test
    fun `a short release keeps its fixes`() {
        // The layout of v0.23.1.1-custom
        val short = """
            |## What is fixed
            |
            |- **Crash when opening a manga or anime page** ("Whoops!" screen).
            |
            |$WHICH_FILE
            |
            |**Checksums (SHA-256)**
            |```
            |59a6cc3a  app-arm64-v8a-release.apk
            |```
        """.trimMargin()

        assertEquals(
            "## What is fixed\n\n- **Crash when opening a manga or anime page** (\"Whoops!\" screen).\n\n",
            releaseNotesForDisplay(short),
        )
    }

    @Test
    fun `notes without these parts come through unchanged`() {
        val plain = "## New\r\n- A thing\n\n```\ncode\n```\n\nChecksums are fine here.  \n"
        assertEquals(plain, releaseNotesForDisplay(plain))
    }

    @Test
    fun `an unclosed code block does not swallow the rest`() {
        val unclosed = "**Checksums (SHA-256)**\n```\n7b399dc8  app.apk\n\n$CHANGELOG\n"
        assertEquals(unclosed, releaseNotesForDisplay(unclosed))
    }

    private fun String.crlf() = replace("\n", "\r\n")

    private companion object {
        const val WHICH_FILE =
            "**Which file?** Most phones: `app-arm64-v8a-release.apk`. If unsure: `app-universal-release.apk`."
        const val CHANGELOG = "**Full changelog:** https://github.com/addynoven/NeonHub/compare/a...b"
    }
}
