package eu.kanade.tachiyomi.data.library.details

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import mihon.core.migration.migrations.MapSharedPreferences
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tachiyomi.core.common.preference.AndroidPreferenceStore
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_NON_VIEWED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_TRACKER_COMPLETED

class CompleteImportUpgradeTest {

    private val store = AndroidPreferenceStore(MapSharedPreferences(mutableMapOf()))
    private val preferences = LibraryPreferences(store)
    private val repair = mockk<DetailsRepair>(relaxed = true)
    private val upgrade = CompleteImportUpgrade(preferences, repair, store)

    @Test
    fun `changed smart update choices get the tracker rule once, and the repair runs once`() = runBlocking<Unit> {
        preferences.autoUpdateMangaRestrictions.set(setOf(ENTRY_NON_VIEWED))

        upgrade.await()

        preferences.autoUpdateMangaRestrictions.get() shouldBe setOf(ENTRY_NON_VIEWED, ENTRY_TRACKER_COMPLETED)

        preferences.autoUpdateMangaRestrictions.set(emptySet())
        upgrade.await()

        preferences.autoUpdateMangaRestrictions.get() shouldBe emptySet()
        coVerify(exactly = 1) { repair.await() }
    }

    @Test
    fun `untouched choices stay on the default, which has the rule`() = runBlocking<Unit> {
        upgrade.await()

        preferences.autoUpdateMangaRestrictions.isSet() shouldBe false
        (ENTRY_TRACKER_COMPLETED in preferences.autoUpdateMangaRestrictions.get()) shouldBe true
    }

    @Test
    fun `a failing repair is not thrown and runs again next start`() = runBlocking<Unit> {
        coEvery { repair.await() } throws IllegalStateException("too many SQL variables") andThen Unit

        upgrade.await()
        upgrade.await()
        upgrade.await()

        coVerify(exactly = 2) { repair.await() }
    }

    @Test
    fun `a cancelled repair stays cancelled`() {
        coEvery { repair.await() } throws CancellationException()

        assertThrows<CancellationException> { runBlocking { upgrade.await() } }
    }
}
