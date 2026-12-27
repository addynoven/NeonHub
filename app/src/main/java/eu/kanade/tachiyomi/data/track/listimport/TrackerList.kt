// List queries and parsing adapted from komikumo (https://github.com/glc-works/komikumo-android), Apache-2.0.
package eu.kanade.tachiyomi.data.track.listimport

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

enum class ListStatus { CURRENT, PLANNING, COMPLETED, PAUSED, DROPPED, REPEATING }

/** One title on the user's AniList or MyAnimeList list. */
data class ListEntry(
    val remoteId: Long,
    val libraryId: Long?,
    /** Main name first, then the other names it goes by. */
    val titles: List<String>,
    val status: ListStatus,
    val progress: Double,
    val total: Long,
    val score: Double,
    val url: String,
) {
    val title: String get() = titles.first()
}

data class ListPage(val entries: List<ListEntry>, val next: String?)

object TrackerListParsers {

    private val json = Json { ignoreUnknownKeys = true }

    fun aniListQuery(userId: Int, anime: Boolean): String {
        val query = """
            query (${'$'}userId: Int) {
              MediaListCollection(userId: ${'$'}userId, type: ${if (anime) "ANIME" else "MANGA"}) {
                lists {
                  entries {
                    id
                    status
                    progress
                    score(format: POINT_100)
                    media { id chapters episodes siteUrl title { english romaji native } }
                  }
                }
              }
            }
        """.trimIndent()
        return buildJsonObject {
            put("query", query)
            putJsonObject("variables") { put("userId", userId) }
        }.toString()
    }

    fun aniList(body: String): List<ListEntry> {
        val lists = json.parseToJsonElement(body).jsonObject.obj("data")
            ?.obj("MediaListCollection")?.get("lists") as? JsonArray
            ?: error("AniList sent no list")
        return lists.asSequence()
            .flatMap { ((it as? JsonObject)?.get("entries") as? JsonArray).orEmpty() }
            .mapNotNull { element ->
                val entry = element as? JsonObject ?: return@mapNotNull null
                val media = entry.obj("media") ?: return@mapNotNull null
                val id = media.long("id") ?: return@mapNotNull null
                val names = media.obj("title")
                val titles = listOfNotNull(names?.text("english"), names?.text("romaji"), names?.text("native"))
                    .distinctBy { it.lowercase() }
                if (titles.isEmpty()) return@mapNotNull null
                ListEntry(
                    remoteId = id,
                    libraryId = entry.long("id"),
                    titles = titles,
                    status = when (entry.text("status")) {
                        "CURRENT" -> ListStatus.CURRENT
                        "COMPLETED" -> ListStatus.COMPLETED
                        "PAUSED" -> ListStatus.PAUSED
                        "DROPPED" -> ListStatus.DROPPED
                        "REPEATING" -> ListStatus.REPEATING
                        else -> ListStatus.PLANNING
                    },
                    progress = entry.number("progress"),
                    total = media.long("chapters") ?: media.long("episodes") ?: 0L,
                    score = entry.number("score"),
                    url = media.text("siteUrl").orEmpty(),
                )
            }
            // A title on a custom list shows up twice
            .distinctBy { it.remoteId }
            .toList()
    }

    fun myAnimeList(body: String, anime: Boolean): ListPage {
        val root = json.parseToJsonElement(body).jsonObject
        val data = root["data"] as? JsonArray ?: error("MyAnimeList sent no list")
        val entries = data.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val node = item.obj("node") ?: return@mapNotNull null
            val id = node.long("id") ?: return@mapNotNull null
            val main = node.text("title") ?: return@mapNotNull null
            val other = node.obj("alternative_titles")
            val status = item.obj("list_status")
            val repeating = status?.flag("is_rereading") == true || status?.flag("is_rewatching") == true
            ListEntry(
                remoteId = id,
                libraryId = null,
                titles = listOfNotNull(main, other?.text("en"), other?.text("ja")).distinctBy { it.lowercase() },
                status = if (repeating) {
                    ListStatus.REPEATING
                } else {
                    when (status?.text("status")) {
                        "reading", "watching" -> ListStatus.CURRENT
                        "completed" -> ListStatus.COMPLETED
                        "on_hold" -> ListStatus.PAUSED
                        "dropped" -> ListStatus.DROPPED
                        else -> ListStatus.PLANNING
                    }
                },
                progress = status?.number(if (anime) "num_episodes_watched" else "num_chapters_read") ?: 0.0,
                total = node.long(if (anime) "num_episodes" else "num_chapters") ?: 0L,
                score = status?.number("score") ?: 0.0,
                url = "https://myanimelist.net/${if (anime) "anime" else "manga"}/$id",
            )
        }
        return ListPage(entries, root.obj("paging")?.text("next"))
    }

    private fun JsonObject.obj(key: String) = get(key) as? JsonObject
    private fun JsonObject.primitive(key: String) = get(key) as? JsonPrimitive
    private fun JsonObject.text(key: String) = primitive(key)?.contentOrNull?.takeIf { it.isNotBlank() }
    private fun JsonObject.long(key: String) = primitive(key)?.longOrNull
    private fun JsonObject.number(key: String) = primitive(key)?.doubleOrNull ?: 0.0
    private fun JsonObject.flag(key: String) = primitive(key)?.booleanOrNull
}
