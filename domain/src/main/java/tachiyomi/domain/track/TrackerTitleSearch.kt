package tachiyomi.domain.track

import kotlinx.coroutines.CancellationException
import tachiyomi.domain.related.TitleMatcher

/** Searches a tracker for one entry under all the names it may be listed by, and judges the answers. */
object TrackerTitleSearch {

    /** Below this a result is not worth suggesting. */
    private const val SUGGESTION_THRESHOLD = 0.6

    /**
     * The names to search for, in [stages]. All names of a stage are searched; a later stage is only
     * tried while nothing matches well.
     */
    class Names(val stages: List<List<String>>) {
        val all: List<String> = stages.flatten()
    }

    /** Cleaned names first, then [title] as written, then each of [alternatives]. */
    fun names(title: String, alternatives: List<String> = emptyList()): Names {
        val seen = mutableSetOf<String>()
        val stages = buildList {
            add(SearchTitle.parts(title))
            add(listOf(title.trim()))
            alternatives.forEach { add(SearchTitle.parts(it)) }
        }
        return Names(
            stages
                .map { stage -> stage.filter { it.isNotEmpty() && seen.add(it.lowercase()) } }
                .filter { it.isNotEmpty() },
        )
    }

    /**
     * Results for [names] from [search], without duplicates, the best match first. A failing query is
     * skipped; its error is thrown only when nothing at all was found.
     */
    suspend fun <T> search(
        names: Names,
        titleOf: (T) -> String,
        keyOf: (T) -> Any,
        search: suspend (String) -> List<T>,
    ): List<T> {
        val found = LinkedHashMap<Any, T>()
        var failure: Throwable? = null
        for (stage in names.stages) {
            for (query in stage) {
                try {
                    search(query).forEach { found.putIfAbsent(keyOf(it), it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failure = e
                }
            }
            if (found.values.any { score(names, titleOf(it)) >= TitleMatcher.DEFAULT_THRESHOLD }) break
        }
        if (found.isEmpty()) failure?.let { throw it }
        return found.values.sortedByDescending { score(names, titleOf(it)) }
    }

    /** The one result named exactly like the entry. Two of them, or none, means we are not sure. */
    fun <T> certainMatch(names: Names, results: List<T>, titleOf: (T) -> String): T? {
        return results.singleOrNull { result ->
            val title = titleOf(result)
            names.all.any {
                TitleMatcher.isSameTitle(it, title) ||
                    TitleMatcher.isSameTitle(it, SearchTitle.clean(title))
            }
        }
    }

    /** The result worth asking the user about, from a list [search] has ranked. */
    fun <T> suggestion(names: Names, results: List<T>, titleOf: (T) -> String): T? {
        return results.firstOrNull()?.takeIf { score(names, titleOf(it)) >= SUGGESTION_THRESHOLD }
    }

    private fun score(names: Names, title: String) =
        TitleMatcher.score(names.all, listOf(title, SearchTitle.clean(title)))
}
