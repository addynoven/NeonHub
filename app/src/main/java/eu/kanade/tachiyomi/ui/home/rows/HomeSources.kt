package eu.kanade.tachiyomi.ui.home.rows

import dev.zacsweers.metro.Inject
import eu.kanade.domain.related.GenreFilterMapper
import eu.kanade.domain.related.RelatedProviderSetup
import eu.kanade.domain.source.isNsfwVisible
import eu.kanade.domain.source.manga.interactor.GetEnabledMangaSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.browse.FeedSource
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.anime.isNsfw
import eu.kanade.tachiyomi.source.manga.isNsfw
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.novel.LocalNovelSource
import eu.kanade.tachiyomi.source.novel.NovelSource
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.MangaFilterSerializer
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.data.home.HomeRowItem
import tachiyomi.domain.home.AuthorRule
import tachiyomi.domain.home.AuthorSearchMode
import tachiyomi.domain.home.HomeAdult
import tachiyomi.domain.home.HomeIndex
import tachiyomi.domain.home.HomeRowType
import tachiyomi.domain.home.HomeTitle
import tachiyomi.domain.source.anime.model.SavedSearch
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.source.local.entries.manga.isLocal
import xyz.nulldev.ts.api.http.serializer.FilterSerializer

/** One search result of an extension, with the people it names, if it does. */
data class HomeResult(val item: HomeRowItem, val credits: List<String>?, val genres: List<String> = emptyList())

/** What Home asks of the extensions. Every request goes through the one [RelatedProviderSetup.sourceGate]. */
@Inject
class HomeSources(
    private val animeSourceManager: AnimeSourceManager,
    private val mangaSourceManager: MangaSourceManager,
    private val animeExtensionManager: AnimeExtensionManager,
    private val mangaExtensionManager: MangaExtensionManager,
    private val getEnabledMangaSources: GetEnabledMangaSources,
    private val sourcePreferences: SourcePreferences,
    private val uiPreferences: UiPreferences,
) {

    class Source(
        val id: Long,
        val name: String,
        val anime: AnimeCatalogueSource?,
        val manga: CatalogueSource?,
        val isNsfw: Boolean,
    ) {
        val isAnime get() = anime != null
        val supportsLatest get() = anime?.supportsLatest ?: manga!!.supportsLatest
    }

    /** The installed extension with this id, `null` when it is not installed. */
    suspend fun get(id: Long): Source? {
        animeSourceManager.isInitialized.first { it }
        val anime = animeSourceManager.get(id) as? AnimeCatalogueSource
        if (anime != null) {
            return Source(id, anime.name, anime, null, anime.isNsfw(animeExtensionManager))
        }
        val manga = mangaSourceManager.get(id) as? CatalogueSource ?: return null
        return Source(id, manga.name, null, manga, manga.isNsfw(mangaExtensionManager))
    }

    /** Whether the NSFW switch of Browse lets this source be shown. */
    fun isShown(source: Source): Boolean = isNsfwVisible(source.isNsfw, sourcePreferences.hideNsfwSource.get())

    val hideNsfw: Boolean
        get() = sourcePreferences.hideNsfwSource.get()

    /** The adult rule of Home, for one build of it: each source is looked up once. */
    inner class AdultFilter {
        val showAdult = uiPreferences.showHomeAdult.get()

        /** Whether the source is marked NSFW, and its name. */
        private val known = HashMap<Pair<Boolean, Long>, Pair<Boolean, String>>()

        suspend fun hides(isAnime: Boolean, source: Long?, genres: List<String>?): Boolean {
            if (showAdult) return false
            val (nsfw, name) = source?.let { id ->
                known.getOrPut(isAnime to id) {
                    get(id)?.let { it.isNsfw to it.name }
                        // Not installed any more: its stored name still tells
                        ?: (
                            false to if (isAnime) {
                                animeSourceManager.getOrStub(id).name
                            } else {
                                mangaSourceManager.getOrStub(id).name
                            }
                            )
                }
            } ?: (false to null)
            return HomeAdult.hides(showAdult, nsfw, name, genres)
        }
    }

    /** The extensions a row can be added for, pinned first. */
    suspend fun addable(): List<FeedSource> {
        animeSourceManager.isInitialized.first { it }
        val languages = sourcePreferences.enabledLanguages.get()
        val disabled = sourcePreferences.disabledAnimeSources.get()
        val anime = animeSourceManager.getVisibleCatalogueSources()
            .filter { it.lang in languages && it.id.toString() !in disabled }
            .filter { isNsfwVisible(it.isNsfw(animeExtensionManager), hideNsfw) }
            .map(FeedSource::Anime)
        val manga = getEnabledMangaSources.subscribe().first()
            .distinctBy { it.id }
            .mapNotNull { mangaSourceManager.get(it.id) as? CatalogueSource }
            .filterNot { it.isLocal() || it is LocalNovelSource }
            .filter { isNsfwVisible(it.isNsfw(mangaExtensionManager), hideNsfw) }
            .map(FeedSource::Manga)
        val pinned = sourcePreferences.pinnedAnimeSources.get() + sourcePreferences.pinnedMangaSources.get()
        return (anime + manga)
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            .sortedBy { it.id.toString() !in pinned }
    }

    fun isNovel(source: Source): Boolean = source.manga is NovelSource

    /** The first page of a Popular, Latest or saved search row. */
    suspend fun row(source: Source, type: HomeRowType, search: SavedSearch?): List<HomeRowItem> = gated(source) {
        val latest = type == HomeRowType.LATEST && source.supportsLatest
        if (source.anime != null) {
            val page = when {
                search != null -> source.anime.getSearchAnime(1, search.query.orEmpty(), animeFilters(source, search))
                latest -> source.anime.getLatestUpdates(1)
                else -> source.anime.getPopularAnime(1)
            }
            page.animes.map { HomeRowItem(it.url, it.title, it.thumbnail_url) }
        } else {
            val manga = source.manga!!
            val page = when {
                search != null -> manga.getSearchManga(1, search.query.orEmpty(), mangaFilters(source, search))
                latest -> manga.getLatestUpdates(1)
                else -> manga.getPopularManga(1)
            }
            page.mangas.map { HomeRowItem(it.url, it.title, it.thumbnail_url) }
        }
    }.distinctBy { it.url }.take(ROW_SIZE)

    /** Which of the extension's own filters take a person's name. */
    suspend fun authorModes(source: Source): Pair<Boolean, Boolean> = withIOContext {
        val names = runCatching {
            if (source.anime != null) {
                animeTextFilters(source.anime.getFilterList()).map { it.name }
            } else {
                mangaTextFilters(source.manga!!.getFilterList()).map { it.name }
            }
        }.getOrDefault(emptyList())
        names.any(AUTHOR_FILTER::containsMatchIn) to names.any(ARTIST_FILTER::containsMatchIn)
    }

    /** Looks for [person] in this one extension. */
    suspend fun byPerson(source: Source, person: String, mode: AuthorSearchMode): List<HomeResult> = gated(source) {
        val query = if (mode == AuthorSearchMode.TEXT) person else ""
        val pattern = if (mode == AuthorSearchMode.ARTIST_FILTER) ARTIST_FILTER else AUTHOR_FILTER
        if (source.anime != null) {
            val filters = if (mode == AuthorSearchMode.TEXT) AnimeFilterList() else source.anime.getFilterList()
            if (mode != AuthorSearchMode.TEXT) {
                animeTextFilters(filters).first { pattern.containsMatchIn(it.name) }.state = person
            }
            source.anime.getSearchAnime(1, query, filters).animes.map {
                result(it.url, it.title, it.thumbnail_url, it.author, it.artist, it.getGenres())
            }
        } else {
            val manga = source.manga!!
            val filters = if (mode == AuthorSearchMode.TEXT) FilterList() else manga.getFilterList()
            if (mode != AuthorSearchMode.TEXT) {
                mangaTextFilters(filters).first { pattern.containsMatchIn(it.name) }.state = person
            }
            manga.getSearchManga(1, query, filters).mangas.map {
                result(it.url, it.title, it.thumbnail_url, it.author, it.artist, it.getGenres())
            }
        }
    }.distinctBy { it.item.url }.take(ROW_SIZE)

    /**
     * The first page of this extension's own genre filter set to all of [genres], `null` when its filters do not
     * have every one of them: never a text search for a genre.
     */
    suspend fun byGenres(source: Source, genres: List<String>): List<HomeResult>? {
        val filtered = withIOContext {
            runCatching {
                if (source.anime != null) {
                    val filters = source.anime.getFilterList()
                    (filters as Any).takeIf { GenreFilterMapper.apply(filters, genres) == genres.size }
                } else {
                    val filters = source.manga!!.getFilterList()
                    (filters as Any).takeIf { GenreFilterMapper.apply(filters, genres) == genres.size }
                }
            }.getOrNull()
        } ?: return null
        return gated(source) {
            if (filtered is AnimeFilterList) {
                source.anime!!.getSearchAnime(1, "", filtered).animes.map {
                    result(it.url, it.title, it.thumbnail_url, it.author, it.artist, it.getGenres())
                }
            } else {
                source.manga!!.getSearchManga(1, "", filtered as FilterList).mangas.map {
                    result(it.url, it.title, it.thumbnail_url, it.author, it.artist, it.getGenres())
                }
            }
        }.distinctBy { it.item.url }.take(ROW_SIZE)
    }

    /** A "More by" search: [known] is every stored title, to check a text search against. */
    suspend fun searchPerson(source: Source, person: String, known: List<HomeTitle>): List<HomeResult> {
        val (author, artist) = authorModes(source)
        val credited = HomeIndex(known).visible
            .filter { it.source == source.id }
            .associate { it.url to listOfNotNull(it.author, it.artist) }
        return AuthorRule.search(
            person = person,
            modes = AuthorRule.searchModes(author, artist),
            run = { mode -> byPerson(source, person, mode) },
            titleOf = { it.item.title },
            creditsOf = { result -> result.credits ?: credited[result.item.url]?.takeIf { it.isNotEmpty() } },
        )
    }

    /** Installed, not switched off in Browse and let through by the NSFW switch. */
    suspend fun isUsable(isAnime: Boolean, id: Long): Boolean {
        val disabled = if (isAnime) {
            sourcePreferences.disabledAnimeSources.get()
        } else {
            sourcePreferences.disabledMangaSources.get()
        }
        if (id.toString() in disabled) return false
        val source = get(id) ?: return false
        return source.isAnime == isAnime && isShown(source)
    }

    /**
     * The saved form of a search of this extension for [tag] with its own genre filter, `null` when it has no filter
     * that fits.
     */
    suspend fun genreFilters(source: Source, tag: String): String? = withIOContext {
        runCatching {
            val json: JsonArray = if (source.anime != null) {
                val filters = source.anime.getFilterList()
                if (GenreFilterMapper.apply(filters, listOf(tag)) == 0) return@withIOContext null
                FilterSerializer().serialize(filters)
            } else {
                val filters = source.manga!!.getFilterList()
                if (GenreFilterMapper.apply(filters, listOf(tag)) == 0) return@withIOContext null
                MangaFilterSerializer.serialize(filters)
            }
            Json.encodeToString(JsonArray.serializer(), json)
        }.getOrNull()
    }

    private suspend fun <T> gated(source: Source, block: suspend () -> T): T = withIOContext {
        RelatedProviderSetup.sourceGate.run(source.id, block)
    }

    private fun animeFilters(source: Source, search: SavedSearch): AnimeFilterList {
        val json = search.filtersJson ?: return AnimeFilterList()
        return runCatching {
            source.anime!!.getFilterList().also { FilterSerializer().deserialize(it, Json.decodeFromString(json)) }
        }.getOrElse { AnimeFilterList() }
    }

    private fun mangaFilters(source: Source, search: SavedSearch): FilterList {
        val json = search.filtersJson ?: return FilterList()
        return runCatching {
            source.manga!!.getFilterList().also { MangaFilterSerializer.deserialize(it, Json.decodeFromString(json)) }
        }.getOrElse { FilterList() }
    }

    private fun result(
        url: String,
        title: String,
        coverUrl: String?,
        author: String?,
        artist: String?,
        genres: List<String>?,
    ) = HomeResult(HomeRowItem(url, title, coverUrl), credits(author, artist), genres.orEmpty())

    private fun credits(author: String?, artist: String?): List<String>? =
        listOfNotNull(author, artist).filter { it.isNotBlank() }.ifEmpty { null }

    private fun mangaTextFilters(filters: FilterList): List<Filter.Text> = filters.flatMap { filter ->
        when (filter) {
            is Filter.Text -> listOf(filter)
            is Filter.Group<*> -> filter.state.filterIsInstance<Filter.Text>()
            else -> emptyList()
        }
    }

    private fun animeTextFilters(filters: AnimeFilterList): List<AnimeFilter.Text> = filters.flatMap { filter ->
        when (filter) {
            is AnimeFilter.Text -> listOf(filter)
            is AnimeFilter.Group<*> -> filter.state.filterIsInstance<AnimeFilter.Text>()
            else -> emptyList()
        }
    }

    private companion object {
        const val ROW_SIZE = 30
        val AUTHOR_FILTER = Regex("author|writer|autor|auteur", RegexOption.IGNORE_CASE)
        val ARTIST_FILTER = Regex("artist|illustrator|artista|artiste", RegexOption.IGNORE_CASE)
    }
}
