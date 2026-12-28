package eu.kanade.tachiyomi.data.track

import android.net.Uri
import eu.kanade.tachiyomi.data.track.mangabaka.MangaBakaApi
import eu.kanade.tachiyomi.data.track.mangaupdates.MangaUpdatesApi
import eu.kanade.tachiyomi.data.track.myanimelist.MyAnimeListApi
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** A novel can only be linked to a tracker when the search asks for novels: trackers drop them from the manga one. */
class SearchNovelsTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val requests = mutableListOf<Request>()

    private fun client(body: String) = OkHttpClient.Builder()
        .addInterceptor { chain ->
            requests += chain.request()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        .build()

    /** android.net.Uri does not exist in a unit test, so its builder is stood in for by OkHttp's. */
    @BeforeEach
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers {
            val url = firstArg<String>().toHttpUrl().newBuilder()
            val builder = mockk<Uri.Builder>()
            every { builder.appendQueryParameter(any(), any()) } answers {
                url.addQueryParameter(firstArg(), secondArg())
                builder
            }
            every { builder.build() } answers {
                val built = url.build().toString()
                mockk<Uri> { every { this@mockk.toString() } returns built }
            }
            mockk<Uri> { every { buildUpon() } returns builder }
        }
    }

    @AfterEach
    fun tearDown() = unmockkStatic(Uri::class)

    @Test
    fun `MyAnimeList shows novels for a novel and manga for a manga`() = runTest {
        fun item(id: Int, type: String) =
            """{"node":{"id":$id,"title":"$type","num_chapters":1,"main_picture":null,"status":"finished","media_type":"$type","start_date":null}}"""
        val answer = """{"data":[${item(
            1,
            "manga",
        )},${item(2, "light_novel")},${item(3, "novel")}],"paging":{"next":null}}"""
        val api = MyAnimeListApi(1, client(answer), mockk(), json)

        api.search("title", novels = true).map { it.remote_id } shouldBe listOf(2L, 3L)
        api.search("title").map { it.remote_id } shouldBe listOf(1L)
    }

    @Test
    fun `MangaUpdates is asked for novels only`() = runTest {
        val api = MangaUpdatesApi(client("""{"results":[]}"""), mockk(), json)

        api.search("title", novels = true)
        api.search("title")

        val (novels, manga) = requests.map { request -> Buffer().also { request.body!!.writeTo(it) }.readUtf8() }
        novels shouldContain """"type":["Novel"]"""
        novels shouldNotContain "filter_types"
        manga shouldContain """"filter_types":["drama cd","novel"]"""
    }

    @Test
    fun `MangaBaka is asked for novels only`() = runTest {
        val api = MangaBakaApi(1, client("""{"data":[]}"""), mockk(), json)

        api.search("title", novels = true)
        api.search("title")

        requests.map { it.url.queryParameter("type") } shouldBe listOf("novel", null)
        requests.map { it.url.queryParameter("type_not") } shouldBe listOf(null, "novel")
    }
}
