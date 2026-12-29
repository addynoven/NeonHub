package tachiyomi.domain.home

import tachiyomi.domain.related.TitleMatcher
import kotlin.math.ln
import kotlin.math.pow

/** Chooses the rows the reading history points to. Plain work on lists, to be run off the main thread. */
object ForYouCandidates {

    /** A person with this many read titles in one extension gets a row. */
    const val MIN_PERSON_TITLES = 2

    /** A genre on a larger share of the stored titles than this says nothing about taste. */
    const val MAX_GENRE_SHARE = 0.7

    /** A title untouched for this long counts as left halfway. */
    const val HALFWAY_AGE = 60 * 24 * 60 * 60 * 1000L

    const val HALFWAY_KEY = "halfway"

    private const val GENRES_PER_SOURCE = 3
    private const val PAIRS_PER_SOURCE = 2

    /** How many of a genre's reads the other genre of a pair has to share. */
    private const val PAIR_SHARE = 0.5

    private const val MAX_SEEDS = 100

    private const val HALF_LIFE = 90.0 * 24 * 60 * 60 * 1000

    /** How long ago a title without history, as after a tracker import, counts as read. */
    private const val UNKNOWN_AGE = 365L * 24 * 60 * 60 * 1000

    /** @param titles the titles that may count as taste; the secret ones are left out here. */
    fun build(titles: List<HomeTitle>, now: Long): List<ForYouCandidate> {
        val open = titles.filterNot { it.secret }
        val read = open.filter { it.lastRead > 0 || (it.favorite && it.started) }
        return people(read, now) + genres(open, read, now) + because(read, now) + listOfNotNull(halfway(open, now))
    }

    fun isHalfway(title: HomeTitle, now: Long): Boolean =
        title.lastRead > 0 && !title.completed && now - title.lastRead >= HALFWAY_AGE

    /** Near 1.5 for something read today, near 0.5 for something read long ago. */
    private fun recency(title: HomeTitle, now: Long): Double {
        val age = if (title.lastRead > 0) (now - title.lastRead).coerceAtLeast(0) else UNKNOWN_AGE
        return 0.5 + 0.5.pow(age / HALF_LIFE)
    }

    private fun people(read: List<HomeTitle>, now: Long): List<ForYouCandidate> =
        read.groupBy { it.isAnime }.flatMap { (isAnime, titles) ->
            val strength = HashMap<Pair<Long, String>, Double>()
            titles.forEach { title ->
                val recency = recency(title, now)
                (AuthorRule.names(title.author) + AuthorRule.names(title.artist))
                    .map(AuthorRule::normalizeName)
                    .distinct()
                    .forEach { strength.merge(title.source to it, recency, Double::plus) }
            }
            val credits = titles.map { ReadCredits(it.source, it.author, it.artist, it.lastRead) }
            AuthorRule.candidates(credits, MIN_PERSON_TITLES).map { person ->
                ForYouCandidate(
                    kind = if (person.isWriter) ForYouKind.AUTHOR else ForYouKind.ARTIST,
                    isAnime = isAnime,
                    source = person.source,
                    topKey = HomeRowKeys.of(HomeRowType.AUTHOR, person.source, person = person.name),
                    names = listOf(person.name),
                    readCount = person.titleCount,
                    strength = strength[person.source to AuthorRule.normalizeName(person.name)] ?: 0.0,
                )
            }
        }

    private class Genre(val key: String, val titles: Set<Long>, val strength: Double)

    private fun genres(open: List<HomeTitle>, read: List<HomeTitle>, now: Long): List<ForYouCandidate> {
        val names = HashMap<String, String>()
        fun tags(title: HomeTitle): Set<String> = title.genres.mapNotNullTo(HashSet()) { genre ->
            TagScore.normalize(genre).takeIf { it.isNotEmpty() }?.also { names.putIfAbsent(it, genre.trim()) }
        }
        return read.groupBy { it.isAnime }.flatMap { (isAnime, readTitles) ->
            val stored = open.filter { it.isAnime == isAnime }.map(::tags).filter { it.isNotEmpty() }
            if (stored.size < TagScore.MIN_STORED_TITLES) return@flatMap emptyList()
            val storedCounts = stored.flatten().groupingBy { it }.eachCount()

            readTitles.groupBy { it.source }.flatMap inSource@{ (source, titles) ->
                val byTag = HashMap<String, MutableList<HomeTitle>>()
                titles.forEach { title -> tags(title).forEach { byTag.getOrPut(it) { mutableListOf() } += title } }
                val chosen = byTag.mapNotNull { (tag, with) ->
                    val share = (storedCounts[tag] ?: 0).toDouble() / stored.size
                    if (with.size < TagScore.MIN_TAG_READS || share > MAX_GENRE_SHARE) return@mapNotNull null
                    val strength = with.sumOf { recency(it, now) } * ln(1 / share.coerceAtLeast(1.0 / stored.size))
                    Genre(tag, with.mapTo(HashSet()) { it.id }, strength)
                }.sortedWith(compareByDescending<Genre> { it.strength }.thenBy { it.key })

                fun candidate(genres: List<Genre>, count: Int, strength: Double): ForYouCandidate {
                    val tagged = genres.map { names.getValue(it.key) }
                    return ForYouCandidate(
                        kind = ForYouKind.GENRE,
                        isAnime = isAnime,
                        source = source,
                        topKey = HomeRowKeys.of(
                            HomeRowType.TAG,
                            source,
                            person = genres.map { it.key }.sorted().joinToString("+"),
                        ),
                        names = tagged,
                        readCount = count,
                        strength = strength,
                    )
                }

                val pairs = chosen.asSequence().flatMapIndexed { index, first ->
                    chosen.asSequence().drop(index + 1).mapNotNull { second ->
                        val both = first.titles.count { it in second.titles }
                        val smaller = minOf(first.titles.size, second.titles.size)
                        if (both < TagScore.MIN_TAG_READS || both < smaller * PAIR_SHARE) return@mapNotNull null
                        candidate(listOf(first, second), both, (first.strength + second.strength) / 2)
                    }
                }.sortedByDescending { it.strength }.take(PAIRS_PER_SOURCE).toList()

                chosen.take(GENRES_PER_SOURCE).map { candidate(listOf(it), it.titles.size, it.strength) } + pairs
            }
        }
    }

    private fun because(read: List<HomeTitle>, now: Long): List<ForYouCandidate> =
        read.map { it to ln(2.0 + it.readCount) * recency(it, now) }
            .sortedByDescending { it.second }
            // The same work kept from two extensions is one seed
            .distinctBy { (title, _) -> title.isAnime to TitleMatcher.normalize(DisplayTitle.of(title.title)) }
            .take(MAX_SEEDS)
            .map { (title, strength) ->
                ForYouCandidate(
                    kind = ForYouKind.BECAUSE,
                    isAnime = title.isAnime,
                    source = title.source,
                    topKey = HomeRowKeys.of(HomeRowType.BECAUSE, title.source, person = title.url),
                    seed = title,
                    readCount = title.readCount,
                    strength = strength,
                )
            }

    private fun halfway(open: List<HomeTitle>, now: Long): ForYouCandidate? {
        val count = open.count { isHalfway(it, now) }
        if (count < ForYouLimits.MIN_CARDS) return null
        return ForYouCandidate(ForYouKind.HALFWAY, false, 0, HALFWAY_KEY, readCount = count, strength = 1.0)
    }
}
