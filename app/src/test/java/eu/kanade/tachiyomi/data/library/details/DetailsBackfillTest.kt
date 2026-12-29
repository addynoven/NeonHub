package eu.kanade.tachiyomi.data.library.details

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import mihon.core.migration.migrations.MapSharedPreferences
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.AndroidPreferenceStore

class DetailsBackfillTest {

    private val preference = AndroidPreferenceStore(MapSharedPreferences(mutableMapOf())).getString("failed", "")
    private val backfill = DetailsBackfill(preference)
    private val titles = (1L..60L).toList()

    @Test
    fun `one update loads no more than the limit`() {
        backfill.pick(titles) { it } shouldBe (1L..25L).toList()
    }

    @Test
    fun `titles that keep failing queue behind the others`() = runBlocking<Unit> {
        backfill.pick(titles) { it }.forEach { backfill.load(it) { error("source is down") } }

        backfill.pick(titles) { it } shouldBe (26L..50L).toList()
    }

    @Test
    fun `failed titles are tried again, the longest ago first`() = runBlocking<Unit> {
        listOf(2L, 1L, 3L).forEach { backfill.load(it) { error("source is down") } }
        backfill.load(2L) { error("still down") }

        backfill.pick(listOf(1L, 2L, 3L, 4L)) { it } shouldBe listOf(4L, 1L, 3L, 2L)
    }

    @Test
    fun `a title that loads is forgotten`() = runBlocking<Unit> {
        backfill.load(1L) { error("source is down") }
        backfill.load(1L) {}

        preference.get() shouldBe ""
    }
}
