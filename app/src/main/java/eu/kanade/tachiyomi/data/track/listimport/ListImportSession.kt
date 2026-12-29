// Flow (fetch, match across sources, review, add) adapted from komikumo, Apache-2.0.
package eu.kanade.tachiyomi.data.track.listimport

import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.anilist.Anilist
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.domain.anime.model.toDomainAnime
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.items.chapter.model.ChapterUpdate
import tachiyomi.domain.items.episode.model.EpisodeUpdate
import tachiyomi.domain.track.anime.model.AnimeTrack
import tachiyomi.domain.track.manga.model.MangaTrack

/** A source titles can be matched in. */
class ImportSource(val id: Long, val name: String, val search: suspend (String) -> List<Hit>)

/** One search result: [add] puts it in the library for a list entry. */
class Hit(
    val sourceName: String,
    val title: String,
    val add: suspend (ListEntry, Tracker) -> Unit,
)

data class Match(val hit: Hit, val confidence: Double)

data class ImportRow(
    val entry: ListEntry,
    val matches: List<Match> = emptyList(),
    val chosen: Hit? = null,
    val ticked: Boolean = false,
    val searched: Boolean = false,
)

data class ImportState(
    val stage: Stage = Stage.SETUP,
    val rows: List<ImportRow> = emptyList(),
    val done: Int = 0,
    val total: Int = 0,
    val message: ImportMessage? = null,
) {
    enum class Stage { SETUP, MATCHING, REVIEW, ADDING, FINISHED }
}

/** What the import has to say. The screen turns it into text, in the user's language. */
sealed interface ImportMessage {
    data class Reading(val tracker: String) : ImportMessage
    data class AlreadyInLibrary(val count: Int) : ImportMessage
    data class ReadFailed(val reason: String) : ImportMessage
    data class Added(val count: Int, val failed: List<String>) : ImportMessage
}

/** The running import. It outlives the screen so a long match isn't lost by leaving settings. */
object ListImportSession {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val mutable = MutableStateFlow(ImportState())
    val state = mutable.asStateFlow()

    var sources: List<ImportSource> = emptyList()
        private set
    private var tracker: Tracker? = null

    private const val PARALLEL = 2
    private const val PAUSE_MS = 300L
    private const val SEARCH_TIMEOUT_MS = 15_000L
    private const val MAL_PAGES = 20

    /** The sources that can be searched, pinned ones first. */
    suspend fun availableSources(graph: AppGraph, anime: Boolean): List<ImportSource> {
        val languages = graph.sourcePreferences.enabledLanguages.get()
        return if (anime) {
            val hidden = graph.sourcePreferences.disabledAnimeSources.get()
            val pinned = graph.sourcePreferences.pinnedAnimeSources.get()
            graph.animeSourceManager.getCatalogueSources()
                .filter { it.lang in languages && "${it.id}" !in hidden }
                .sortedWith(compareBy({ "${it.id}" !in pinned }, { it.name.lowercase() }))
                .map { source ->
                    val name = "${source.name} (${source.lang})"
                    ImportSource(source.id, name) { query ->
                        source.getSearchAnime(1, query, source.getFilterList()).animes.take(8).map { found ->
                            Hit(name, found.title) { entry, tracker ->
                                val local = graph.networkToLocalAnime.await(found.toDomainAnime(source.id))
                                graph.updateAnime.awaitUpdateFavorite(local.id, true)
                                // The title is added even when its episodes can't be listed right now
                                fetchImportedAnime(
                                    anime = graph.getAnime.await(local.id) ?: local,
                                    source = source,
                                    wantDetails = graph.libraryPreferences.fetchMetadataOnAdd.get(),
                                    updateAnimeFromRemote = graph.updateAnimeFromRemote,
                                )
                                val seen = graph.getEpisodesByAnimeId.await(local.id)
                                    .filter { !it.seen && it.episodeNumber in 0.0..entry.progress }
                                if (entry.progress > 0 && seen.isNotEmpty()) {
                                    graph.updateEpisode.awaitAll(seen.map { EpisodeUpdate(id = it.id, seen = true) })
                                }
                                graph.insertAnimeTrack.await(animeTrack(local.id, entry, tracker))
                            }
                        }
                    }
                }
        } else {
            val hidden = graph.sourcePreferences.disabledMangaSources.get()
            val pinned = graph.sourcePreferences.pinnedMangaSources.get()
            graph.mangaSourceManager.getCatalogueSources()
                .filter { it.lang in languages && "${it.id}" !in hidden }
                .sortedWith(compareBy({ "${it.id}" !in pinned }, { it.name.lowercase() }))
                .map { source ->
                    val name = "${source.name} (${source.lang})"
                    ImportSource(source.id, name) { query ->
                        source.getSearchManga(1, query, source.getFilterList()).mangas.take(8).map { found ->
                            Hit(name, found.title) { entry, tracker ->
                                val local = graph.networkToLocalManga.await(found.toDomainManga(source.id))
                                graph.updateManga.awaitUpdateFavorite(local.id, true)
                                fetchImportedManga(
                                    manga = graph.getManga.await(local.id) ?: local,
                                    source = source,
                                    wantDetails = graph.libraryPreferences.fetchMetadataOnAdd.get(),
                                    updateManga = graph.updateManga,
                                    syncChaptersWithSource = graph.syncChaptersWithSource,
                                )
                                val read = graph.getChaptersByMangaId.await(local.id)
                                    .filter { !it.read && it.chapterNumber in 0.0..entry.progress }
                                if (entry.progress > 0 && read.isNotEmpty()) {
                                    graph.updateChapter.awaitAll(read.map { ChapterUpdate(it.id) { this.read = true } })
                                }
                                graph.insertMangaTrack.await(mangaTrack(local.id, entry, tracker))
                            }
                        }
                    }
                }
        }
    }

    /** Reads the list, leaves out what the library already has and matches the rest. */
    fun match(graph: AppGraph, from: Tracker, anime: Boolean, statuses: Set<ListStatus>, chosen: List<ImportSource>) {
        job?.cancel()
        tracker = from
        sources = chosen
        mutable.value = ImportState(ImportState.Stage.MATCHING, message = ImportMessage.Reading(from.name))
        job = scope.launch {
            runCatching {
                val list = fetch(from, anime).filter { it.status in statuses }
                val wanted = notInLibrary(graph, from, anime, list)
                val skipped = list.size - wanted.size
                mutable.update {
                    it.copy(
                        rows = wanted.map(::ImportRow),
                        total = wanted.size,
                        message = if (skipped > 0) ImportMessage.AlreadyInLibrary(skipped) else null,
                    )
                }
                val permits = Semaphore(PARALLEL)
                coroutineScope {
                    wanted.map { entry ->
                        async {
                            permits.withPermit {
                                val matches = search(entry, chosen)
                                val best = matches.firstOrNull()
                                mutable.update { state ->
                                    state.copy(done = state.done + 1).edit(entry.remoteId) {
                                        // Don't overwrite a choice the user made while this was running
                                        it.copy(
                                            matches = matches,
                                            searched = true,
                                            chosen = it.chosen ?: best?.hit,
                                            ticked = it.ticked ||
                                                (best != null && best.confidence >= TitleMatch.CONFIDENT),
                                        )
                                    }
                                }
                                delay(PAUSE_MS)
                            }
                        }
                    }.awaitAll()
                }
                mutable.update { it.copy(stage = ImportState.Stage.REVIEW) }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                logcat(LogPriority.ERROR, error)
                mutable.value = ImportState(message = ImportMessage.ReadFailed(error.message.orEmpty()))
            }
        }
    }

    private suspend fun fetch(from: Tracker, anime: Boolean): List<ListEntry> = when (from) {
        is Anilist -> TrackerListParsers.aniList(
            from.postListQuery(TrackerListParsers.aniListQuery(from.getUsername().toInt(), anime)),
        )

        is MyAnimeList -> buildList {
            val fields = "list_status,alternative_titles," + if (anime) "num_episodes" else "num_chapters"
            var page = TrackerListParsers.myAnimeList(
                from.getListPage(
                    "https://api.myanimelist.net/v2/users/@me/${if (anime) "animelist" else "mangalist"}" +
                        "?fields=$fields&limit=500&nsfw=true",
                ),
                anime,
            )
            addAll(page.entries)
            repeat(MAL_PAGES) {
                val next = page.next ?: return@buildList
                page = TrackerListParsers.myAnimeList(from.getListPage(next), anime)
                addAll(page.entries)
            }
        }

        else -> error("${from.name} has no list to import")
    }

    private suspend fun notInLibrary(
        graph: AppGraph,
        from: Tracker,
        anime: Boolean,
        list: List<ListEntry>,
    ): List<ListEntry> {
        val linked: Set<Long>
        val titles: Set<String>
        if (anime) {
            val favorites = graph.getAnimeFavorites.await()
            val ids = favorites.mapTo(HashSet()) { it.id }
            linked = graph.getTracksPerAnime.subscribe().first()
                .filterKeys { it in ids }.values.flatten()
                .filter { it.trackerId == from.id }.mapTo(HashSet()) { it.remoteId }
            titles = favorites.mapTo(HashSet()) { it.title.lowercase() }
        } else {
            val favorites = graph.getMangaFavorites.await()
            val ids = favorites.mapTo(HashSet()) { it.id }
            linked = graph.getTracksPerManga.subscribe().first()
                .filterKeys { it in ids }.values.flatten()
                .filter { it.trackerId == from.id }.mapTo(HashSet()) { it.remoteId }
            titles = favorites.mapTo(HashSet()) { it.title.lowercase() }
        }
        return list.filter { entry -> entry.remoteId !in linked && entry.titles.none { it.lowercase() in titles } }
    }

    /** Sources are asked in the user's order and the search stops at a near exact name. */
    private suspend fun search(entry: ListEntry, among: List<ImportSource>): List<Match> {
        val matches = mutableListOf<Match>()
        for (source in among) {
            var best: Match? = null
            for (query in entry.titles.take(2)) {
                val hits = query(source, query)
                val found = hits.map {
                    Match(it, TitleMatch.score(entry.titles, it.title))
                }.maxByOrNull { it.confidence }
                if (found != null && found.confidence > (best?.confidence ?: 0.0)) best = found
                if ((best?.confidence ?: 0.0) >= TitleMatch.CONFIDENT) break
            }
            if (best != null && best.confidence >= TitleMatch.SHOWN) matches += best
            if ((best?.confidence ?: 0.0) >= 0.95) break
        }
        return matches.sortedByDescending { it.confidence }
    }

    /** A source that fails or hangs counts as having nothing. */
    suspend fun query(source: ImportSource, text: String): List<Hit> = try {
        withTimeoutOrNull(SEARCH_TIMEOUT_MS) { source.search(text) }.orEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        logcat(LogPriority.WARN, e) { "List import search failed in ${source.name}" }
        emptyList()
    }

    fun tick(remoteId: Long, ticked: Boolean) =
        mutable.update { state -> state.edit(remoteId) { it.copy(ticked = ticked && it.chosen != null) } }

    fun choose(remoteId: Long, hit: Hit) =
        mutable.update { state -> state.edit(remoteId) { it.copy(chosen = hit, ticked = true) } }

    /** Stops matching and keeps what was found so far. */
    fun stop() {
        job?.cancel()
        mutable.update { it.copy(stage = ImportState.Stage.REVIEW) }
    }

    /** Adds only the ticked pairs. */
    fun add() {
        val from = tracker ?: return
        job?.cancel()
        val picked = mutable.value.rows.filter { it.ticked && it.chosen != null }
        mutable.update { it.copy(stage = ImportState.Stage.ADDING, done = 0, total = picked.size) }
        job = scope.launch {
            var added = 0
            val failed = mutableListOf<String>()
            for (row in picked) {
                try {
                    row.chosen!!.add(row.entry, from)
                    added++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    logcat(LogPriority.WARN, e) { "List import could not add ${row.entry.title}" }
                    failed += row.entry.title
                }
                mutable.update { it.copy(done = it.done + 1) }
                delay(PAUSE_MS)
            }
            mutable.update {
                it.copy(
                    stage = ImportState.Stage.FINISHED,
                    message = ImportMessage.Added(added, failed),
                )
            }
        }
    }

    fun reset() {
        job?.cancel()
        sources = emptyList()
        tracker = null
        mutable.value = ImportState()
    }

    private fun ImportState.edit(remoteId: Long, change: (ImportRow) -> ImportRow) =
        copy(rows = rows.map { if (it.entry.remoteId == remoteId) change(it) else it })

    // The status numbers differ between trackers and between reading and watching
    private fun statusCode(status: ListStatus, tracker: Tracker, anime: Boolean): Long = when (status) {
        ListStatus.CURRENT -> if (anime) Anilist.WATCHING else Anilist.READING

        ListStatus.COMPLETED -> Anilist.COMPLETED

        ListStatus.PAUSED -> Anilist.ON_HOLD

        ListStatus.DROPPED -> Anilist.DROPPED

        ListStatus.PLANNING -> when {
            tracker is MyAnimeList -> if (anime) MyAnimeList.PLAN_TO_WATCH else MyAnimeList.PLAN_TO_READ
            else -> if (anime) Anilist.PLAN_TO_WATCH else Anilist.PLAN_TO_READ
        }

        ListStatus.REPEATING -> when {
            tracker is MyAnimeList -> if (anime) MyAnimeList.REWATCHING else MyAnimeList.REREADING
            else -> if (anime) Anilist.REWATCHING else Anilist.REREADING
        }
    }

    private fun mangaTrack(mangaId: Long, entry: ListEntry, tracker: Tracker) = MangaTrack(
        id = -1,
        mangaId = mangaId,
        trackerId = tracker.id,
        remoteId = entry.remoteId,
        libraryId = entry.libraryId,
        title = entry.title,
        lastChapterRead = entry.progress,
        totalChapters = entry.total,
        status = statusCode(entry.status, tracker, anime = false),
        score = entry.score,
        remoteUrl = entry.url,
        startDate = 0,
        finishDate = 0,
        private = false,
    )

    private fun animeTrack(animeId: Long, entry: ListEntry, tracker: Tracker) = AnimeTrack(
        id = -1,
        animeId = animeId,
        trackerId = tracker.id,
        remoteId = entry.remoteId,
        libraryId = entry.libraryId,
        title = entry.title,
        lastEpisodeSeen = entry.progress,
        totalEpisodes = entry.total,
        status = statusCode(entry.status, tracker, anime = true),
        score = entry.score,
        remoteUrl = entry.url,
        startDate = 0,
        finishDate = 0,
        private = false,
    )
}
