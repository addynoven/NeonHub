package eu.kanade.presentation.entries

import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class RecommendationParseTest {

    private fun parse(english: String, romaji: String, cover: String = "\"https://example.org/c.jpg\"") =
        parseRecommendation(
            Json.parseToJsonElement(
                """
                {"mediaRecommendation":{"id":1,"title":{"english":$english,"romaji":$romaji},
                "coverImage":{"large":$cover},"averageScore":null}}
                """,
            ),
        )

    @Test
    fun `a null english name gives way to romaji`() {
        parse("null", "\"Hoshi no Niwa\"")?.title shouldBe "Hoshi no Niwa"
    }

    @Test
    fun `an entry with no name is dropped`() {
        parse("null", "null") shouldBe null
    }

    @Test
    fun `a null cover is no cover`() {
        parse("\"Star Garden\"", "null", cover = "null")?.coverUrl shouldBe null
    }

    @Test
    fun `a null recommendation is dropped`() {
        parseRecommendation(Json.parseToJsonElement("""{"mediaRecommendation":null}""")) shouldBe null
    }
}
