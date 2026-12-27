package eu.kanade.tachiyomi.ui.player.subtitle

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.io.File
import java.util.Locale

/** A show or film that subtitles can be looked up for. */
data class SubtitleShow(
    val imdbId: String,
    val name: String,
    val isMovie: Boolean,
    val season: Int,
    val episode: Int,
)

@Serializable
data class OnlineSubtitle(
    val id: String,
    val url: String,
    val lang: String,
    val subtitleFileName: String = "",
    val movieReleaseName: String = "",
) {
    val release: String get() = subtitleFileName.ifBlank { movieReleaseName }.ifBlank { "Subtitle $id" }
}

/** What is playing, as far as the app knows. */
data class SubtitleRequest(
    val title: String,
    val episode: Int,
    val releaseName: String,
    val anilistId: Long? = null,
    val malId: Long? = null,
)

/**
 * Subtitle search without an account or key, using the public OpenSubtitles add-on that Stremio uses.
 * Cinemeta (also Stremio's) turns a title into an IMDb id; ani.zip does it for tracked anime.
 */
class OnlineSubtitles(private val client: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class SubtitleResponse(val subtitles: List<OnlineSubtitle> = emptyList())

    @Serializable
    private data class Meta(val id: String = "", val name: String = "")

    @Serializable
    private data class MetaResponse(val metas: List<Meta> = emptyList())

    private suspend fun get(url: String): String =
        client.newCall(GET(url)).awaitSuccess().use { it.body.string() }

    /** Shows that match [request], the most likely first. */
    suspend fun findShows(request: SubtitleRequest): List<SubtitleShow> {
        val tracked = runCatching { fromTracker(request) }.getOrNull()
        return listOfNotNull(tracked) + searchByTitle(request.title, request.episode)
            .filter { it.imdbId != tracked?.imdbId }
    }

    /** A linked AniList or MyAnimeList entry names the exact IMDb id, season and episode. */
    private suspend fun fromTracker(request: SubtitleRequest): SubtitleShow? {
        val query = when {
            request.anilistId != null -> "anilist_id=${request.anilistId}"
            request.malId != null -> "mal_id=${request.malId}"
            else -> return null
        }
        val root = json.parseToJsonElement(get("https://api.ani.zip/mappings?$query")).jsonObject
        val mappings = root["mappings"]?.jsonObject ?: return null
        val imdbId = mappings["imdb_id"]?.jsonPrimitive?.content?.takeIf { it.startsWith("tt") } ?: return null
        val entry = root["episodes"]?.jsonObject?.get(request.episode.toString())?.jsonObject
        return SubtitleShow(
            imdbId = imdbId,
            name = request.title,
            isMovie = mappings["type"]?.jsonPrimitive?.content == "MOVIE",
            season = entry?.get("seasonNumber")?.jsonPrimitive?.intOrNull ?: seasonOf(request.title),
            episode = entry?.get("episodeNumber")?.jsonPrimitive?.intOrNull ?: request.episode,
        )
    }

    suspend fun searchByTitle(title: String, episode: Int): List<SubtitleShow> {
        val wanted = cleanTitle(title)
        if (wanted.isEmpty()) return emptyList()
        val season = seasonOf(title)
        val found = listOf("series", "movie").flatMap { type ->
            val url = "https://v3-cinemeta.strem.io/catalog/".toHttpUrl().newBuilder()
                .addPathSegment(type)
                .addPathSegment("top")
                .addPathSegment("search=$wanted.json")
                .build()
                .toString()
            runCatching { json.decodeFromString<MetaResponse>(get(url)).metas }
                .getOrDefault(emptyList())
                .filter { it.id.startsWith("tt") }
                .take(SHOWS_PER_TYPE)
                .map { SubtitleShow(it.id, it.name, type == "movie", season, episode) }
        }
        // An exact name wins; otherwise keep the catalogue's order, series first
        return found.sortedByDescending { it.name.equals(wanted, ignoreCase = true) }
    }

    suspend fun subtitles(show: SubtitleShow): List<OnlineSubtitle> {
        val path = if (show.isMovie) {
            "movie/${show.imdbId}"
        } else {
            "series/${show.imdbId}:${show.season}:${show.episode}"
        }
        return parse(get("https://opensubtitles-v3.strem.io/subtitles/$path.json"))
    }

    fun parse(body: String): List<OnlineSubtitle> = json.decodeFromString<SubtitleResponse>(body).subtitles

    suspend fun download(subtitle: OnlineSubtitle, directory: File): File {
        val text = client.newCall(GET(subtitle.url)).awaitSuccess().use { it.body.bytes() }
        directory.mkdirs()
        val name = subtitle.id.filter { it.isLetterOrDigit() }
        return File(directory, "$name.${subtitle.lang.filter { it.isLetter() }}.srt").apply { writeBytes(text) }
    }

    companion object {
        private const val SHOWS_PER_TYPE = 3

        private val SEASON = Regex(
            """\b(?:season\s*(\d{1,2})|(\d{1,2})(?:st|nd|rd|th)\s+season|s(\d{1,2}))\b""",
            RegexOption.IGNORE_CASE,
        )
        private val TAGS = Regex("""[\[(][^\])]*[\])]""")
        private val EXTRAS = Regex("""\b(?:part\s*\d+|dub(?:bed)?|sub(?:bed)?)\b""", RegexOption.IGNORE_CASE)

        fun seasonOf(title: String): Int =
            SEASON.find(title)?.groupValues?.drop(1)?.firstNotNullOfOrNull { it.toIntOrNull() } ?: 1

        fun cleanTitle(title: String): String = title
            .replace(TAGS, " ")
            .replace(SEASON, " ")
            .replace(EXTRAS, " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ':')

        /** "en", "en-US" or "eng" to the three letter code the search returns. */
        fun languageCode(tag: String): String {
            val language = tag.trim().substringBefore('-').lowercase()
            if (language.length == 3) return language
            return runCatching { Locale(language).isO3Language }.getOrDefault(language)
        }

        /** Subtitles in the wanted languages, best language first, then the closest release name. */
        fun rank(
            subtitles: List<OnlineSubtitle>,
            releaseName: String,
            languages: List<String>,
        ): List<OnlineSubtitle> {
            val wanted = languages.map(::languageCode)
            return subtitles.sortedWith(
                compareBy<OnlineSubtitle> { wanted.indexOf(it.lang).takeIf { i -> i >= 0 } ?: wanted.size }
                    .thenByDescending { weightedSubtitleScore(releaseName, it.release) },
            )
        }
    }
}
