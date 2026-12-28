package eu.kanade.domain.track.manga.interactor

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** SY: the tracker ids MangaDex keeps for its titles, under the names it uses for the trackers. */
object MangaDexTrackerLinks {

    const val SOURCE_NAME = "MangaDex"
    const val ANILIST = "al"
    const val MYANIMELIST = "mal"

    private val titleUrl =
        Regex("""(?:/manga/|/title/)([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})""")

    fun apiUrl(entryUrl: String): String? =
        titleUrl.find(entryUrl)?.let { "https://api.mangadex.org/manga/${it.groupValues[1]}" }

    /** The numeric id [response] links for [tracker], if it has one. */
    fun trackerId(response: String, tracker: String): Long? {
        val data = (Json.parseToJsonElement(response) as? JsonObject)?.get("data") as? JsonObject
        val attributes = data?.get("attributes") as? JsonObject
        val links = attributes?.get("links") as? JsonObject
        return (links?.get(tracker) as? JsonPrimitive)?.content?.toLongOrNull()
    }
}
