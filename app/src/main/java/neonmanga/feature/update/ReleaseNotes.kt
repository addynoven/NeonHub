package neonmanga.feature.update

/*
 * The update page shows the GitHub release notes without what only a manual download needs. The notes
 * themselves are not changed.
 */

/** The "Which file?" paragraph: its first line and those that follow, up to a blank line or a new block. */
private val WhichFile = Regex(
    """^\*\*Which file\?\*\*.*(?:\r?\n(?!\s*$|```|#|\*\*).+)*(?:\r?\n\s*?$)*(?:\r?\n)?""",
    RegexOption.MULTILINE,
)

/** The checksums heading and the code block under it. A block that is never closed does not match. */
private val Checksums = Regex(
    """^(?:\*\*|#+ +)Checksums \(SHA-256\)(?:\*\*)?[ \t]*(?:\r?\n[ \t]*)*\r?\n""" +
        """```.*\r?\n(?:(?!```).*\r?\n)*```[ \t]*(?:\r?\n[ \t]*?$)*(?:\r?\n)?""",
    RegexOption.MULTILINE,
)

/** The app picks the file itself, so the page leaves out which file to take and the checksums. */
fun releaseNotesForDisplay(notes: String): String = notes.replace(WhichFile, "").replace(Checksums, "")
