package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BackupRotationTest {

    @Test
    fun `the oldest go first, whatever the name starts with`() {
        val names = listOf(
            "neon_manga_2026-12-20_10-00.tachibk",
            "neon_manga_2026-12-22_10-00.tachibk",
            "neon_manga_2026-12-24_10-00.tachibk",
            "ikki_2026-12-31_10-00.tachibk",
            "ikki_2027-01-02_10-00.tachibk",
        )
        assertEquals(setOf(names[0], names[1]), BackupCreator.outdatedBackups(names))
    }

    @Test
    fun `other files are never touched and few backups all stay`() {
        val mine = listOf("my backup.tachibk", "neon_manga_2026-12-20_10-00.tachibk", "ikki_2026-12-31_10-00.tachibk")
        assertEquals(emptySet<String>(), BackupCreator.outdatedBackups(mine))
    }
}
