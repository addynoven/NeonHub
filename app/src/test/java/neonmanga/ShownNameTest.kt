package neonmanga

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** The app is shown as iKKi. The old name stays only where it says so, and in names already on people's phones. */
class ShownNameTest {

    private val root = File("..")
    private val oldName = Regex("neon[ \\u00a0]hub", RegexOption.IGNORE_CASE)

    /** The sentence about the old name, and the folder name that keeps saved files in sight. */
    private val allowed = setOf("whats_new_rename_title", "kept_folder_name")

    private val modules = root.listFiles()!!.filter { it.isDirectory && File(it, "src").isDirectory } +
        root.resolve("core").listFiles()!!.filter { File(it, "src").isDirectory }

    private fun files(vararg extensions: String) = modules.asSequence()
        .flatMap { File(it, "src").walkTopDown() }
        .filter { it.extension in extensions }
        .filterNot { file -> file.invariantSeparatorsPath.split("/src/")[1].startsWith("test") }

    @Test
    fun `no resource text says the old name`() {
        val text = Regex(
            """<(string|plurals|string-array)\s+name="([^"]+)"[^>]*?>(.*?)</\1>""",
            RegexOption.DOT_MATCHES_ALL,
        )
        val resources = files("xml").toList()
        assertTrue(resources.any { it.name == "strings.xml" })
        val found = resources.flatMap { file ->
            text.findAll(file.readText())
                .filter { oldName.containsMatchIn(it.groupValues[3]) && it.groupValues[2] !in allowed }
                .map { "${file.path}: ${it.groupValues[2]}" }
                .toList()
        }
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun `no text written in code says the old name`() {
        val literal = Regex("\"(?:[^\"\\\\\n]|\\\\.)*\"")
        val found = files("kt", "java").flatMap { file ->
            file.readLines()
                .filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("//") }
                .flatMap { line -> literal.findAll(line).map { it.value } }
                .filter { oldName.containsMatchIn(it) }
                .map { "${file.path}: $it" }
        }.toList()
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun `the app name is iKKi`() {
        val base = root.resolve("i18n/src/commonMain/moko-resources/base/strings.xml").readText()
        assertTrue("""<string name="app_name" translatable="false">iKKi</string>""" in base)
    }

    @Test
    fun `folders on phones keep the old name`() {
        assertTrue(
            """>Neon Hub</string>""" in File("src/main/res/values/kept_names.xml").readText(),
        )
        val dev = File("src/debug/res/values/dev_look.xml").readText()
        assertTrue("""<string name="kept_folder_name" translatable="false">Neon Hub Dev</string>""" in dev)
    }
}
