package eu.kanade.tachiyomi.ui.home.rows

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import kotlinx.coroutines.flow.first
import tachiyomi.data.home.HomeRowItem
import tachiyomi.data.home.HomeStore
import tachiyomi.domain.entries.anime.repository.AnimeRelationRepository
import tachiyomi.domain.history.anime.interactor.GetAnimeHistory
import tachiyomi.domain.history.anime.interactor.GetNextEpisodes
import tachiyomi.domain.history.anime.model.AnimeHistoryEntry
import tachiyomi.domain.history.manga.interactor.GetMangaHistory
import tachiyomi.domain.history.manga.interactor.GetNextChapters
import tachiyomi.domain.history.manga.model.MangaHistoryEntry
import tachiyomi.domain.home.AuthorRule
import tachiyomi.domain.home.BecauseCandidate
import tachiyomi.domain.home.BecauseMix
import tachiyomi.domain.home.ContinueChoice
import tachiyomi.domain.home.HistoryItem
import tachiyomi.domain.home.HomeIndex
import tachiyomi.domain.home.HomeRowKeys
import tachiyomi.domain.home.HomeRowOrder
import tachiyomi.domain.home.HomeRowSpec
import tachiyomi.domain.home.HomeRowType
import tachiyomi.domain.home.HomeTitle
import tachiyomi.domain.home.PersonCandidate
import tachiyomi.domain.home.ReadCredits
import tachiyomi.domain.related.model.RelatedKind
import tachiyomi.domain.related.model.RelatedMedia
import tachiyomi.domain.related.repository.AnimeRelatedTitlesRepository
import tachiyomi.domain.related.repository.MangaRelatedTitlesRepository

/**
 * Builds Home from what is stored. It sends nothing to any website: extension rows come from the covers saved last
 * time, and "because you read" from what the entry screens saved.
 */
@Inject
class HomeLoader(
    private val store: HomeStore,
    private val sources: HomeSources,
    private val getMangaHistory: GetMangaHistory,
    private val getAnimeHistory: GetAnimeHistory,
    private val getNextChapters: GetNextChapters,
    private val getNextEpisodes: GetNextEpisodes,
    private val mangaRelated: MangaRelatedTitlesRepository,
    private val animeRelated: AnimeRelatedTitlesRepository,
    private val animeRelations: AnimeRelationRepository,
) {

    suspend fun load(
        stored: List<HomeRowSpec>,
        items: Map<String, List<HomeRowItem>>,
        fetches: Map<String, Long>,
    ): HomeContent {
        val index = HomeIndex(store.titles())
        // The history queries already leave the secret categories out
        val mangaHistory = getMangaHistory.subscribeEntries("").first()
        val animeHistory = getAnimeHistory.subscribeEntries("").first()

        val banner = banner(mangaHistory, animeHistory)
        val because = because(index)
        val authors = authorRows(index, stored, items, fetches)

        val automatic = buildList {
            add(HomeRowKeys.spec(HomeRowType.CONTINUE))
            add(HomeRowKeys.spec(HomeRowType.BECAUSE))
            authors.forEach { add(HomeRowKeys.spec(HomeRowType.AUTHOR, it.source, person = it.name)) }
        }
        val searches = store.savedSearches().associateBy { it.id }
        val rows = HomeRowOrder.order(automatic, stored).mapNotNull { spec ->
            when (spec.type) {
                HomeRowType.CONTINUE -> HomeRow(spec).takeIf { banner != null }

                HomeRowType.BECAUSE -> because?.copy(spec = spec)

                HomeRowType.TAG -> null

                else -> {
                    val source = sources.get(spec.source)?.takeIf(sources::isShown) ?: return@mapNotNull null
                    val search = spec.savedSearch?.let { searches[it] ?: return@mapNotNull null }
                    val cards = items[spec.key]?.let { cached ->
                        cardsOf(index, source, cached, excludeLibrary = spec.type.isAuthor)
                    } ?: emptyList<HomeCard>().takeIf { spec.key in fetches }
                    // Nothing to show: the row hides itself until a later look finds something
                    HomeRow(spec, sourceName = source.name, savedSearchName = search?.name, cards = cards)
                        .takeIf { cards == null || cards.isNotEmpty() || isStale(spec, fetches) }
                        ?.let { if (cards?.isEmpty() == true) it.copy(cards = null) else it }
                }
            }
        }
        return HomeContent(banner, rows)
    }

    fun isStale(spec: HomeRowSpec, fetches: Map<String, Long>, now: Long = System.currentTimeMillis()): Boolean {
        val fetchedAt = fetches[spec.key] ?: return true
        return now - fetchedAt >= if (spec.type.isAuthor) AUTHOR_TTL else ROW_TTL
    }

    private fun cardsOf(
        index: HomeIndex,
        source: HomeSources.Source,
        items: List<HomeRowItem>,
        excludeLibrary: Boolean,
    ): List<HomeCard> = items
        .filterNot { index.isSecret(source.isAnime, it.title, source.id, it.url) }
        .filterNot { excludeLibrary && index.isInLibrary(source.isAnime, it.title, source.id, it.url) }
        .map { HomeCard(it.title, source.isAnime, it.coverUrl, source = source.id, url = it.url) }

    private suspend fun banner(manga: List<MangaHistoryEntry>, anime: List<AnimeHistoryEntry>): HomeBanner? {
        val mangaByChapter = manga.associateBy { it.chapterId }
        val animeByEpisode = anime.associateBy { it.episodeId }
        val history = manga.map { HistoryItem(false, it.mangaId, it.chapterId, it.readAt.time, it.chapterRead) } +
            anime.map { HistoryItem(true, it.animeId, it.episodeId, it.seenAt.time, it.episodeSeen) }

        val target = ContinueChoice.choose(history) { item ->
            if (item.isAnime) {
                getNextEpisodes.await(item.entryId, item.itemId, onlyUnseen = false).firstOrNull()?.id
            } else {
                getNextChapters.await(item.entryId, item.itemId, onlyUnread = false).firstOrNull()?.id
            }
        } ?: return null

        val id = target.history.entryId
        return if (target.history.isAnime) {
            val last = animeByEpisode.getValue(target.history.itemId)
            val episode = getNextEpisodes.await(id, onlyUnseen = false).firstOrNull { it.id == target.itemId }
                ?: return null
            val minutes = ContinueChoice.minutesLeft(episode.lastSecondSeen, episode.totalSeconds)
            HomeBanner(
                isAnime = true,
                isNovel = false,
                entryId = id,
                itemId = episode.id,
                title = last.title,
                itemName = episode.name,
                itemNumber = episode.episodeNumber,
                cover = last.coverData,
                minutesLeft = minutes,
                progress = minutes?.let { episode.lastSecondSeen.toFloat() / episode.totalSeconds },
            )
        } else {
            val last = mangaByChapter.getValue(target.history.itemId)
            val chapter = getNextChapters.await(id, onlyUnread = false).firstOrNull { it.id == target.itemId }
                ?: return null
            val isNovel = LnReaderNovelSource.isLnReaderId(last.coverData.sourceId)
            HomeBanner(
                isAnime = false,
                isNovel = isNovel,
                entryId = id,
                itemId = chapter.id,
                title = last.title,
                itemName = chapter.name,
                itemNumber = chapter.chapterNumber,
                cover = last.coverData,
                // A novel saves a paragraph, not a page
                page = (chapter.lastPageRead + 1).takeIf { chapter.lastPageRead > 0 && !chapter.read && !isNovel },
            )
        }
    }

    /** The row about the latest title read or watched that has something saved to offer. */
    private suspend fun because(index: HomeIndex): HomeRow? {
        val recent = index.visible.filter { it.lastRead > 0 }.sortedByDescending { it.lastRead }.take(BECAUSE_TRIES)
        for (entry in recent) {
            val cards = becauseCards(index, entry)
            if (cards.isNotEmpty()) {
                return HomeRow(
                    spec = HomeRowKeys.spec(HomeRowType.BECAUSE),
                    becauseTitle = entry.title,
                    becauseIsAnime = entry.isAnime,
                    cards = cards,
                )
            }
        }
        return null
    }

    private suspend fun becauseCards(index: HomeIndex, entry: HomeTitle): List<HomeCard> {
        val source = sources.get(entry.source)
        if (source != null && !sources.isShown(source)) return emptyList()

        val related = if (entry.isAnime) animeRelated.read(entry.id) else mangaRelated.read(entry.id)
        val candidates = buildList {
            // What the extension itself relates comes first, it opens straight in the extension
            if (entry.isAnime) addAll(relationCandidates(entry))
            (related.chain + related.sideStories + related.adaptations).forEach { add(candidate(index, it)) }
            store.suggestions(entry.isAnime, entry.id).forEach {
                add(
                    BecauseCandidate(
                        HomeCard(it.title, entry.isAnime, it.coverUrl, source = it.source, url = it.url),
                        it.title,
                        RelatedKind.RECOMMENDATION,
                    ),
                )
            }
            related.recommendations.forEach { add(candidate(index, it)) }
        }

        return BecauseMix.mix(
            entryTitle = entry.title,
            candidates = candidates.filterNot { it.item.coverUrl == ADULT },
            isDone = { index.isDone(it.item.isAnime, it.title) },
            isExcluded = {
                val card = it.item
                index.isInLibrary(card.isAnime, card.title, card.source, card.url) ||
                    index.isSecret(card.isAnime, card.title, card.source, card.url)
            },
            limit = BECAUSE_SIZE,
        )
            .map { it.item.copy(label = it.label) }
            .filter { card -> card.source?.let { sources.get(it) }?.let(sources::isShown) != false }
    }

    private suspend fun relationCandidates(entry: HomeTitle): List<BecauseCandidate<HomeCard>> {
        return animeRelations.subscribeRelatedAnime(entry.id).first().flatMap { group ->
            val inOrder = group.orderEntries(listOf(entry.title))
            group.anime.map { anime ->
                val kind = when {
                    anime !in inOrder -> RelatedKind.RECOMMENDATION
                    group.isGeneric -> RelatedKind.SIDE_STORY
                    else -> BecauseMix.kindOfRelationName(group.name)
                }
                val card = HomeCard(
                    anime.title,
                    true,
                    anime.thumbnailUrl,
                    entryId = anime.id,
                    source = anime.source,
                    url = anime.url,
                )
                BecauseCandidate(card, anime.title, kind)
            }
        }
    }

    private fun candidate(index: HomeIndex, media: RelatedMedia): BecauseCandidate<HomeCard> {
        val known = index.known(media.isAnime, media.title)
        val card = HomeCard(
            title = media.title,
            isAnime = media.isAnime,
            coverUrl = if (media.isAdult && sources.hideNsfw) ADULT else media.coverUrl ?: known?.coverUrl,
            entryId = known?.id,
            source = known?.source,
            url = known?.url,
        )
        val id = media.externalId.takeIf { it.isNotBlank() }?.let { "${media.providerId}:$it" }
        return BecauseCandidate(card, media.title, media.kind, id)
    }

    /** At most [AuthorRule.MAX_AUTOMATIC_ROWS] people worth a row. */
    private suspend fun authorRows(
        index: HomeIndex,
        stored: List<HomeRowSpec>,
        items: Map<String, List<HomeRowItem>>,
        fetches: Map<String, Long>,
    ): List<PersonCandidate> {
        val taken = stored.filter { it.hidden || it.type == HomeRowType.PINNED_AUTHOR }.mapTo(HashSet()) { it.key }
        val chosen = mutableListOf<PersonCandidate>()
        for (person in people(index)) {
            if (chosen.size == AuthorRule.MAX_AUTOMATIC_ROWS) break
            val key = HomeRowKeys.of(HomeRowType.AUTHOR, person.source, person = person.name)
            if (key in taken) continue
            val source = sources.get(person.source)?.takeIf(sources::isShown) ?: continue
            val fetchedAt = fetches[key]
            if (fetchedAt != null) {
                val found = items[key].orEmpty()
                val age = System.currentTimeMillis() - fetchedAt
                // Found nothing a while ago: not asked again yet, and someone else gets the place
                if (found.isEmpty() && age < AUTHOR_RETRY) continue
                if (found.isNotEmpty() && age < AUTHOR_TTL && cardsOf(index, source, found, true).isEmpty()) continue
            }
            chosen += person
        }
        return chosen
    }

    fun people(index: HomeIndex): List<PersonCandidate> = AuthorRule.candidates(
        index.visible.filter { it.lastRead > 0 }.map { ReadCredits(it.source, it.author, it.artist, it.lastRead) },
    )

    private companion object {
        const val BECAUSE_TRIES = 5
        const val BECAUSE_SIZE = 30

        /** Marks a cover to drop because the NSFW switch hides it. */
        const val ADULT = "adult:hidden"

        const val ROW_TTL = 6 * 60 * 60 * 1000L
        const val AUTHOR_TTL = 7 * 24 * 60 * 60 * 1000L
        const val AUTHOR_RETRY = 30 * 24 * 60 * 60 * 1000L
    }
}
