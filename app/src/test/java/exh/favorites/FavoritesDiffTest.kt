package exh.favorites

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FavoritesDiffTest {
    private fun id(n: Int) = GalleryId("$n", "000000000$n")
    private fun remote(n: Int, folder: Int = 0) = EhFavorite(id(n), "g$n", folder)
    private fun local(n: Int, folder: Int? = 0) = LocalGallery(id(n), "g$n", folder)
    private val diff = FavoritesDiff()

    @Test
    fun `what is new on either side goes to the other`() {
        val plan = diff.plan(listOf(remote(1)), listOf(local(1), local(2)), listOf(remote(1), remote(3, 4)))

        plan shouldBe SyncPlan(addLocal = listOf(remote(3, 4)), addRemote = listOf(remote(2)))
    }

    @Test
    fun `what was removed on either side is removed from the other`() {
        val snapshot = listOf(remote(1), remote(2), remote(3))

        val plan = diff.plan(snapshot, listOf(local(1), local(3)), listOf(remote(1), remote(2)))

        plan shouldBe SyncPlan(removeLocal = listOf(id(3)), removeRemote = listOf(remote(2)))
    }

    @Test
    fun `an empty snapshot removes nothing`() {
        val plan = diff.plan(emptyList(), listOf(local(1)), listOf(remote(2)))

        plan.removeLocal shouldBe emptyList()
        plan.removeRemote shouldBe emptyList()
        plan.addLocal shouldBe listOf(remote(2))
        plan.addRemote shouldBe listOf(remote(1))
    }

    @Test
    fun `an empty library removes nothing from the account`() {
        val plan = diff.plan(listOf(remote(1), remote(2)), emptyList(), listOf(remote(1), remote(2)))

        plan shouldBe SyncPlan()
    }

    @Test
    fun `a moved folder is a move, not a removal`() {
        val snapshot = listOf(remote(1, 1), remote(2, 1))

        val plan = diff.plan(snapshot, listOf(local(1, 2), local(2, 1)), listOf(remote(1, 1), remote(2, 3)))

        plan shouldBe SyncPlan(moveLocal = listOf(remote(2, 3)), moveRemote = listOf(remote(1, 2)))
    }

    @Test
    fun `a move wins over a removal and the account wins between two moves`() {
        val snapshot = listOf(remote(1, 0), remote(2, 0), remote(3, 0))

        val plan = diff.plan(snapshot, listOf(local(2, 5), local(3, 5)), listOf(remote(1, 4), remote(3, 6)))

        plan shouldBe SyncPlan(
            addLocal = listOf(remote(1, 4)),
            moveLocal = listOf(remote(3, 6)),
            addRemote = listOf(remote(2, 5)),
        )
    }

    @Test
    fun `leaving every folder category removes nothing`() {
        val snapshot = listOf(remote(1), remote(2))

        val plan = diff.plan(snapshot, listOf(local(1, null), local(2, null)), listOf(remote(1)))

        plan shouldBe SyncPlan()
        diff.agreed(snapshot, listOf(local(1, null), local(2, null)), listOf(remote(1))) shouldBe listOf(remote(1))
    }

    @Test
    fun `a replaced gallery is not a removal of the old one`() {
        val updated = FavoritesDiff(mapOf(id(1) to id(2)))

        val plan = updated.plan(listOf(remote(1)), listOf(local(2)), listOf(remote(1)))

        plan shouldBe SyncPlan()
    }

    @Test
    fun `a change still waiting keeps the old state`() {
        val snapshot = listOf(remote(1, 0), remote(2, 0))
        val library = listOf(local(2, 7), local(3))
        val account = listOf(remote(1, 0), remote(2, 0))

        // Read-only: nothing on the account moved, so the next sync must still see all three changes
        val saved = diff.agreed(snapshot, library, account)

        saved.sortedBy { it.id.gid } shouldBe snapshot
        diff.plan(saved, library, account).remoteChanges shouldBe 3
    }
}
