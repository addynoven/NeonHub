package eu.kanade.tachiyomi.data.filler

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.related.RelatedProviderSetup
import eu.kanade.tachiyomi.data.related.JikanRelatedProvider
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.app.di.appGraph
import okhttp3.CacheControl
import okhttp3.Headers
import org.jsoup.Jsoup
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.related.model.RelatedEntryType
import tachiyomi.domain.related.model.RelatedQuery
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
        launchIO {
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

    /** The MyAnimeList tracker's id if the entry is tracked there, otherwise a strict title match through Jikan. */
    private suspend fun findMalId(graph: AppGraph, anime: Anime): Int? {
        val tracked = RelatedProviderSetup.trackerIds(
            graph.getAnimeTracks.await(anime.id).map { it.trackerId to it.remoteId },
        )[JikanRelatedProvider.ID]
        if (tracked != null) return tracked.toIntOrNull()
        val query = RelatedQuery(
            entryId = anime.id,
            type = RelatedEntryType.ANIME,
            title = anime.title,
            alternativeTitles = listOf(anime.ogTitle),
        )
        return JikanRelatedProvider(graph.networkHelper, graph.sourcePreferences).resolve(query)?.toIntOrNull()
    }

    /** Publishes what is known after every page of 100 episodes. */
    private suspend fun fetch(graph: AppGraph, malId: Int, onPage: (Set<Double>) -> Unit) {
        val headers = Headers.headersOf("Accept", "text/html", "Accept-Language", "en-US,en;q=0.9")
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
