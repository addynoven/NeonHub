package tachiyomi.domain.home

import tachiyomi.domain.related.TitleMatcher

/**
 * A title the app has stored, with what Home needs to know about it.
 *
 * @property secret whether it is in a secret category (for anime, also through its parent).
 * @property lastRead when it was last read or watched, 0 for never.
 */
data class HomeTitle(
    val isAnime: Boolean,
    val id: Long,
    val source: Long,
    val url: String,
    val title: String,
    val author: String?,
    val artist: String?,
    val genres: List<String>,
    val coverUrl: String?,
    val favorite: Boolean,
    val secret: Boolean,
    val lastRead: Long,
    val completed: Boolean,
    /** Whether any of it was read or watched, also without history, as after a tracker import. */
    val started: Boolean = false,
    /** Whether related titles or suggestions are saved for it. */
    val hasRelated: Boolean = false,
    /** The tracker score, 0 to 10, 0 for none. */
    val score: Double = 0.0,
    val finishDate: Long = 0,
    /** The names services know it by, each "service:id". */
    val ids: Set<String> = emptySet(),
    /** How many chapters or episodes of it are read or seen. */
    val readCount: Int = 0,
)

/**
 * The stored titles seen the three ways a result from anywhere can name one: by id, by its url in an extension, and
 * by its title.
 */
class HomeIndex(titles: List<HomeTitle>) {

    /** Titles that may be shown, create rows and count as taste: everything outside the secret categories. */
    val visible: List<HomeTitle>

    private val secretKeys: Set<String>
    private val libraryKeys: Set<String>
    private val doneKeys: Set<String>
    private val byName: Map<String, HomeTitle>

    init {
        val (secret, open) = titles.partition { it.secret }
        visible = open
        secretKeys = secret.flatMapTo(HashSet(), ::keysOf)
        libraryKeys = titles.filter { it.favorite }.flatMapTo(HashSet(), ::keysOf)
        doneKeys = titles.filter { it.completed }.flatMapTo(HashSet()) { title ->
            listOf(nameKey(title.isAnime, title.title)) + title.ids.map { idKey(title.isAnime, it) }
        }
        byName = open.sortedBy { it.lastRead }.associateBy { nameKey(it.isAnime, it.title) }
    }

    /** Whether this is a title of a secret category, by url, name or service id. */
    fun isSecret(isAnime: Boolean, title: String, source: Long?, url: String?, ids: Set<String> = emptySet()): Boolean =
        secretKeys.matches(isAnime, title, source, url, ids)

    fun isInLibrary(
        isAnime: Boolean,
        title: String,
        source: Long? = null,
        url: String? = null,
        ids: Set<String> = emptySet(),
    ): Boolean = libraryKeys.matches(isAnime, title, source, url, ids)

    fun isDone(isAnime: Boolean, title: String, ids: Set<String> = emptySet()): Boolean =
        nameKey(isAnime, title) in doneKeys || ids.any { idKey(isAnime, it) in doneKeys }

    /** The stored entry of an extension with this title, the last read one first. */
    fun known(isAnime: Boolean, title: String): HomeTitle? = byName[nameKey(isAnime, title)]

    private fun Set<String>.matches(
        isAnime: Boolean,
        title: String,
        source: Long?,
        url: String?,
        ids: Set<String>,
    ): Boolean = nameKey(isAnime, title) in this ||
        (source != null && url != null && urlKey(isAnime, source, url) in this) ||
        ids.any { idKey(isAnime, it) in this }

    private fun keysOf(title: HomeTitle) =
        listOf(nameKey(title.isAnime, title.title), urlKey(title.isAnime, title.source, title.url)) +
            title.ids.map { idKey(title.isAnime, it) }

    private fun idKey(isAnime: Boolean, id: String) = "$isAnime id $id"

    private fun nameKey(isAnime: Boolean, title: String) = "$isAnime name ${TitleMatcher.normalize(title)}"

    private fun urlKey(isAnime: Boolean, source: Long, url: String) = "$isAnime url $source $url"
}
