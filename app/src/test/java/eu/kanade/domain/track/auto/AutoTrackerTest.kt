package eu.kanade.domain.track.auto

import eu.kanade.domain.track.manga.interactor.AddMangaTracks
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.model.MangaTrackSearch
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.model.MangaTrack
import java.io.IOException

/** When auto-tracking gives an entry up, and when it asks again. No tracker here is a real one. */
class AutoTrackerTest {

    private val entry = AutoTrackEntry(AutoTrackType.MANGA, 1)
    private val store = AutoTrackStore(InMemoryPreferenceStore())
    private val tracks = mutableListOf<MangaTrack>()

    private class Fake(val id: Long) {
        val service = mockk<MangaTracker>()
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(MangaTracker::class))

        init {
            every { tracker.id } returns id
            every { tracker.isLoggedIn } returns true
            every { tracker.mangaService } returns service
            every { tracker.supportsPrivateTracking } returns true
        }

        fun finds(vararg titles: String) = coEvery { service.searchManga(any()) } returns titles.map { name ->
            MangaTrackSearch.create(id).apply {
                title = name
                remote_id = this@Fake.id
            }
        }

        fun fails() = coEvery { service.searchManga(any()) } throws IOException("offline")
    }

    private val first = Fake(1001)
    private val second = Fake(1002)

    private fun autoTracker(vararg fakes: Fake): AutoTracker {
        val preferences = mockk<TrackPreferences> {
            every { autoTrack.get() } returns true
            every { autoTrackSkipAdult.get() } returns false
        }
        val trackerManager = mockk<TrackerManager> {
            every { loggedInTrackers() } returns fakes.map { it.tracker }
        }
        val getManga = mockk<GetManga> {
            coEvery { await(1) } returns Manga.create().copy(id = 1, ogTitle = "The Invented Gardener", source = 5)
        }
        val getTracks = mockk<GetMangaTracks> { coEvery { await(1) } answers { tracks.toList() } }
        val sources = mockk<MangaSourceManager> { coEvery { get(5) } returns null }
        val addTracks = mockk<AddMangaTracks> {
            coEvery { bind(any(), any(), 1) } answers {
                val item = secondArg<eu.kanade.tachiyomi.data.database.models.manga.MangaTrack>()
                tracks += mockk<MangaTrack> { every { trackerId } returns item.tracker_id }
            }
        }
        return AutoTracker(
            context = mockk(),
            store = store,
            preferences = preferences,
            trackerManager = trackerManager,
            getManga = getManga,
            getAnime = mockk(),
            getMangaTracks = getTracks,
            getAnimeTracks = mockk(),
            addMangaTracks = addTracks,
            addAnimeTracks = mockk(),
            mangaSourceManager = sources,
            animeSourceManager = mockk(),
            mangaExtensionManager = mockk(),
            animeExtensionManager = mockk(),
        )
    }

    private fun triedRecently() = store.triedRecently(entry, System.currentTimeMillis())

    @Test
    fun `an error leaves the entry waiting for the retry`() = runTest {
        store.addPending(entry)
        first.fails()

        shouldThrow<IOException> { autoTracker(first).run(entry) }

        store.isSettled(entry) shouldBe false
        store.pendingEntries() shouldContainExactly listOf(entry)
        triedRecently() shouldBe false
    }

    @Test
    fun `nothing found does not settle, and is asked again a day later`() = runTest {
        store.addPending(entry)
        first.finds()

        autoTracker(first).run(entry)

        store.isSettled(entry) shouldBe false
        store.pendingEntries() shouldContainExactly emptyList()
        triedRecently() shouldBe true
        store.triedRecently(entry, System.currentTimeMillis() + 25 * 60 * 60 * 1000) shouldBe false
    }

    @Test
    fun `a linked track settles`() = runTest {
        first.finds("The Invented Gardener")

        autoTracker(first).run(entry)

        tracks.map { it.trackerId } shouldContainExactly listOf(1001L)
        store.isSettled(entry) shouldBe true
    }

    @Test
    fun `an entry the user declined stays settled`() = runTest {
        store.block(entry)
        first.finds("The Invented Gardener")

        autoTracker(first).run(entry)

        tracks.size shouldBe 0
        store.isSettled(entry) shouldBe true
    }

    @Test
    fun `one tracker failing does not stop the other from linking`() = runTest {
        store.addPending(entry)
        first.fails()
        second.finds("The Invented Gardener")

        shouldThrow<IOException> { autoTracker(first, second).run(entry) }

        tracks.map { it.trackerId } shouldContainExactly listOf(1002L)
        store.isSettled(entry) shouldBe false
        store.pendingEntries() shouldContainExactly listOf(entry)
    }
}
