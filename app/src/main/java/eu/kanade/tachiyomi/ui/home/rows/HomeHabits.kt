package eu.kanade.tachiyomi.ui.home.rows

import dev.zacsweers.metro.Inject
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.home.HomeIndex
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowSpec
import tachiyomi.domain.home.HomeRowType
import tachiyomi.domain.home.TagScore

/** A row the user's habits point to, offered on the Edit screen. */
sealed interface HomeSuggestion {
    val spec: HomeRowSpec
    val sourceName: String

    data class Tag(
        override val spec: HomeRowSpec,
        override val sourceName: String,
        val tag: String,
        val filtersJson: String,
    ) : HomeSuggestion

    data class Author(
        override val spec: HomeRowSpec,
        override val sourceName: String,
        val name: String,
        val titleCount: Int,
    ) : HomeSuggestion
}

@Inject
class HomeHabits(
    private val store: HomeStore,
    private val sources: HomeSources,
    private val loader: HomeLoader,
) {

    /** @param shown the keys of the rows already on Home. */
    suspend fun suggestions(shown: Set<String>): List<HomeSuggestion> {
        val index = HomeIndex(store.titles())
        val stored = store.rows()
        val taken = shown + stored.map { it.key }
        val searches = store.savedSearches()
        val addedSearches = stored.filter { !it.hidden }.mapNotNull { it.savedSearch }.toSet()
        val tagRows = searches.filter { it.id in addedSearches }
            .mapTo(HashSet()) { it.source to TagScore.normalize(it.name) }

        val adult = sources.AdultFilter()
        val titlesShown = index.visible.filterNot { adult.hides(it.isAnime, it.source, it.genres) }

        val tags = titlesShown.groupBy { it.source }.flatMap { (sourceId, titles) ->
            val suggestions = TagScore.suggest(
                read = titles.filter { it.lastRead > 0 }.map { it.genres },
                stored = titles.map { it.genres },
            )
            if (suggestions.isEmpty()) return@flatMap emptyList()
            val source = sources.get(sourceId)?.takeIf(sources::isShown) ?: return@flatMap emptyList()
            suggestions
                .filter { HomeRowKeys.of(HomeRowType.TAG, sourceId, person = it.tag) !in taken }
                .filter { (sourceId to TagScore.normalize(it.tag)) !in tagRows }
                .take(TAGS_PER_SOURCE)
                .mapNotNull { suggestion ->
                    // Without a genre filter in the extension there is no search to make of it
                    val filters = sources.genreFilters(source, suggestion.tag) ?: return@mapNotNull null
                    val spec = HomeRowKeys.spec(HomeRowType.TAG, sourceId, person = suggestion.tag)
                    suggestion.score to HomeSuggestion.Tag(spec, source.name, suggestion.tag, filters)
                }
        }.sortedByDescending { it.first }.map { it.second }.take(MAX_TAGS)

        val authors = loader.people(titlesShown).mapNotNull { person ->
            val spec = HomeRowKeys.spec(HomeRowType.PINNED_AUTHOR, person.source, person = person.name)
            if (spec.key in taken) return@mapNotNull null
            val source = sources.get(person.source)?.takeIf(sources::isShown) ?: return@mapNotNull null
            HomeSuggestion.Author(spec, source.name, person.name, person.titleCount)
        }.take(MAX_AUTHORS)

        return authors + tags
    }

    suspend fun accept(suggestion: HomeSuggestion) {
        when (suggestion) {
            is HomeSuggestion.Tag -> {
                val search = store.savedSearchId(suggestion.spec.source, suggestion.tag, null, suggestion.filtersJson)
                store.add(HomeRowType.SEARCH, suggestion.spec.source, search)
            }

            is HomeSuggestion.Author ->
                store.add(HomeRowType.PINNED_AUTHOR, suggestion.spec.source, person = suggestion.name)
        }
    }

    suspend fun dismiss(suggestion: HomeSuggestion) {
        store.save(listOf(suggestion.spec.copy(hidden = true)))
    }

    private companion object {
        const val TAGS_PER_SOURCE = 2
        const val MAX_TAGS = 3
        const val MAX_AUTHORS = 2
    }
}
