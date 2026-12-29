package eu.kanade.tachiyomi.ui.home.rows

import dev.zacsweers.metro.Inject
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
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
import tachiyomi.domain.home.BecauseRows
import tachiyomi.domain.home.ContinueChoice
import tachiyomi.domain.home.ForYouCard
import tachiyomi.domain.home.ForYouLimits
import tachiyomi.domain.home.HistoryItem
import tachiyomi.domain.home.HomeAdult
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
    private val readerPreferences: ReaderPreferences,
    private val playerPreferences: PlayerPreferences,
    private val uiPreferences: UiPreferences,
) {

    suspend fun load(
        stored: List<HomeRowSpec>,
        items: Map<String, List<HomeRowItem>>,
        fetches: Map<String, Long>,
    ): HomeContent {
        val index = HomeIndex(store.titles())
        val adult = Adult(index)
        // The history queries already leave the secret categories out
        val mangaHistory = getMangaHistory.subscribeEntries("").first()
        val animeHistory = getAnimeHistory.subscribeEntries("").first()

        val banner = banner(mangaHistory, animeHistory, adult)
        val because = if (stored.any { it.key == HomeRowKeys.BECAUSE && it.hidden }) {
            emptyList()
        } else {
            because(index, stored, adult)
        }
        val authors = authorRows(index, stored, items, fetches, adult)

        val automatic = buildList {
            add(HomeRowKeys.spec(HomeRowType.CONTINUE))
            add(HomeRowKeys.spec(HomeRowType.BECAUSE))
            authors.forEach { add(HomeRowKeys.spec(HomeRowType.AUTHOR, it.source, person = it.name)) }
        }
        val searches = store.savedSearches().associateBy { it.id }
        val rows = HomeRowOrder.order(automatic, stored).mapNotNull { spec ->
            when (spec.type) {
                HomeRowType.CONTINUE -> HomeRow(spec).takeIf { banner != null }

                HomeRowType.BECAUSE -> because.firstOrNull()

                HomeRowType.TAG, HomeRowType.FOR_YOU -> null

                else -> {
                    val source = sources.get(spec.source)?.takeIf(sources::isShown) ?: return@mapNotNull null
                    val search = spec.savedSearch?.let { searches[it] ?: return@mapNotNull null }
                    val cards = items[spec.key]?.let { cached ->
                        val saved = cardsOf(index, source, cached, excludeLibrary = spec.type.isAuthor)
                        if (HomeAdult.filtersRow(spec.type)) saved.filterNot { adult.hides(it) } else saved
                    } ?: emptyList<HomeCard>().takeIf { spec.key in fetches }
                    // Nothing to show: the row hides itself until a later look finds something
                    HomeRow(spec, sourceName = source.name, savedSearchName = search?.name, cards = cards)
                        .takeIf { cards == null || cards.isNotEmpty() || isStale(spec, fetches) }
                        ?.let { if (cards?.isEmpty() == true) it.copy(cards = null) else it }
                }
            }
        }
        val page = HomeRowOrder.spread(rows, { it.spec.type == HomeRowType.BECAUSE }, because.drop(1))
        return HomeContent(banner, onlyOnce(page))
    }

    /** The adult rule applied to what is stored: genres come from the stored entry a title or cover stands for. */
    private inner class Adult(private val index: HomeIndex) {
        val filter = sources.AdultFilter()
        private val byId = index.visible.associateBy { it.isAnime to it.id }

        suspend fun hides(title: HomeTitle) = filter.hides(title.isAnime, title.source, title.genres)

        suspend fun hides(isAnime: Boolean, entryId: Long, source: Long) =
            filter.hides(isAnime, source, byId[isAnime to entryId]?.genres)

        suspend fun hides(card: HomeCard): Boolean {
            val known = card.entryId?.let { byId[card.isAnime to it] } ?: index.known(card.isAnime, card.title)
            return filter.hides(card.isAnime, card.source ?: known?.source, known?.genres)
        }

        suspend fun visible(): List<HomeTitle> = index.visible.filterNot { hides(it) }
    }

    /** A title shows once on the page, in the first row that has it. A row left with nothing goes. */
    private fun onlyOnce(rows: List<HomeRow>): List<HomeRow> {
        val shown = BecauseRows.Shown(::keys)
        return rows.mapNotNull { row ->
            val cards = row.cards
            if (cards.isNullOrEmpty()) return@mapNotNull row
            val left = shown.add(cards, if (row.grid) GRID_SIZE else Int.MAX_VALUE)
            row.copy(cards = left).takeIf { left.isNotEmpty() }
        }
    }

    private fun keys(card: HomeCard): List<String> = BecauseMix.keys(card.isAnime, card.title, card.ids) +
        listOfNotNull(
            card.entryId?.let { "${card.isAnime} entry $it" },
            card.url?.let { "${card.isAnime} url ${card.source} $it" },
        )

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

    private suspend fun banner(
        manga: List<MangaHistoryEntry>,
        anime: List<AnimeHistoryEntry>,
        adult: Adult,
    ): HomeBanner? {
        val mangaByChapter = manga.associateBy { it.chapterId }
        val animeByEpisode = anime.associateBy { it.episodeId }
        // Read or seen before, opened again and left partway
        val rereading = readerPreferences.rereadPartway.get()
        val seenFraction = playerPreferences.progressPreference().get()
        val mangaAgain = manga.filter { it.chapterRead && it.chapterId.toString() in rereading }
            .mapTo(HashSet()) { it.chapterId }
        val animeAgain = anime.filter {
            it.episodeSeen && ContinueChoice.leftPartway(it.lastSecondSeen, it.totalSeconds, seenFraction)
        }.mapTo(HashSet()) { it.episodeId }

        // Left out before choosing, so the banner falls to the next title instead of staying empty
        val history = manga.filterNot { adult.hides(false, it.mangaId, it.coverData.sourceId) }
            .map {
                val finished = it.chapterRead && it.chapterId !in mangaAgain
                HistoryItem(false, it.mangaId, it.chapterId, it.readAt.time, finished)
            } +
            anime.filterNot { adult.hides(true, it.animeId, it.coverData.sourceId) }
                .map {
                    val finished = it.episodeSeen && it.episodeId !in animeAgain
                    HistoryItem(true, it.animeId, it.episodeId, it.seenAt.time, finished)
                }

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
                .takeUnless { target.isFinished }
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
                resumeAgain = !target.isNext && episode.id in animeAgain,
                isFinished = target.isFinished,
            )
        } else {
            val last = mangaByChapter.getValue(target.history.itemId)
            val chapter = getNextChapters.await(id, onlyUnread = false).firstOrNull { it.id == target.itemId }
                ?: return null
            val isNovel = LnReaderNovelSource.isLnReaderId(last.coverData.sourceId)
            val again = !target.isNext && chapter.id in mangaAgain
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
                page = (chapter.lastPageRead + 1).takeIf {
                    chapter.lastPageRead > 0 && (!chapter.read || again) && !isNovel
                },
                resumeAgain = again,
                // The reader opens a read chapter at its start unless told the page
                resumePage = chapter.lastPageRead.toInt().takeIf { again },
                isFinished = target.isFinished,
            )
        }
    }

    /** Up to [BecauseRows.MAX_ROWS] rows, each about another series. */
    private suspend fun because(index: HomeIndex, stored: List<HomeRowSpec>, adult: Adult): List<HomeRow> {
        val hidden = stored.filter { it.type == HomeRowType.BECAUSE && it.hidden }.mapTo(HashSet()) { it.key }
        val series = BecauseRows.Series()
        val shown = BecauseRows.Shown(::keys)
        val rows = mutableListOf<HomeRow>()
        for (entry in BecauseRows.seeds(adult.visible()).take(BECAUSE_TRIES)) {
            if (rows.size == BecauseRows.MAX_ROWS) break
            val source = sources.get(entry.source)
            if (source != null && !sources.isShown(source)) continue
            if (onlyForYou(entry)) continue

            val candidates = candidates(index, entry, adult)
            val own = BecauseMix.keys(entry.isAnime, entry.title, entry.ids)
            val family = candidates
                .filter { it.kind != RelatedKind.RECOMMENDATION }
                .flatMap { BecauseMix.keys(it.isAnime, it.title, it.ids) }
            if (!series.take(own, family)) continue

            val spec = HomeRowKeys.spec(HomeRowType.BECAUSE, entry.source, person = entry.url)
            // Hidden for this title: its series stays taken, so a sibling does not bring the same row back
            if (spec.key in hidden) continue

            val visible = if (rows.isEmpty()) GRID_SIZE else BECAUSE_SIZE
            val cards = shown.add(cardsFor(index, entry, candidates, adult), visible)
            if (cards.isEmpty()) continue
            rows += HomeRow(
                spec = spec,
                becauseTitle = entry.title,
                becauseIsAnime = entry.isAnime,
                grid = rows.isEmpty(),
                cards = cards,
            )
        }
        return rows
    }

    /**
     * Whether what is saved for [entry] is only what "For you" asked for: its page was never opened, so it does not
     * make a row in the top part.
     */
    private suspend fun onlyForYou(entry: HomeTitle): Boolean =
        uiPreferences.homeForYouSeedKey(entry.isAnime, entry.id) in uiPreferences.homeForYouFetched.get() &&
            store.suggestions(entry.isAnime, entry.id).isEmpty() &&
            (!entry.isAnime || relationCandidates(entry).isEmpty())

    /**
     * The titles saved as related to [entry], best first, for a "For you" row. Nothing is left out for what may
     * change before it is shown: the library, the switches and the extension lists are checked then.
     */
    suspend fun similar(entry: HomeTitle, index: HomeIndex): List<ForYouCard> {
        val related = if (entry.isAnime) animeRelated.read(entry.id) else mangaRelated.read(entry.id)
        fun card(media: RelatedMedia): BecauseCandidate<ForYouCard> {
            val known = index.known(media.isAnime, media.title)
            val ids = setOfNotNull(media.externalId.takeIf { it.isNotBlank() }?.let { "${media.providerId}:$it" })
            val card = ForYouCard(
                title = media.title,
                isAnime = media.isAnime,
                coverUrl = media.coverUrl ?: known?.coverUrl,
                source = known?.source,
                url = known?.url,
                entryId = known?.id,
                adult = media.isAdult,
                genres = known?.genres.orEmpty(),
            )
            return BecauseCandidate(card, media.title, media.kind, ids + known?.ids.orEmpty(), media.isAnime)
        }
        fun card(isAnime: Boolean, title: String, coverUrl: String?, source: Long, url: String) =
            ForYouCard(
                title = title,
                isAnime = isAnime,
                coverUrl = coverUrl,
                source = source,
                url = url,
                genres = index.known(isAnime, title)?.genres.orEmpty(),
            )
        val candidates = buildList {
            if (entry.isAnime) {
                relationCandidates(entry).forEach {
                    val item = it.item
                    val found = card(true, item.title, item.coverUrl, item.source!!, item.url!!)
                    add(BecauseCandidate(found.copy(entryId = item.entryId), it.title, it.kind, isAnime = true))
                }
            }
            (related.chain + related.sideStories + related.adaptations).forEach { add(card(it)) }
            store.suggestions(entry.isAnime, entry.id).forEach {
                val found = card(entry.isAnime, it.title, it.coverUrl, it.source, it.url)
                add(BecauseCandidate(found, it.title, RelatedKind.RECOMMENDATION, isAnime = entry.isAnime))
            }
            related.recommendations.forEach { add(card(it)) }
        }
        return BecauseMix.mix(
            entryTitle = entry.title,
            candidates = candidates,
            isDone = { index.isDone(it.item.isAnime, it.title, it.ids) },
            isExcluded = { false },
            limit = ForYouLimits.MAX_CARDS,
            entryIsAnime = entry.isAnime,
            entryIds = entry.ids,
        ).map { it.item.copy(label = it.label) }
    }

    /** Everything saved as related to [entry], also what will not be shown. */
    private suspend fun candidates(
        index: HomeIndex,
        entry: HomeTitle,
        adult: Adult,
    ): List<BecauseCandidate<HomeCard>> {
        val related = if (entry.isAnime) animeRelated.read(entry.id) else mangaRelated.read(entry.id)
        return buildList {
            // What the extension itself relates comes first, it opens straight in the extension
            if (entry.isAnime) addAll(relationCandidates(entry))
            (related.chain + related.sideStories + related.adaptations).forEach { add(candidate(index, it, adult)) }
            store.suggestions(entry.isAnime, entry.id).forEach {
                add(
                    BecauseCandidate(
                        HomeCard(it.title, entry.isAnime, it.coverUrl, source = it.source, url = it.url),
                        it.title,
                        RelatedKind.RECOMMENDATION,
                        isAnime = entry.isAnime,
                    ),
                )
            }
            related.recommendations.forEach { add(candidate(index, it, adult)) }
        }
    }

    private suspend fun cardsFor(
        index: HomeIndex,
        entry: HomeTitle,
        candidates: List<BecauseCandidate<HomeCard>>,
        adult: Adult,
    ): List<HomeCard> = BecauseMix.mix(
        entryTitle = entry.title,
        candidates = candidates.filterNot { it.item.coverUrl == ADULT || adult.hides(it.item) },
        isDone = { index.isDone(it.item.isAnime, it.title, it.item.ids) },
        isExcluded = {
            val card = it.item
            index.isInLibrary(card.isAnime, card.title, card.source, card.url, card.ids) ||
                index.isSecret(card.isAnime, card.title, card.source, card.url, card.ids)
        },
        limit = BECAUSE_SIZE,
        entryIsAnime = entry.isAnime,
        entryIds = entry.ids,
    )
        .map { it.item.copy(label = it.label) }
        .filter { card -> card.source?.let { sources.get(it) }?.let(sources::isShown) != false }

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
                BecauseCandidate(card, anime.title, kind, isAnime = true)
            }
        }
    }

    private fun candidate(index: HomeIndex, media: RelatedMedia, adult: Adult): BecauseCandidate<HomeCard> {
        val known = index.known(media.isAnime, media.title)
        val ids = setOfNotNull(media.externalId.takeIf { it.isNotBlank() }?.let { "${media.providerId}:$it" }) +
            known?.ids.orEmpty()
        val adultHidden = media.isAdult && (sources.hideNsfw || !adult.filter.showAdult)
        val card = HomeCard(
            title = media.title,
            isAnime = media.isAnime,
            coverUrl = if (adultHidden) ADULT else media.coverUrl ?: known?.coverUrl,
            entryId = known?.id,
            source = known?.source,
            url = known?.url,
            ids = ids,
        )
        return BecauseCandidate(card, media.title, media.kind, ids, media.isAnime)
    }

    /** At most [AuthorRule.MAX_AUTOMATIC_ROWS] people worth a row. */
    private suspend fun authorRows(
        index: HomeIndex,
        stored: List<HomeRowSpec>,
        items: Map<String, List<HomeRowItem>>,
        fetches: Map<String, Long>,
        adult: Adult,
    ): List<PersonCandidate> {
        val taken = stored.filter { it.hidden || it.type == HomeRowType.PINNED_AUTHOR }.mapTo(HashSet()) { it.key }
        val chosen = mutableListOf<PersonCandidate>()
        for (person in people(adult.visible())) {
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
                val fresh = found.isNotEmpty() && age < AUTHOR_TTL
                if (fresh && cardsOf(index, source, found, true).all { adult.hides(it) }) continue
            }
            chosen += person
        }
        return chosen
    }

    fun people(titles: List<HomeTitle>): List<PersonCandidate> = AuthorRule.candidates(
        titles.filter {
            it.lastRead > 0 || (it.favorite && it.started)
        }.map { ReadCredits(it.source, it.author, it.artist, it.lastRead) },
    )

    private companion object {
        const val BECAUSE_TRIES = 60
        const val GRID_SIZE = 6
        const val BECAUSE_SIZE = 30

        /** Marks a cover to drop because the NSFW switch hides it. */
        const val ADULT = "adult:hidden"

        const val ROW_TTL = 6 * 60 * 60 * 1000L
        const val AUTHOR_TTL = 7 * 24 * 60 * 60 * 1000L
        const val AUTHOR_RETRY = 30 * 24 * 60 * 60 * 1000L
    }
}
