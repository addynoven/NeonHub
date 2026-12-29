package neonhub.screentest.entries

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.tachiyomi.data.related.AnilistRelatedProvider
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.entries.manga.MangaViewModel
import eu.kanade.tachiyomi.ui.entries.manga.RelatedMangasScreen
import io.kotest.matchers.collections.shouldHaveSize
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.related.WatchOrder
import tachiyomi.domain.related.model.RelatedEntryType
import tachiyomi.domain.related.model.RelatedQuery
import tachiyomi.domain.related.model.RelatedWant
import tachiyomi.i18n.tail.TLMR

class RecommendationsScreenTest : ScreenTest() {

    /** As AniList answers: one title without an English name, and one without a cover. */
    private val answer = """
        {"data": {"Page": {"media": [{
          "id": 1, "type": "MANGA", "format": "MANGA", "title": {"romaji": "The Lantern Keeper's Apprentice"},
          "recommendations": {"nodes": [
            {"mediaRecommendation": {"id": 2, "type": "MANGA", "format": "MANGA", "averageScore": 84,
              "title": {"english": "Orchard of Glass", "romaji": "Garasu no Kaju"},
              "coverImage": {"large": "fake://orchard"}}},
            {"mediaRecommendation": {"id": 3, "type": "MANGA", "format": "MANGA", "averageScore": null,
              "title": {"english": null, "romaji": "Tsukiakari no Shiori"},
              "coverImage": {"large": "fake://shiori"}}},
            {"mediaRecommendation": {"id": 4, "type": "MANGA", "format": "MANGA",
              "title": {"english": "The Ninth Umbrella", "romaji": null},
              "coverImage": {"large": null}}}
          ]}
        }]}}}
    """.trimIndent()

    /** What the AniList client makes of [answer], with the answer given in place of the network. */
    private fun recommendations(): List<WatchOrder.Item<Manga>> {
        val client = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(answer.toResponseBody("application/json".toMediaType()))
                        .build()
                },
            )
            .build()
        val network = mockk<NetworkHelper> { every { this@mockk.client } returns client }
        val provider = AnilistRelatedProvider(network, app.sourcePreferences)
        val query = RelatedQuery(1, RelatedEntryType.MANGA, "The Lantern Keeper's Apprentice")
        val titles = runBlocking { provider.fetch("1", query, RelatedWant(order = false)) }
        return WatchOrder.recommendations(emptyList<Manga>(), titles) { it.title }
    }

    private fun showPage(items: List<WatchOrder.Item<Manga>>) {
        val state = mockk<MangaViewModel.State.Success> {
            every { isLoadingRecommendations } returns false
            every { recommendations } returns items
            every { manga } returns Invented.manga()
        }
        show {
            RelatedMangasScreen(
                successState = state,
                navigateUp = {},
                onRelatedClick = {},
                onRelatedLongClick = {},
                onRelatedMediaClick = {},
                onRelatedMediaLongClick = {},
            )
        }
    }

    @Test
    fun `a title without an English name never reads null`() {
        val items = recommendations()
        items shouldHaveSize 3

        showPage(items)

        compose.onNodeWithText("Tsukiakari no Shiori").assertIsDisplayed()
        compose.onNodeWithText("null", substring = true, ignoreCase = true).assertDoesNotExist()
        snapshot("recommendations/filled")
    }

    @Test
    fun `no recommendations`() {
        showPage(emptyList())

        compose.onNodeWithText(string(TLMR.strings.recommendations_empty)).assertIsDisplayed()
    }
}
