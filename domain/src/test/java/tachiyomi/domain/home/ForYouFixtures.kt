package tachiyomi.domain.home

const val DAY = 24 * 60 * 60 * 1000L
const val NOW = 1_000 * DAY

/** A title of the history; everything about it is invented. */
fun title(
    id: Long,
    title: String = "Story $id",
    source: Long = 1,
    isAnime: Boolean = false,
    author: String? = null,
    artist: String? = null,
    genres: List<String> = emptyList(),
    favorite: Boolean = false,
    secret: Boolean = false,
    lastRead: Long = NOW - DAY,
    completed: Boolean = false,
    readCount: Int = 3,
    url: String = "/title/$id",
) = HomeTitle(
    isAnime = isAnime,
    id = id,
    source = source,
    url = url,
    title = title,
    author = author,
    artist = artist,
    genres = genres,
    coverUrl = null,
    favorite = favorite,
    secret = secret,
    lastRead = lastRead,
    completed = completed,
    started = lastRead > 0,
    readCount = if (lastRead > 0) readCount else 0,
)

fun card(name: String, source: Long = 1, isAnime: Boolean = false, url: String = "/found/$name") =
    ForYouCard(title = name, isAnime = isAnime, coverUrl = null, source = source, url = url)

fun cards(prefix: String, count: Int = 8, source: Long = 1) = List(count) { card("$prefix $it", source) }
