package eu.kanade.tachiyomi.source.novel

import eu.kanade.tachiyomi.source.model.Filter
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

class LnReaderFiltersTest {

    private val declared = json(
        """
        {
            "word": {"type": "Text", "label": "Keyword", "value": ""},
            "order": {"type": "Picker", "label": "Order by", "value": "new",
                "options": [{"label": "Popular", "value": "pop"}, {"label": "Newest", "value": "new"}]},
            "done": {"type": "Switch", "label": "Completed", "value": false},
            "type": {"type": "Checkbox", "label": "Type", "value": ["web"],
                "options": [{"label": "Web", "value": "web"}, {"label": "Light", "value": "light"}]},
            "genres": {"type": "XCheckbox", "label": "Genres", "value": {"include": ["a"], "exclude": ["b"]},
                "options": [{"label": "Action", "value": "a"}, {"label": "Drama", "value": "b"}, {"label": "Magic", "value": "c"}]},
            "tags": {"type": "MultiText", "label": "Tags", "value": []},
            "future": {"type": "Slider", "label": "Unknown", "value": 3}
        }
        """,
    )

    @Test
    fun `untouched filters give the plugin its own defaults`() {
        val filters = LnReaderFilters.toFilterList(declared)

        filters.map { it.name } shouldBe listOf("Keyword", "Order by", "Completed", "Type", "Genres", "Tags")
        LnReaderFilters.toPluginValues(filters).forEach { (key, chosen) ->
            chosen.jsonObject["value"] shouldBe declared.getValue(key).jsonObject["value"]
        }
    }

    @Test
    @Suppress("UNCHECKED_CAST")
    fun `choices reach the plugin in its own form`() {
        val filters = LnReaderFilters.toFilterList(declared)

        (filters[0] as Filter.Text).state = "dragon"
        (filters[1] as Filter.Select<*>).state = 0
        (filters[2] as Filter.CheckBox).state = true
        (filters[3] as Filter.Group<Filter.CheckBox>).state[1].state = true
        (filters[4] as Filter.Group<Filter.TriState>).state[2].state = Filter.TriState.STATE_EXCLUDE
        (filters[5] as Filter.Text).state = "isekai, , slow burn"

        LnReaderFilters.toPluginValues(filters) shouldBe json(
            """
            {
                "word": {"type": "Text", "value": "dragon"},
                "order": {"type": "Picker", "value": "pop"},
                "done": {"type": "Switch", "value": true},
                "type": {"type": "Checkbox", "value": ["web", "light"]},
                "genres": {"type": "XCheckbox", "value": {"include": ["a"], "exclude": ["b", "c"]}},
                "tags": {"type": "MultiText", "value": ["isekai", "slow burn"]}
            }
            """,
        )
    }

    @Test
    fun `filters are read from the plugin script, also when it uses the shared constants`() {
        assumeTrue(runCatching { app.cash.quickjs.QuickJs.create().close() }.isSuccess)
        val runner = LnReaderQuickJsRunner(OkHttpClient())
        val script = """
            var f = require("@libs/filterInputs");
            exports.default = { filters: { done: { type: f.FilterTypes.Switch, label: "Completed", value: true } } };
        """

        LnReaderFilters.toFilterList(runner.filters(script)).single().state shouldBe true
        LnReaderFilters.toFilterList(runner.filters("exports.default = {};")) shouldBe emptyList<Filter<*>>()
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject
}
