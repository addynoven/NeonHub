package eu.kanade.tachiyomi.data.filler

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.related.RelatedProviderSetup
import eu.kanade.tachiyomi.data.related.AnilistRelatedProvider
import eu.kanade.tachiyomi.data.related.JikanRelatedProvider
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.app.di.appGraph
import okhttp3.CacheControl
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.jsoup.Jsoup
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.related.TitleMatcher
import tachiyomi.presentation.core.util.collectAsState
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Filler tags from MyAnimeList's public episode pages, no key needed. The page fetching and parsing is adapted
 * from Shushi (https://github.com/AldrosOH/Shushi, GPL-3.0). See NOTICE.
 *
 * Display only: nothing is written to the database, so the user's own fillermarks, filters and downloads
 * behave as before.
 */
object FillerTags {

    private const val PAGE_SIZE = 100
    private const val MAX_OFFSET = 1900
    private const val RETRY_AFTER_MS = 60_000L

    private const val DESKTOP_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val BY_ID_QUERY = "query(\$id:Int){Media(id:\$id,type:ANIME){idMal}}"
    private const val SEARCH_QUERY = "query(\$search:String){Page(perPage:10){" +
        "media(search:\$search,type:ANIME){idMal title{romaji english native} synonyms}}}"

    private val AUDIO_SUFFIX = Regex("\\s*[\\[(](dub|sub|dubbed|subbed)[\\])]\\s*$", RegexOption.IGNORE_CASE)
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob())
    private val byAnime = mutableStateMapOf<Long, Set<Double>>()

    /** Anime id to the time it may be asked again. */
    private val nextTry = ConcurrentHashMap<Long, Long>()

    @Composable
    fun isFiller(anime: Anime, episodeNumber: Double): Boolean {
        val context = LocalContext.current
        val graph = remember { context.appGraph }
        val enabled by graph.uiPreferences.fillerTags.collectAsState()
        if (!enabled) return false
        LaunchedEffect(anime.id) { load(graph, anime) }
        return byAnime[anime.id]?.contains(episodeNumber) == true
    }

    private fun load(graph: AppGraph, anime: Anime) {
        val now = System.currentTimeMillis()
        if (now < (nextTry[anime.id] ?: 0L)) return
        nextTry[anime.id] = Long.MAX_VALUE
        scope.launchIO {
            try {
                val malId = findMalId(graph, anime)
                if (malId != null) fetch(graph, malId) { byAnime[anime.id] = it }
            } catch (e: Exception) {
                nextTry[anime.id] = System.currentTimeMillis() + RETRY_AFTER_MS
                if (e is CancellationException) throw e
                logcat(LogPriority.WARN, e) { "Failed to fetch filler tags" }
            }
        }
    }

    /**
     * The MyAnimeList tracker's id if the entry is tracked there. Otherwise AniList is asked, by the AniList
     * tracker's id or by a strict title match, for the MyAnimeList id.
     */
    private suspend fun findMalId(graph: AppGraph, anime: Anime): Int? {
        val tracked = RelatedProviderSetup.trackerIds(
            graph.getAnimeTracks.await(anime.id).map { it.trackerId to it.remoteId },
        )
        tracked[JikanRelatedProvider.ID]?.toIntOrNull()?.let { return it }

        val anilistId = tracked[AnilistRelatedProvider.ID]?.toIntOrNull()
        val titles = listOf(anime.title, anime.ogTitle).map { it.replace(AUDIO_SUFFIX, "") }.distinct()
        val body = buildJsonObject {
            put("query", if (anilistId != null) BY_ID_QUERY else SEARCH_QUERY)
            putJsonObject("variables") {
                if (anilistId != null) put("id", anilistId) else put("search", titles.first())
            }
        }.toString().toRequestBody("application/json".toMediaType())
        val response = graph.networkHelper.client.newCall(POST("https://graphql.anilist.co", body = body))
            .awaitSuccess()
            .use { it.body.string() }
        return matchMalId(response, titles.takeIf { anilistId == null })
    }

    /** [titles] is `null` when AniList was asked by id, so its answer needs no matching. */
    internal fun matchMalId(response: String, titles: List<String>?): Int? {
        val data = json.decodeFromString<AnilistResponse>(response).data ?: return null
        val media = data.media?.let(::listOf) ?: data.page?.media.orEmpty()
        if (titles == null) return media.firstOrNull()?.idMal
        val candidates = media.mapNotNull { item ->
            val id = item.idMal ?: return@mapNotNull null
            val names = listOfNotNull(item.title?.romaji, item.title?.english, item.title?.native)
            TitleMatcher.Candidate(id, names + item.synonyms)
        }
        return TitleMatcher.bestMatch(titles, candidates)
    }

    @Serializable
    private data class AnilistResponse(val data: AnilistData? = null)

    @Serializable
    private data class AnilistData(
        @SerialName("Media") val media: AnilistMedia? = null,
        @SerialName("Page") val page: AnilistPage? = null,
    )

    @Serializable
    private data class AnilistPage(val media: List<AnilistMedia> = emptyList())

    @Serializable
    private data class AnilistMedia(
        val idMal: Int? = null,
        val title: AnilistTitle? = null,
        val synonyms: List<String> = emptyList(),
    )

    @Serializable
    private data class AnilistTitle(val romaji: String? = null, val english: String? = null, val native: String? = null)

    /** Publishes what is known after every page of 100 episodes. */
    private suspend fun fetch(graph: AppGraph, malId: Int, onPage: (Set<Double>) -> Unit) {
        val headers = Headers.headersOf(
            // MyAnimeList sends phones a page without the episode table.
            "User-Agent",
            DESKTOP_USER_AGENT,
            "Accept",
            "text/html",
            "Accept-Language",
            "en-US,en;q=0.9",
        )
        val cache = CacheControl.Builder().maxAge(1, TimeUnit.DAYS).build()
        val filler = mutableSetOf<Double>()
        for (offset in 0..MAX_OFFSET step PAGE_SIZE) {
            if (offset > 0) delay(250)
            val url = "https://myanimelist.net/anime/$malId/_/episode?offset=$offset"
            val html = graph.networkHelper.client.newCall(GET(url, headers, cache))
                .awaitSuccess()
                .use { it.body.string() }
            val page = parse(html)
            filler += page.filler
            onPage(filler.toSet())
            if (page.rows < PAGE_SIZE) break
        }
    }

    internal data class Page(val rows: Int, val filler: Set<Double>)

    internal fun parse(html: String): Page {
        val rows = Jsoup.parse(html).select("tr.episode-list-data")
        val filler = rows.mapNotNull { row ->
            val cell = row.selectFirst("td.episode-number") ?: return@mapNotNull null
            val number = cell.attr("data-raw").ifBlank { cell.text().trim() }.toDoubleOrNull()
            val isFiller = row.select("span.icon-episode-type-bg").any { it.text().contains("filler", true) }
            number.takeIf { isFiller }
        }
        return Page(rows.size, filler.toSet())
    }
}
