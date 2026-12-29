package neonmanga.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class PicturesFolderTest {

    @TempDir
    lateinit var dir: File

    private val roots get() = listOf(File(dir, "Pictures"), File(dir, "Documents"))

    private fun name() = folderName(roots, old = "Old Name", new = "New Name")

    @Test
    fun `someone new gets the new name`() {
        assertEquals("New Name", name())
    }

    @Test
    fun `an old folder in either place goes on being used`() {
        File(dir, "Documents/Old Name").mkdirs()
        assertEquals("Old Name", name())
    }
}
