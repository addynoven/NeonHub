package eu.kanade.domain.source.category

import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.source.anime.model.AnimeSource
import tachiyomi.domain.source.anime.model.Pin as AnimePin
import tachiyomi.domain.source.manga.model.Pin as MangaPin
import tachiyomi.domain.source.manga.model.Source as MangaSource

/**
 * The user's own groups for the source lists. The names are shared by anime, manga and novel sources.
 *
 * Adapted from the source categories of TachiyomiSY, Komikku and Anikku (Apache License 2.0).
 */
@Inject
class SourceCategories(private val preferences: SourcePreferences) {

    fun names(): Flow<List<String>> = preferences.sourceCategories.changes()
        .map { names -> names.sortedWith(String.CASE_INSENSITIVE_ORDER) }

    fun ofAnimeSources(): Flow<Map<Long, Set<String>>> = assignments(anime = true)

    fun ofMangaSources(): Flow<Map<Long, Set<String>>> = assignments(anime = false)

    fun assignAnimeSource(sourceId: Long, categories: Set<String>) = assign(anime = true, sourceId, categories)

    fun assignMangaSource(sourceId: Long, categories: Set<String>) = assign(anime = false, sourceId, categories)

    fun create(name: String) {
        preferences.sourceCategories.getAndSet { it + name }
    }

    fun rename(old: String, new: String) {
        preferences.sourceCategories.getAndSet { it - old + new }
        editAssignments { (id, name) -> id to if (name == old) new else name }
    }

    fun delete(name: String) {
        preferences.sourceCategories.getAndSet { it - name }
        editAssignments { assignment -> assignment.takeIf { it.second != name } }
    }

    private fun assignmentsPreference(anime: Boolean) =
        if (anime) preferences.animeSourcesInCategories else preferences.mangaSourcesInCategories

    private fun assignments(anime: Boolean) = combine(
        preferences.sourceCategories.changes(),
        assignmentsPreference(anime).changes(),
    ) { names, assigned ->
        assigned.mapNotNull(::decode)
            .filter { (_, name) -> name in names }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.toSet() }
    }

    private fun assign(anime: Boolean, sourceId: Long, categories: Set<String>) {
        assignmentsPreference(anime).getAndSet { assigned ->
            assigned.filterTo(HashSet()) { decode(it)?.first != sourceId } + categories.map { encode(sourceId to it) }
        }
    }

    private fun editAssignments(edit: (Pair<Long, String>) -> Pair<Long, String>?) {
        listOf(true, false).forEach { anime ->
            assignmentsPreference(anime).getAndSet { assigned ->
                assigned.mapNotNullTo(HashSet()) { value -> decode(value)?.let(edit)?.let(::encode) }
            }
        }
    }

    private fun encode(assignment: Pair<Long, String>) = "${assignment.first}|${assignment.second}"

    private fun decode(value: String): Pair<Long, String>? =
        value.substringBefore('|').toLongOrNull()?.let { it to value.substringAfter('|') }
}

/**
 * Puts each source under the [categories] it is in, by source id, and with [hideFromLanguage] takes it out of its
 * language. The last used and the pinned one always keep their place at the top.
 */
@JvmName("animeInCategories")
fun List<AnimeSource>.inCategories(
    categories: Map<Long, Set<String>>,
    hideFromLanguage: Boolean = true,
): List<AnimeSource> = flatMap { source ->
    val own = categories[source.id] ?: return@flatMap listOf(source)
    val categorized = source.copy(categories = own)
    when {
        source.isUsedLast -> listOf(categorized)

        else -> listOf(categorized).filter { !hideFromLanguage || AnimePin.Actual in source.pin } +
            own.map { categorized.copy(category = it, pin = source.pin - AnimePin.Actual) }
    }
}

@JvmName("mangaInCategories")
fun List<MangaSource>.inCategories(
    categories: Map<Long, Set<String>>,
    hideFromLanguage: Boolean = true,
): List<MangaSource> = flatMap { source ->
    val own = categories[source.id] ?: return@flatMap listOf(source)
    val categorized = source.copy(categories = own)
    when {
        source.isUsedLast -> listOf(categorized)

        else -> listOf(categorized).filter { !hideFromLanguage || MangaPin.Actual in source.pin } +
            own.map { categorized.copy(category = it, pin = source.pin - MangaPin.Actual) }
    }
}
