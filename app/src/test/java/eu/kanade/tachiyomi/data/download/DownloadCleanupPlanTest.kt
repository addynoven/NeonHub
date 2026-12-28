package eu.kanade.tachiyomi.data.download

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

@Execution(ExecutionMode.CONCURRENT)
class DownloadCleanupPlanTest {

    private data class Node(val name: String, val children: List<Node> = emptyList())

    private val folders = listOf(
        Node("Kept", listOf(Node("ch1"), Node("ch2"), Node("gone"), Node(".nomedia"))),
        Node("Browsed", listOf(Node("ch1"))),
        Node("Unknown"),
    )
    private val read = CleanupItem(listOf("ch1"), removableAsRead = true)
    private val unread = CleanupItem(listOf("ch2"), removableAsRead = false)

    private fun plan(
        removeRead: Boolean = false,
        removeNotInLibrary: Boolean = false,
        items: List<CleanupItem> = listOf(read, unread),
    ) = planCleanup(
        titleFolders = folders,
        entries = listOf(
            CleanupEntry(listOf("kept"), inLibrary = true) { items },
            CleanupEntry(listOf("Browsed"), inLibrary = false) { listOf(read) },
        ),
        name = Node::name,
        children = Node::children,
        isDownload = { !it.name.startsWith(".") },
        removeRead = removeRead,
        removeNotInLibrary = removeNotInLibrary,
    ).map { it.name }

    @Test
    fun `only orphans go by default`() {
        plan() shouldBe listOf("gone", "Unknown")
    }

    @Test
    fun `read and not in library are opt-in`() {
        plan(removeRead = true) shouldBe listOf("ch1", "gone", "ch1", "Unknown")
        plan(removeNotInLibrary = true) shouldBe listOf("gone", "Browsed", "Unknown")
    }

    @Test
    fun `an entry without a chapter list is left untouched`() {
        plan(removeRead = true, items = emptyList()) shouldBe listOf("ch1", "Unknown")
    }
}
