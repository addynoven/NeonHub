package neonhub.screentest.entries

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.entries.RecommendedEntry
import eu.kanade.presentation.entries.RecommendsContent
import eu.kanade.presentation.entries.parseRecommendation
import io.kotest.matchers.collections.shouldHaveSize
import kotlinx.serialization.json.Json
import neonhub.screentest.ScreenTest
import org.junit.Test
import tachiyomi.i18n.tail.TLMR

class RecommendsScreenTest : ScreenTest() {

    /** As AniList answers: one title without an English name, one with no name at all, one without a cover. */
    private val answer = """
        [
          {"mediaRecommendation": {"id": 1, "averageScore": 84,
            "title": {"english": "Orchard of Glass", "romaji": "Garasu no Kaju"},
            "coverImage": {"large": "fake://orchard"}}},
          {"mediaRecommendation": {"id": 2, "averageScore": null,
            "title": {"english": null, "romaji": "Tsukiakari no Shiori"},
            "coverImage": {"large": "fake://shiori"}}},
          {"mediaRecommendation": {"id": 3, "averageScore": 61,
            "title": {"english": null, "romaji": null},
            "coverImage": {"large": "fake://nameless"}}},
          {"mediaRecommendation": {"id": 4, "averageScore": 72,
            "title": {"english": "The Ninth Umbrella", "romaji": null},
            "coverImage": {"large": null}}}
        ]
    """.trimIndent()

    private fun showRecommendations(items: List<RecommendedEntry>?) {
        show {
            RecommendsContent(
                title = "The Lantern Keeper's Apprentice",
                items = items,
                navigateUp = {},
                onClick = {},
                onLongClick = {},
            )
        }
    }

    @Test
    fun `a title without an English name never reads null`() {
        val items = (Json.parseToJsonElement(answer) as kotlinx.serialization.json.JsonArray)
            .mapNotNull(::parseRecommendation)
        items shouldHaveSize 3

        showRecommendations(items)

        compose.onNodeWithText("Tsukiakari no Shiori").assertIsDisplayed()
        compose.onNodeWithText("null", substring = true, ignoreCase = true).assertDoesNotExist()
        snapshot("recommendations/filled")
    }

    @Test
    fun `no recommendations`() {
        showRecommendations(emptyList())

        compose.onNodeWithText(string(TLMR.strings.recommendations_empty)).assertIsDisplayed()
        snapshot("recommendations/empty")
    }

    @Test
    fun `recommendations loading`() {
        showRecommendations(null)

        snapshot("recommendations/loading")
    }
}
