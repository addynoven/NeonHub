package eu.kanade.domain.related

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.related.SimilarPlan

/*
 * The app side of [SimilarPlan]: the extension's text filters, and the requests one at a time through the source gate.
 */

private const val TIMEOUT_MS = 8_000L
private const val RESULT_CAP = 20

/** What the log lines of these top level functions are tagged with. */
private object SimilarLog

internal fun FilterList.textFilters(): List<Filter.Text> = flatMap { filter ->
    when (filter) {
        is Filter.Text -> listOf(filter)
        is Filter.Group<*> -> filter.state.filterIsInstance<Filter.Text>()
        else -> emptyList()
    }
}

internal fun AnimeFilterList.textFilters(): List<AnimeFilter.Text> = flatMap { filter ->
    when (filter) {
        is AnimeFilter.Group<*> -> filter.state.filterIsInstance<AnimeFilter.Text>()
        is AnimeFilter.Text -> listOf(filter)
        else -> emptyList()
    }
}

/** The extension's filters with only [request] filled in. */
internal fun FilterList.fill(request: SimilarPlan.Request) = apply {
    textFilters().forEach { it.state = "" }
    textFilters().first { it.name == request.filter }.state = request.value
}

internal fun AnimeFilterList.fill(request: SimilarPlan.Request) = apply {
    textFilters().forEach { it.state = "" }
    textFilters().first { it.name == request.filter }.state = request.value
}

/** An extension too old or too broken to give its filters has none. */
internal fun <T> filtersOrNull(get: () -> T): T? = try {
    get()
} catch (_: LinkageError) {
    null
} catch (e: Exception) {
    SimilarLog.logcat(LogPriority.ERROR, e) { "No filters from the extension" }
    null
}

/** How many stored titles of the extension have each tag. */
internal suspend fun HomeStore.tagCounts(isAnime: Boolean, source: Long): Map<String, Int> = titles()
    .filter { it.isAnime == isAnime && it.source == source }
    .flatMap { title -> title.genres.map { it.trim().lowercase() } }
    .groupingBy { it }
    .eachCount()

/**
 * @return what each request found, in the plan's order, and whether all of them were answered.
 */
internal suspend fun <T> runSimilar(
    sourceId: Long,
    plan: List<SimilarPlan.Request>,
    search: suspend (SimilarPlan.Request) -> List<T>,
): Pair<List<List<T>>, Boolean> {
    val found = mutableListOf<List<T>>()
    var complete = true
    for (request in plan) {
        try {
            val list = withTimeoutOrNull(TIMEOUT_MS) {
                RelatedProviderSetup.sourceGate.run(sourceId) { search(request) }
            }
            if (list == null) complete = false else found += list.take(RESULT_CAP)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            complete = false
            SimilarLog.logcat(LogPriority.ERROR, e) { "Failed to search by ${request.filter}" }
        }
    }
    return found to complete
}
