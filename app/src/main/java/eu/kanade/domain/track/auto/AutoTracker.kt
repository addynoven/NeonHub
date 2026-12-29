package eu.kanade.domain.track.auto

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import dev.zacsweers.metro.Inject
import eu.kanade.domain.track.anime.interactor.AddAnimeTracks
import eu.kanade.domain.track.manga.interactor.AddMangaTracks
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.EnhancedTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.model.AnimeTrackSearch
import eu.kanade.tachiyomi.data.track.model.MangaTrackSearch
import eu.kanade.tachiyomi.data.track.myanimelist.MALTokenExpired
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import eu.kanade.tachiyomi.data.track.simkl.SimklTokenExpired
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.source.anime.isNsfw
import eu.kanade.tachiyomi.source.manga.isNsfw
import eu.kanade.tachiyomi.source.novel.NovelSource
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.TrackerTitleSearch
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.i18n.MR
import kotlin.time.Duration.Companion.seconds

/**
 * Links an entry to the logged-in trackers when the match is certain, and asks otherwise. Binding goes
 * through the usual interactors, which only ever raise the progress a tracker already has.
 */
@Inject
class AutoTracker(
    private val context: Context,
    private val store: AutoTrackStore,
    private val preferences: TrackPreferences,
    private val trackerManager: TrackerManager,
    private val getManga: GetManga,
    private val getAnime: GetAnime,
    private val getMangaTracks: GetMangaTracks,
    private val getAnimeTracks: GetAnimeTracks,
    private val addMangaTracks: AddMangaTracks,
    private val addAnimeTracks: AddAnimeTracks,
    private val mangaSourceManager: MangaSourceManager,
    private val animeSourceManager: AnimeSourceManager,
    private val mangaExtensionManager: MangaExtensionManager,
    private val animeExtensionManager: AnimeExtensionManager,
) {

    /** Throws when a tracker could not be reached; the entry then stays pending. */
    suspend fun run(entry: AutoTrackEntry) {
        if (!preferences.autoTrack.get()) return store.clearPending()
        when (entry.type) {
            AutoTrackType.MANGA -> runManga(entry)
            AutoTrackType.ANIME -> runAnime(entry)
        }
    }

    private suspend fun runManga(entry: AutoTrackEntry) {
        val manga = getManga.await(entry.id) ?: return store.removePending(entry)
        val adult = isAdult(manga)
        if (adult && preferences.autoTrackSkipAdult.get()) return store.removePending(entry)

        val isNovel = mangaSourceManager.get(manga.source) is NovelSource
        val linked = getMangaTracks.await(manga.id).map { it.trackerId }
        val names = entryTrackNames(manga.title, manga.ogTitle, manga.description)

        val isLinked = suspend { getMangaTracks.await(manga.id).isNotEmpty() }
        forEachTracker(entry, linked, AutoTrackType.MANGA, isLinked) { tracker ->
            val service = tracker.mangaService
            var failure: Exception? = null
            val results = TrackerTitleSearch.search(names, MangaTrackSearch::title, MangaTrackSearch::remote_id) {
                try {
                    if (tooShort(tracker, it)) {
                        emptyList()
                    } else if (isNovel) {
                        service.searchNovels(it)
                    } else {
                        service.searchManga(it)
                    }
                } catch (e: Exception) {
                    failure = e
                    throw e
                }
            }
            // A novel and its comic often share a name
            val sameType = results.filter { isNovelType(it.publishing_type) == isNovel }
            val certain = TrackerTitleSearch.certainMatch(names, sameType, MangaTrackSearch::title)
            if (certain != null && (!adult || tracker.supportsPrivateTracking)) {
                if (store.isSettled(entry)) return@forEachTracker
                certain.manga_id = manga.id
                certain.private = adult
                addMangaTracks.bind(service, certain, manga.id)
            } else {
                val best = certain
                    ?: TrackerTitleSearch.suggestion(names, sameType, MangaTrackSearch::title)
                    // Nothing to offer, and a name that could not be asked may have been the one
                    ?: return@forEachTracker failure?.let { throw it } ?: Unit
                store.suggest(
                    AutoTrackSuggestion(
                        entry = entry,
                        trackerId = tracker.id,
                        remoteId = best.remote_id,
                        title = best.title,
                        trackingUrl = best.tracking_url,
                        total = best.total_chapters,
                        public = adult && !tracker.supportsPrivateTracking,
                    ),
                )
            }
        }
    }

    private suspend fun runAnime(entry: AutoTrackEntry) {
        val anime = getAnime.await(entry.id) ?: return store.removePending(entry)
        val adult = isAdult(anime)
        if (adult && preferences.autoTrackSkipAdult.get()) return store.removePending(entry)

        val linked = getAnimeTracks.await(anime.id).map { it.trackerId }
        val names = entryTrackNames(anime.title, anime.ogTitle, anime.description)

        val isLinked = suspend { getAnimeTracks.await(anime.id).isNotEmpty() }
        forEachTracker(entry, linked, AutoTrackType.ANIME, isLinked) { tracker ->
            var failure: Exception? = null
            val results = TrackerTitleSearch.search(names, AnimeTrackSearch::title, AnimeTrackSearch::remote_id) {
                try {
                    if (tooShort(tracker, it)) emptyList() else tracker.animeService.searchAnime(it)
                } catch (e: Exception) {
                    failure = e
                    throw e
                }
            }
            val certain = TrackerTitleSearch.certainMatch(names, results, AnimeTrackSearch::title)
            if (certain != null && (!adult || tracker.supportsPrivateTracking)) {
                if (store.isSettled(entry)) return@forEachTracker
                certain.anime_id = anime.id
                certain.private = adult
                addAnimeTracks.bind(tracker.animeService, certain, anime)
            } else {
                val best = certain
                    ?: TrackerTitleSearch.suggestion(names, results, AnimeTrackSearch::title)
                    ?: return@forEachTracker failure?.let { throw it } ?: Unit
                store.suggest(
                    AutoTrackSuggestion(
                        entry = entry,
                        trackerId = tracker.id,
                        remoteId = best.remote_id,
                        title = best.title,
                        trackingUrl = best.tracking_url,
                        total = best.total_episodes,
                        public = adult && !tracker.supportsPrivateTracking,
                    ),
                )
            }
        }
    }

    /**
     * Asks every tracker that could still be linked; one that fails does not stop the others, and its error is thrown
     * afterwards so the entry stays pending. [entry] is only settled once it has a track, otherwise it is asked about
     * again another day. Trackers bound to their own server are left to that.
     */
    private suspend fun forEachTracker(
        entry: AutoTrackEntry,
        linked: List<Long>,
        type: AutoTrackType,
        isLinked: suspend () -> Boolean,
        block: suspend (Tracker) -> Unit,
    ) {
        if (linked.isNotEmpty() && store.wasSettledByAnEarlierBuild(entry)) return store.settle(entry)

        val trackers = trackerManager.loggedInTrackers().filter {
            it !is EnhancedTracker && it.handles(type) && it.id !in linked
        }
        // With nothing to ask, a tracker logged in later still gets its turn
        if (trackers.isEmpty()) {
            logcat(LogPriority.INFO) { "Auto-track removed ${entry.key}: no tracker to ask" }
            return store.removePending(entry)
        }

        var failure: Exception? = null
        for (tracker in trackers) {
            if (store.isSettled(entry)) return
            delay(SEARCH_SPACING)
            try {
                block(tracker)
                store.loginWorks(tracker.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
                reportExpiredLogin(tracker, e)
            }
        }
        failure?.let { throw it }
        if (isLinked()) store.settle(entry) else store.retryLater(entry, System.currentTimeMillis())
    }

    /** MyAnimeList answers a query this short with an error, every time. */
    private fun tooShort(tracker: Tracker, query: String) = tracker is MyAnimeList && query.length < 3

    /** Says once, the way other tracker errors are said, that a tracker needs a new login. */
    private suspend fun reportExpiredLogin(tracker: Tracker, e: Exception) {
        val expired = e is MALTokenExpired || e is SimklTokenExpired || !tracker.isLoggedIn ||
            (e as? HttpException)?.code == 401 || e.message.orEmpty().contains("expired", ignoreCase = true)
        if (!expired || !store.reportExpiredLogin(tracker.id)) return
        withUIContext {
            context.toast(context.stringResource(MR.strings.track_error, tracker.name, e.message.orEmpty()))
        }
    }

    private fun Tracker.handles(type: AutoTrackType) = when (type) {
        AutoTrackType.MANGA -> this is MangaTracker
        AutoTrackType.ANIME -> this is AnimeTracker
    }

    private suspend fun isAdult(manga: Manga) =
        mangaSourceManager.get(manga.source).isNsfw(mangaExtensionManager) || hasAdultGenre(manga.genre)

    private fun isAdult(anime: Anime) =
        animeSourceManager.get(anime.source).isNsfw(animeExtensionManager) || hasAdultGenre(anime.genre)

    /** Shows the question for [entry], if there is one, until the user answers it. */
    suspend fun offerSuggestion(context: Context, entry: AutoTrackEntry, snackbar: SnackbarHostState) {
        store.suggestionFor(entry).collectLatest { suggestion ->
            val tracker = suggestion?.let { trackerManager.get(it.trackerId) }
            if (suggestion == null || tracker == null || !tracker.isLoggedIn) return@collectLatest
            val message = with(MR.strings) {
                if (suggestion.public) auto_track_suggestion_public else auto_track_suggestion
            }
            val result = snackbar.showSnackbar(
                message = context.stringResource(message, suggestion.title, tracker.name),
                actionLabel = context.stringResource(MR.strings.auto_track_link),
                withDismissAction = true,
                duration = SnackbarDuration.Indefinite,
            )
            when (result) {
                SnackbarResult.ActionPerformed -> try {
                    accept(suggestion, tracker)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    context.toast(e.message)
                }
                SnackbarResult.Dismissed -> store.block(entry)
            }
        }
    }

    private suspend fun accept(suggestion: AutoTrackSuggestion, tracker: Tracker) = withIOContext {
        val id = suggestion.entry.id
        when (suggestion.entry.type) {
            AutoTrackType.MANGA -> {
                val manga = getManga.await(id) ?: return@withIOContext
                val item = MangaTrackSearch.create(tracker.id).apply {
                    manga_id = id
                    remote_id = suggestion.remoteId
                    title = suggestion.title
                    tracking_url = suggestion.trackingUrl
                    total_chapters = suggestion.total
                    private = isAdult(manga) && tracker.supportsPrivateTracking
                }
                addMangaTracks.bind(tracker.mangaService, item, id)
            }
            AutoTrackType.ANIME -> {
                val anime = getAnime.await(id) ?: return@withIOContext
                val item = AnimeTrackSearch.create(tracker.id).apply {
                    anime_id = id
                    remote_id = suggestion.remoteId
                    title = suggestion.title
                    tracking_url = suggestion.trackingUrl
                    total_episodes = suggestion.total
                    private = isAdult(anime) && tracker.supportsPrivateTracking
                }
                addAnimeTracks.bind(tracker.animeService, item, anime)
            }
        }
        store.removeSuggestion(suggestion.entry)
        store.settle(suggestion.entry)
    }

    private companion object {
        val SEARCH_SPACING = 2.seconds
    }
}
