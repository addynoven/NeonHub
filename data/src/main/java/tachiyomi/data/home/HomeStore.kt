package tachiyomi.data.home

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import tachiyomi.data.handlers.anime.AnimeDatabaseHandler
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.domain.home.BecauseLabel
import tachiyomi.domain.home.ForYouCard
import tachiyomi.domain.home.ForYouSaved
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowOrder
import tachiyomi.domain.home.HomeRowSpec
import tachiyomi.domain.home.HomeRowType
import tachiyomi.domain.home.HomeTitle
import tachiyomi.domain.source.anime.model.FeedSavedSearch
import tachiyomi.domain.source.anime.model.SavedSearch

/** A cover an extension row showed last. */
data class HomeRowItem(val url: String, val title: String, val coverUrl: String?)

/** One title an extension suggested for an entry. [tier] says which search found it. */
data class HomeSourceSuggestion(
    val tier: String,
    val keyword: String,
    val source: Long,
    val url: String,
    val title: String,
    val coverUrl: String?,
    val expiresAt: Long,
)

/**
 * Everything the Home page keeps. The rows, their covers and the saved searches are in the anime database, which
 * holds the saved searches and feeds of manga, anime and novel sources alike.
 */
@Inject
class HomeStore(
    private val mangaHandler: MangaDatabaseHandler,
    private val animeHandler: AnimeDatabaseHandler,
) {

    fun subscribeRows(): Flow<List<HomeRowSpec>> = animeHandler.subscribeToList { homeQueries.selectRows(::mapRow) }

    suspend fun rows(): List<HomeRowSpec> = animeHandler.awaitList { homeQueries.selectRows(::mapRow) }

    suspend fun save(rows: List<HomeRowSpec>) {
        animeHandler.await(inTransaction = true) {
            rows.forEach {
                homeQueries.upsertRow(
                    it.key,
                    it.type.name,
                    it.source,
                    it.savedSearch,
                    it.person,
                    it.position,
                    if (it.hidden) 1L else 0L,
                )
            }
        }
    }

    /** Adds a row below the others. Adding one that was hidden brings it back. */
    suspend fun add(type: HomeRowType, source: Long = 0, savedSearch: Long? = null, person: String? = null) {
        val stored = rows()
        val spec = HomeRowKeys.spec(type, source, savedSearch, person)
        if (stored.any { it.key == spec.key && !it.hidden && it.type == type }) return
        // The app's own rows go back to their own place
        val position = if (type.isAutomatic) null else HomeRowOrder.nextPosition(stored)
        save(listOf(spec.copy(position = position)))
    }

    /** Takes a row off Home: an added one is deleted, one the app makes is remembered as hidden. */
    suspend fun remove(row: HomeRowSpec) {
        if (
            row.type.isAutomatic || row.type == HomeRowType.PINNED_AUTHOR || row.type == HomeRowType.TAG ||
            row.type == HomeRowType.FOR_YOU
        ) {
            // A pinned author row would come back as an automatic one if it were only deleted
            save(listOf(row.copy(hidden = true)))
        } else {
            animeHandler.await { homeQueries.deleteRow(row.key) }
        }
    }

    fun subscribeItems(): Flow<List<Pair<String, HomeRowItem>>> = animeHandler.subscribeToList {
        homeQueries.selectItems { key, _, url, title, coverUrl -> key to HomeRowItem(url, title, coverUrl) }
    }

    fun subscribeFetches(): Flow<List<Pair<String, Long>>> = animeHandler.subscribeToList {
        homeQueries.selectFetches { key, fetchedAt -> key to fetchedAt }
    }

    suspend fun saveItems(key: String, items: List<HomeRowItem>, fetchedAt: Long) {
        animeHandler.await(inTransaction = true) {
            homeQueries.deleteItems(key)
            items.forEachIndexed { index, item ->
                homeQueries.insertItem(key, index.toLong(), item.url, item.title, item.coverUrl)
            }
            homeQueries.putFetch(key, fetchedAt)
        }
    }

    /** Forgets which "For you" rows were hidden. */
    suspend fun showHiddenForYou() {
        animeHandler.await { homeQueries.deleteRowsOfType(HomeRowType.FOR_YOU.name) }
    }

    suspend fun forYouRows(): List<ForYouSaved> = animeHandler.await(inTransaction = true) {
        val cards = homeQueries.selectForYouItems {
                key,
                _,
                title,
                isAnime,
                coverUrl,
                source,
                url,
                entryId,
                adult,
                genres,
                label,
            ->
            key to ForYouCard(
                title = title,
                isAnime = isAnime == 1L,
                coverUrl = coverUrl,
                source = source,
                url = url,
                entryId = entryId,
                adult = adult == 1L,
                genres = genres.split('\n').filter { it.isNotEmpty() },
                label = BecauseLabel.entries.firstOrNull { it.name == label },
            )
        }.awaitAsList().groupBy({ it.first }, { it.second })
        homeQueries.selectForYou { key, position, preparedAt, retryAt ->
            ForYouSaved(key, position, preparedAt, retryAt, cards[key].orEmpty())
        }.awaitAsList()
    }

    suspend fun saveForYou(rows: List<ForYouSaved>) {
        animeHandler.await(inTransaction = true) {
            rows.forEach { row ->
                homeQueries.upsertForYou(row.key, row.position, row.preparedAt, row.retryAt)
                homeQueries.deleteForYouItems(row.key)
                row.cards.forEachIndexed { index, card ->
                    homeQueries.insertForYouItem(
                        row.key,
                        index.toLong(),
                        card.title,
                        if (card.isAnime) 1L else 0L,
                        card.coverUrl,
                        card.source,
                        card.url,
                        card.entryId,
                        if (card.adult) 1L else 0L,
                        card.genres.joinToString("\n"),
                        card.label?.name,
                    )
                }
            }
        }
    }

    /** Every stored manga, anime and novel. */
    suspend fun titles(): List<HomeTitle> {
        val manga = mangaHandler.awaitList {
            homeQueries.titles {
                    id,
                    source,
                    url,
                    title,
                    author,
                    artist,
                    genre,
                    cover,
                    favorite,
                    secret,
                    lastRead,
                    completed,
                    started,
                    hasRelated,
                    readCount,
                ->
                HomeTitle(
                    false, id, source, url, title, author, artist, genre.orEmpty(), cover,
                    favorite == 1L, secret == 1L, lastRead ?: 0, completed == 1L,
                    started = started == 1L, hasRelated = hasRelated == 1L, readCount = readCount.toInt(),
                )
            }
        }
        val anime = animeHandler.awaitList {
            homeQueries.titles {
                    id,
                    source,
                    url,
                    title,
                    author,
                    artist,
                    genre,
                    cover,
                    favorite,
                    secret,
                    lastRead,
                    completed,
                    started,
                    hasRelated,
                    readCount,
                ->
                HomeTitle(
                    true, id, source, url, title, author, artist, genre.orEmpty(), cover,
                    favorite == 1L, secret == 1L, lastRead ?: 0, completed == 1L,
                    started = started == 1L, hasRelated = hasRelated == 1L, readCount = readCount.toInt(),
                )
            }
        }
        return withTracking(manga, false) + withTracking(anime, true)
    }

    private class Tracked(val entryId: Long, val id: String?, val score: Double, val finishDate: Long)

    /** Adds what trackers and services know: their ids for the title, the best score and the finish date. */
    private suspend fun withTracking(titles: List<HomeTitle>, isAnime: Boolean): List<HomeTitle> {
        val track = { entryId: Long, tracker: Long, remoteId: Long, score: Double, finishDate: Long ->
            val service = TRACKER_SERVICES[tracker]
            // Some trackers score out of 100
            Tracked(entryId, service?.let { "$it:$remoteId" }, if (score > 10) score / 10 else score, finishDate)
        }
        val service = { entryId: Long, provider: String, externalId: String? ->
            Tracked(entryId, externalId?.let { "$provider:$it" }, 0.0, 0)
        }
        val known = if (isAnime) {
            animeHandler.awaitList { homeQueries.trackedIds(track) } +
                animeHandler.awaitList { homeQueries.serviceIds(service) }
        } else {
            mangaHandler.awaitList { homeQueries.trackedIds(track) } +
                mangaHandler.awaitList { homeQueries.serviceIds(service) }
        }
        val byEntry = known.groupBy { it.entryId }
        return titles.map { title ->
            val rows = byEntry[title.id] ?: return@map title
            title.copy(
                ids = rows.mapNotNullTo(HashSet()) { it.id },
                score = rows.maxOf { it.score },
                finishDate = rows.maxOf { it.finishDate },
            )
        }
    }

    suspend fun suggestions(isAnime: Boolean, entryId: Long): List<HomeSourceSuggestion> = if (isAnime) {
        animeHandler.awaitList { homeQueries.getSuggestions(entryId, ::HomeSourceSuggestion) }
    } else {
        mangaHandler.awaitList { homeQueries.getSuggestions(entryId, ::HomeSourceSuggestion) }
    }

    suspend fun saveSuggestions(isAnime: Boolean, entryId: Long, suggestions: List<HomeSourceSuggestion>) {
        if (isAnime) {
            animeHandler.await(inTransaction = true) {
                homeQueries.deleteSuggestions(entryId)
                suggestions.forEachIndexed { index, it ->
                    homeQueries.insertSuggestion(
                        entryId, index.toLong(), it.tier, it.keyword, it.source, it.url, it.title, it.coverUrl,
                        it.expiresAt,
                    )
                }
            }
        } else {
            mangaHandler.await(inTransaction = true) {
                homeQueries.deleteSuggestions(entryId)
                suggestions.forEachIndexed { index, it ->
                    homeQueries.insertSuggestion(
                        entryId, index.toLong(), it.tier, it.keyword, it.source, it.url, it.title, it.coverUrl,
                        it.expiresAt,
                    )
                }
            }
        }
    }

    suspend fun savedSearches(): List<SavedSearch> = animeHandler.awaitList {
        saved_searchQueries.selectAll { id, source, name, query, filtersJson ->
            SavedSearch(id, source, name, query, filtersJson)
        }
    }

    fun subscribeSavedSearches(): Flow<List<SavedSearch>> = animeHandler.subscribeToList {
        saved_searchQueries.selectAll { id, source, name, query, filtersJson ->
            SavedSearch(id, source, name, query, filtersJson)
        }
    }

    /** The id of this saved search, saving it first when there is none like it. */
    suspend fun savedSearchId(source: Long, name: String, query: String?, filtersJson: String?): Long {
        return animeHandler.await(inTransaction = true) {
            saved_searchQueries.selectAll().awaitAsList()
                .firstOrNull {
                    it.source == source && it.name == name && it.query == query && it.filters_json == filtersJson
                }
                ?._id
                ?: saved_searchQueries.insert(source, name, query, filtersJson).awaitAsOne()
        }
    }

    /** The rows of the Feed, to add from. */
    suspend fun feeds(): List<FeedSavedSearch> = animeHandler.awaitList {
        feed_saved_searchQueries.selectAll { id, source, savedSearch, global, feedOrder ->
            FeedSavedSearch(id, source, savedSearch, global, feedOrder)
        }
    }

    private fun mapRow(
        key: String,
        type: String,
        source: Long,
        savedSearch: Long?,
        person: String?,
        position: Long?,
        hidden: Long,
    ) = HomeRowSpec(
        key = key,
        // A type from a newer version is kept out of sight rather than crashing
        type = HomeRowType.entries.firstOrNull { it.name == type } ?: HomeRowType.TAG,
        source = source,
        savedSearch = savedSearch,
        person = person,
        position = position,
        hidden = hidden != 0L,
    )

    private companion object {
        /** Tracker ids whose remote id is the id a related titles service uses, by that service's name. */
        val TRACKER_SERVICES = mapOf(1L to "jikan", 2L to "anilist", 3L to "kitsu", 7L to "mangaupdates")
    }
}
