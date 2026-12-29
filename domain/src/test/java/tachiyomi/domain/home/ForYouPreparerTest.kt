package tachiyomi.domain.home

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException

class ForYouPreparerTest {

    private class Cache : ForYouCache {
        val saved = LinkedHashMap<String, ForYouSaved>()
        override suspend fun rows() = saved.values.toList()
        override suspend fun save(rows: List<ForYouSaved>) = rows.forEach { saved[it.key] = it }
    }

    private class Fetcher(var answer: suspend (ForYouCandidate) -> List<ForYouCard>?) : ForYouFetcher {
        val asked = mutableListOf<String>()
        val running = mutableMapOf<Long, Int>()
        var mostPerSource = 0
        var mostAtOnce = 0

        override suspend fun isFree(candidate: ForYouCandidate) = candidate.kind == ForYouKind.HALFWAY

        override suspend fun fetch(candidate: ForYouCandidate): List<ForYouCard>? {
            asked += candidate.key
            running.merge(candidate.source, 1, Int::plus)
            mostPerSource = maxOf(mostPerSource, running.getValue(candidate.source))
            mostAtOnce = maxOf(mostAtOnce, running.values.sum())
            try {
                delay(100)
                return answer(candidate)
            } finally {
                running.merge(candidate.source, -1, Int::plus)
            }
        }
    }

    private val candidates = List(30) {
        val source = it % 3L
        ForYouCandidate(
            if (it % 2 == 0) ForYouKind.AUTHOR else ForYouKind.GENRE,
            false,
            source,
            "row:$it",
            listOf("Name $it"),
            strength = 30.0 - it,
        )
    }

    private val cache = Cache()
    private val fetcher = Fetcher { cards(it.topKey, source = it.source) }
    private var online = true
    private var time = NOW

    private var enabled = true

    private fun preparer() = ForYouPreparer(cache, fetcher, { online }, { time }, { enabled })

    /** Shows what has a place and enough titles, as [ForYouShow] does. */
    private suspend fun ForYouPreparer.run(
        lastSeen: Int = -1,
        list: List<ForYouCandidate> = candidates,
        onScreen: Set<String> = emptySet(),
        atEnd: () -> Boolean = { false },
    ) = prepare(list, emptySet(), seed = 1, lastSeen = { lastSeen }, onScreen = { onScreen }, atEnd = atEnd) { saved ->
        saved.filter { it.position != null && it.cards.size >= ForYouLimits.MIN_CARDS }
            .sortedBy { it.position }
            .map { it.key }
    }

    private fun ready() = cache.saved.values.filter { it.position != null }

    @Test
    fun `it prepares five rows ahead and then stops`() = runTest {
        val preparer = preparer()
        preparer.run()
        ready().size shouldBe 5
        fetcher.asked.size shouldBe 5

        preparer.run(lastSeen = 2)
        ready().size shouldBe 8
    }

    @Test
    fun `one request at a time per extension and two extensions at most`() = runTest {
        preparer().run()

        fetcher.mostPerSource shouldBe 1
        fetcher.mostAtOnce shouldBe 2
    }

    @Test
    fun `a visit without scrolling has a limit`() = runTest {
        fetcher.answer = { emptyList() }
        val preparer = preparer()
        preparer.run()
        preparer.run()

        fetcher.asked.size shouldBe ForYouLimits.VISIT_REQUESTS
    }

    @Test
    fun `new rows are added at the end and keep their place`() = runTest {
        val preparer = preparer()
        preparer.run()
        val before = ready().sortedBy { it.position }.map { it.key }

        preparer.run(lastSeen = 3)

        ready().sortedBy { it.position }.map { it.key }.take(5) shouldBe before
    }

    @Test
    fun `saved rows are there after a restart without asking again`() = runTest {
        preparer().run()
        fetcher.asked.clear()

        preparer().run()

        fetcher.asked.shouldBeEmpty()
        ready().size shouldBe 5
    }

    @Test
    fun `a failing extension is set aside and its candidate is retried later`() = runTest {
        fetcher.answer = { if (it.source == 0L) throw IOException("down") else cards(it.topKey, source = it.source) }
        val preparer = preparer()
        preparer.run()

        fetcher.asked.count { key -> candidates.first { it.key == key }.source == 0L } shouldBe 1
        val failed = cache.saved.values.single { it.position == null }
        failed.retryAt shouldBe NOW + ForYouLimits.FAILED_RETRY
    }

    @Test
    fun `nothing found is remembered for a month`() = runTest {
        fetcher.answer = { cards(it.topKey, count = 3) }
        preparer().run()
        cache.saved.values.first().retryAt shouldBe NOW + ForYouLimits.EMPTY_RETRY

        val first = fetcher.asked.toList()
        fetcher.asked.clear()
        preparer().run()

        fetcher.asked.none { it in first } shouldBe true
    }

    @Test
    fun `without internet nothing is asked or remembered`() = runTest {
        online = false
        preparer().run()

        fetcher.asked.shouldBeEmpty()
        cache.saved.values.shouldBeEmpty()
    }

    @Test
    fun `a request that fails because the internet went is not remembered`() = runTest {
        fetcher.answer = {
            online = false
            throw IOException("gone")
        }
        preparer().run()

        cache.saved.values.shouldBeEmpty()
    }

    @Test
    fun `the end is reached when candidates run out`() = runTest {
        val few = candidates.take(3)
        val preparer = preparer()

        preparer.run(list = few)

        ready().size shouldBe 3
        fetcher.asked.size shouldBe 3
    }

    @Test
    fun `an old row is replaced in its place, but not while on screen`() = runTest {
        preparer().run(list = candidates.take(2))
        time += ForYouLimits.MAX_AGE
        fetcher.answer = { cards("fresh " + it.topKey, source = it.source) }
        fetcher.asked.clear()
        val (shown, other) = ready().sortedBy { it.position }.map { it.key }

        preparer().run(list = candidates.take(2), onScreen = setOf(shown))

        fetcher.asked shouldBe listOf(other)
        cache.saved.getValue(other).position shouldBe 1L
        cache.saved.getValue(other).cards.first().title.startsWith("fresh") shouldBe true
    }

    @Test
    fun `switched off sends nothing`() = runTest {
        enabled = false

        preparer().run()

        fetcher.asked.shouldBeEmpty()
    }

    /** Nine of ten have nothing, as for someone who has read most of an author or genre. */
    private val sparse = List(100) {
        ForYouCandidate(ForYouKind.AUTHOR, false, it % 3L, "sparse:$it", listOf("Name $it"), strength = 100.0 - it)
    }

    private fun mostlyEmpty() {
        fetcher.answer = {
            if (it.topKey.substringAfter(':').toInt() % 10 == 0) cards(it.topKey, source = it.source) else emptyList()
        }
    }

    @Test
    fun `scrolling to the end reaches the real end when most candidates are empty`() = runTest {
        mostlyEmpty()
        val preparer = preparer()
        var more = preparer.run(list = sparse)
        var scrolls = 0
        while (more && scrolls++ < 100) {
            // The user is at the end of what is there; a new row takes them off it
            val seen = ready().size
            more = preparer.run(lastSeen = seen - 1, list = sparse, atEnd = { ready().size == seen })
        }

        more shouldBe false
        fetcher.asked.toSet().size shouldBe 100
        ready().size shouldBe 10
        fetcher.mostPerSource shouldBe 1
        fetcher.mostAtOnce shouldBe 2
    }

    @Test
    fun `at the end it goes on even when it counts rows the user cannot see`() = runTest {
        mostlyEmpty()

        preparer().run(list = sparse, atEnd = { true }) shouldBe false

        fetcher.asked.toSet().size shouldBe 100
    }

    @Test
    fun `without scrolling the visit limit stays and there is more to come`() = runTest {
        mostlyEmpty()
        val preparer = preparer()

        preparer.run(list = sparse) shouldBe true
        preparer.run(list = sparse) shouldBe true

        fetcher.asked.size shouldBe ForYouLimits.VISIT_REQUESTS
    }

    @Test
    fun `beyond the limit the requests come slower`() = runTest {
        fetcher.answer = { emptyList() }
        val preparer = preparer()
        preparer.run(list = sparse)
        val started = testScheduler.currentTime

        var batches = 0
        preparer.run(list = sparse, atEnd = { batches++ < 6 })

        (testScheduler.currentTime - started >= 3 * ForYouLimits.PAUSE_BEYOND_LIMIT) shouldBe true
        (fetcher.asked.size < 20) shouldBe true
    }

    @Test
    fun `there is nothing more to wait for without internet or with every extension failed`() = runTest {
        online = false
        preparer().run(atEnd = { true }) shouldBe false

        online = true
        fetcher.answer = { throw IOException("down") }
        preparer().run(atEnd = { true }) shouldBe false
        fetcher.asked.size shouldBe 3
    }

    @Test
    fun `refresh makes a new order without asking again`() = runTest {
        val preparer = preparer()
        preparer.run()
        val before = ready().sortedBy { it.position }.map { it.key }
        fetcher.asked.clear()

        preparer.reorder(candidates, seed = 99)

        fetcher.asked.shouldBeEmpty()
        val after = ready().sortedBy { it.position }.map { it.key }
        after.toSet() shouldBe before.toSet()
        (after != before) shouldBe true
    }
}
