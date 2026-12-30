package eu.kanade.tachiyomi.data.library

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class UpdatePhasesTest {

    private val events = mutableListOf<String>()

    private suspend fun run(
        checks: Map<String, List<String>>,
        details: Map<String, List<Int>>,
        check: suspend (String) -> Unit = {},
        loadDetails: suspend (Int) -> Unit = { delay(1.seconds) },
        onChecked: suspend () -> Unit = {},
    ) = runUpdatePhases(
        checks = checks,
        details = details,
        parallelSources = 5,
        check = {
            check(it)
            events += "checked $it"
        },
        loadDetails = {
            loadDetails(it)
            events += "details $it"
        },
        report = { phase, done, total -> events += "$phase $done/$total" },
        onChecked = {
            events += "announce"
            onChecked()
        },
    )

    @Test
    fun `one title and 25 details counts the details after announcing`() = runTest {
        run(checks = mapOf("a" to listOf("t")), details = mapOf("a" to (1..25).toList()))

        events.take(4) shouldContainExactly listOf("checked t", "DETAILS 0/25", "announce", "details 1")
        events.filter { it.startsWith("DETAILS") }.size shouldBe 25
        events.last() shouldBe "FINISHING 25/25"
        events.contains("DETAILS 25/25") shouldBe false
    }

    @Test
    fun `without details there is nothing left to count`() = runTest {
        run(checks = mapOf("a" to listOf("t")), details = emptyMap())

        events shouldContainExactly listOf("checked t", "FINISHING 0/0", "announce")
    }

    @Test
    fun `only details announces first and then counts them`() = runTest {
        run(checks = emptyMap(), details = mapOf("a" to listOf(1)))

        events shouldContainExactly listOf("DETAILS 0/1", "announce", "details 1", "FINISHING 1/1")
    }

    @Test
    fun `details of a quick source load while a slow one is still checked, without being reported`() = runTest {
        run(
            checks = mapOf("slow" to listOf("s"), "fast" to listOf("f")),
            details = mapOf("fast" to listOf(1, 2, 3)),
            check = { if (it == "s") delay(2500) },
        )

        events shouldContainExactly listOf(
            "checked f",
            "details 1",
            "details 2",
            "checked s",
            "DETAILS 2/3",
            "announce",
            "details 3",
            "FINISHING 3/3",
        )
    }

    @Test
    fun `cancel while checking announces nothing and loads no details`() = runTest {
        val job = launch {
            run(
                checks = mapOf("a" to listOf("t")),
                details = mapOf("a" to listOf(1)),
                check = { CompletableDeferred<Unit>().await() },
            )
        }
        runCurrent()
        job.cancelAndJoin()

        events shouldContainExactly emptyList()
    }

    @Test
    fun `cancel while loading details stops them and keeps the one announcement`() = runTest {
        val job = launch {
            run(checks = mapOf("a" to listOf("t")), details = mapOf("a" to (1..25).toList()))
        }
        delay(3500)
        job.cancelAndJoin()
        val loaded = events.count { it.startsWith("details") }
        delay(30.seconds)

        loaded shouldBeGreaterThan 0
        events.count { it.startsWith("details") } shouldBe loaded
        events.count { it == "announce" } shouldBe 1
    }

    @Test
    fun `an announcement that started is finished even if the update is cancelled`() = runTest {
        val job = launch {
            run(
                checks = mapOf("a" to listOf("t")),
                details = emptyMap(),
                onChecked = {
                    delay(1.seconds)
                    events += "announced"
                },
            )
        }
        runCurrent()
        job.cancelAndJoin()

        events.last() shouldBe "announced"
    }
}
