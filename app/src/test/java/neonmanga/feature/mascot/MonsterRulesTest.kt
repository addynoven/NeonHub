package neonmanga.feature.mascot

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class MonsterRulesTest {

    @Test
    fun `only an error with no network at all is the offline screen`() {
        assertTrue(showsOffline(isError = true, momentsOn = true, online = false))
        assertFalse(showsOffline(isError = true, momentsOn = true, online = true))
        assertFalse(showsOffline(isError = false, momentsOn = true, online = false))
        assertFalse(showsOffline(isError = true, momentsOn = false, online = false))
    }

    @Test
    fun `only the most important moment plays, once`() {
        val stage = MonsterStage()
        assertTrue(stage.offer(MonsterMoment.DownloadDone))
        assertFalse(stage.offer(MonsterMoment.DownloadDone))
        assertTrue(stage.offer(MonsterMoment.WhatsNew))
        assertFalse(stage.offer(MonsterMoment.DownloadDone))
        assertEquals(MonsterMoment.WhatsNew, stage.current)
        stage.finish(MonsterMoment.DownloadDone)
        assertEquals(MonsterMoment.WhatsNew, stage.current)
        stage.finish(MonsterMoment.WhatsNew)
        assertNull(stage.current)
    }

    @Test
    fun `the first pull is the favourite and the rare one never repeats`() {
        assertFalse(isRarePull(pullsBefore = 0, lastWasRare = false, roll = 0f))
        assertFalse(isRarePull(pullsBefore = 5, lastWasRare = true, roll = 0f))
        assertTrue(isRarePull(pullsBefore = 5, lastWasRare = false, roll = 0.1f))
        assertFalse(isRarePull(pullsBefore = 5, lastWasRare = false, roll = 0.5f))
    }

    @Test
    fun `about one pull in five is the rare one`() {
        val random = Random(7)
        var last = false
        var rare = 0
        repeat(PULLS) {
            last = isRarePull(it, last, random.nextFloat())
            if (last) rare++
        }
        assertEquals(0.2, rare.toDouble() / PULLS, 0.01)
    }

    @Test
    fun `pokes go through four reactions and start over after a quiet while`() {
        val pokes = PokeCycle()
        assertEquals(listOf(0, 1, 2, 3, 0), (0..4).map { pokes.next(10_000L + it * 500) })
        assertEquals(1, pokes.next(12_500))
        assertEquals(0, pokes.next(30_000))
    }

    @Test
    fun `whats new shows once after an update only`() {
        fun step(seen: Int, fresh: Boolean = false, plain: Boolean = true, text: Boolean = true) =
            whatsNewStep(seenVersion = seen, version = 5, freshInstall = fresh, plainStart = plain, hasText = text)

        assertEquals(WhatsNewStep.Show, step(seen = 4))
        // An update from before this card existed
        assertEquals(WhatsNewStep.Show, step(seen = 0))
        assertEquals(WhatsNewStep.Remember, step(seen = 0, fresh = true))
        assertEquals(WhatsNewStep.Nothing, step(seen = 5))
        assertEquals(WhatsNewStep.Nothing, step(seen = 4, plain = false))
        assertEquals(WhatsNewStep.Nothing, step(seen = 4, text = false))
    }

    @Test
    fun `the card waits for a main tab`() {
        assertTrue(whatsNewMayShow(waiting = true, onMainTab = true))
        // The update page, or any other screen, is in front
        assertFalse(whatsNewMayShow(waiting = true, onMainTab = false))
        assertFalse(whatsNewMayShow(waiting = false, onMainTab = true))
    }

    @Test
    fun `the update page waits for the card to be closed`() {
        assertFalse(updatePageMayOpen(MonsterMoment.WhatsNew))
        assertTrue(updatePageMayOpen(null))
        assertTrue(updatePageMayOpen(MonsterMoment.DownloadDone))
    }

    @Test
    fun `the card has text for 169 to 172 only, two or three lines`() {
        assertNull(whatsNewFor(168))
        assertNull(whatsNewFor(173))
        assertNotNull(whatsNewFor(169))
        assertTrue(whatsNewFor(170)!!.size in 2..3)
        assertTrue(whatsNewFor(171)!!.size in 2..3)
        assertTrue(whatsNewFor(172)!!.size in 2..3)
    }

    @Test
    fun `172 has its own card, also for whoever saw the one of 171`() {
        assertEquals(172, whatsNewCardOf(172))
    }

    @Test
    fun `171 has its own card, also for whoever saw the one of 169`() {
        assertEquals(171, whatsNewCardOf(171))
        assertEquals(
            WhatsNewStep.Show,
            whatsNewStep(
                seenVersion = 169,
                version = whatsNewCardOf(171),
                freshInstall = false,
                plainStart = true,
                hasText = whatsNewFor(171) != null,
            ),
        )
    }

    @Test
    fun `170 shows the card of 169 to whoever has not had it`() {
        fun step(seen: Int, fresh: Boolean = false) =
            whatsNewStep(seen, whatsNewCardOf(170), fresh, plainStart = true, hasText = whatsNewFor(170) != null)

        assertEquals(WhatsNewStep.Nothing, step(seen = 169))
        assertEquals(WhatsNewStep.Show, step(seen = 168))
        assertEquals(WhatsNewStep.Show, step(seen = 0))
        assertEquals(WhatsNewStep.Remember, step(seen = 0, fresh = true))
    }

    @Test
    fun `a queue cheers once when all of it downloaded`() {
        val cheer = DownloadCheer()
        assertFalse(cheer.update(emptyMap()))
        assertFalse(cheer.update(mapOf("a" to { true }, "b" to { true })))
        assertFalse(cheer.update(mapOf("b" to { true })))
        assertTrue(cheer.update(emptyMap()))
        assertFalse(cheer.update(emptyMap()))
    }

    @Test
    fun `a cancelled download spoils the cheer for that batch only`() {
        val cheer = DownloadCheer()
        cheer.update(mapOf("a" to { true }, "b" to { false }))
        assertFalse(cheer.update(emptyMap()))
        cheer.update(mapOf("c" to { true }))
        assertTrue(cheer.update(emptyMap()))
    }

    @Test
    fun `the paw pulls up only what arrived and just leaves when it cannot tell or it failed`() {
        assertEquals(PawEnd.Arrived, pawEnd(before = 10, after = 11, failed = false))
        assertEquals(PawEnd.Empty, pawEnd(before = 10, after = 10, failed = false))
        assertEquals(PawEnd.Neutral, pawEnd(before = null, after = null, failed = false))
        assertEquals(PawEnd.Neutral, pawEnd(before = 10, after = 10, failed = true))
    }

    @Test
    fun `nothing shows in the reader or the player`() {
        listOf(
            "eu.kanade.tachiyomi.ui.reader.ReaderActivity",
            "eu.kanade.tachiyomi.ui.reader.NovelReaderActivity",
            "eu.kanade.tachiyomi.ui.player.PlayerActivity",
        ).forEach { assertFalse(monsterAllowedIn(it), it) }
        assertTrue(monsterAllowedIn("eu.kanade.tachiyomi.ui.main.MainActivity"))
    }

    @Test
    fun `a load shows the monster only after a second and where it fits`() {
        assertFalse(loaderShowsMonster(elapsedMs = 0, widthDp = 400f, heightDp = 700f))
        assertFalse(loaderShowsMonster(elapsedMs = 999, widthDp = 400f, heightDp = 700f))
        assertTrue(loaderShowsMonster(elapsedMs = 1_000, widthDp = 400f, heightDp = 700f))
        assertFalse(loaderShowsMonster(elapsedMs = 1_000, widthDp = 400f, heightDp = 64f))
    }

    @Test
    fun `a search found nothing only when every source answered with nothing`() {
        assertTrue(searchFoundNothing(listOf(0, 0)))
        assertFalse(searchFoundNothing(emptyList()))
        // Still searching, or failed
        assertFalse(searchFoundNothing(listOf(0, null)))
        assertFalse(searchFoundNothing(listOf(0, 3)))
    }

    @Test
    fun `the paw hands over to the circle after three seconds`() {
        assertEquals(3f, PAW_HANDOVER_SECONDS)
        val scene = PawScene()
        scene.items = 4
        scene.pull(300f)
        assertTrue(scene.release())
        scene.refreshingChanged(true)
        scene.play(seconds = 2.9f)
        assertFalse(scene.handedOver)
        scene.play(seconds = 0.2f)
        assertTrue(scene.handedOver)
        scene.play(seconds = 2f)
        assertFalse(scene.visible)
    }

    @Test
    fun `the paw is gone soon after refreshing ends`() {
        val scene = PawScene()
        scene.pull(300f)
        assertTrue(scene.release())
        scene.refreshingChanged(true)
        scene.play(seconds = 1f)
        scene.refreshingChanged(false)
        scene.play(seconds = 0.5f)
        assertFalse(scene.visible)
    }

    @Test
    fun `a short pull starts nothing`() {
        val scene = PawScene()
        scene.pull(60f)
        assertFalse(scene.release())
        assertFalse(scene.visible)
    }

    private fun MonsterScene.play(seconds: Float) {
        var left = seconds
        while (left > 0f) {
            step(minOf(STEP, left))
            left -= STEP
        }
    }

    private companion object {
        const val PULLS = 100_000
        const val STEP = 0.016f
    }
}
