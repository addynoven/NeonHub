package eu.kanade.tachiyomi.source.novel

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * Shows the filters an LNReader plugin declares (`types/filters.ts` in lnreader-plugins) as the app's own filters,
 * and turns the choices back into the `{ key: { type, value } }` object the plugin expects.
 */
internal object LnReaderFilters {

    private class Option(label: String, val value: String, checked: Boolean) : Filter.CheckBox(label, checked)

    private class TriOption(label: String, val value: String, state: Int) : Filter.TriState(label, state)

    private interface PluginFilter {
        val key: String
        val type: String
        fun value(): JsonElement
    }

    private class Text(override val key: String, override val type: String, label: String, value: String) :
        Filter.Text(label, value), PluginFilter {
        override fun value() = JsonPrimitive(state)
    }

    /** Several words in one field, separated by commas. */
    private class MultiText(override val key: String, override val type: String, label: String, value: String) :
        Filter.Text(label, value), PluginFilter {
        override fun value() = state.split(',').map(String::trim).filter(String::isNotEmpty).toJson()
    }

    private class Switch(override val key: String, override val type: String, label: String, value: Boolean) :
        Filter.CheckBox(label, value), PluginFilter {
        override fun value() = JsonPrimitive(state)
    }

    private class Picker(
        override val key: String,
        override val type: String,
        label: String,
        private val options: List<Pair<String, String>>,
        value: String,
    ) : Filter.Select<String>(
        label,
        options.map { it.first }.toTypedArray(),
        options.indexOfFirst { it.second == value }.coerceAtLeast(0),
    ),
        PluginFilter {
        override fun value() = JsonPrimitive(options[state].second)
    }

    private class Checkboxes(override val key: String, override val type: String, label: String, options: List<Option>) :
        Filter.Group<Option>(label, options), PluginFilter {
        override fun value() = state.filter { it.state }.map { it.value }.toJson()
    }

    private class TriCheckboxes(
        override val key: String,
        override val type: String,
        label: String,
        options: List<TriOption>,
    ) : Filter.Group<TriOption>(label, options), PluginFilter {
        override fun value() = buildJsonObject {
            put("include", state.filter { it.isIncluded() }.map { it.value }.toJson())
            put("exclude", state.filter { it.isExcluded() }.map { it.value }.toJson())
        }
    }

    /** A filter of a kind this app does not know is left out; the plugin then uses its own default for it. */
    fun toFilterList(declared: JsonObject): FilterList =
        FilterList(declared.mapNotNull { (key, filter) -> (filter as? JsonObject)?.let { toFilter(key, it) } })

    fun toPluginValues(filters: FilterList): JsonObject = buildJsonObject {
        filters.filterIsInstance<PluginFilter>().forEach { filter ->
            put(
                filter.key,
                buildJsonObject {
                    put("type", filter.type)
                    put("value", filter.value())
                },
            )
        }
    }

    private fun toFilter(key: String, filter: JsonObject): Filter<*>? {
        val type = filter["type"].text()
        val label = filter["label"].text().ifBlank { key }
        val value = filter["value"]
        val options = (filter["options"] as? JsonArray).orEmpty()
            .filterIsInstance<JsonObject>()
            .map { it["label"].text() to it["value"].text() }
        return when (type) {
            "Text" -> Text(key, type, label, value.text())
            "MultiText" -> MultiText(key, type, label, value.texts().joinToString(", "))
            "Switch" -> Switch(key, type, label, (value as? JsonPrimitive)?.booleanOrNull ?: false)
            "Picker" -> if (options.isEmpty()) null else Picker(key, type, label, options, value.text())
            "Checkbox" -> {
                val checked = value.texts()
                Checkboxes(key, type, label, options.map { Option(it.first, it.second, it.second in checked) })
            }
            "XCheckbox" -> {
                val included = (value as? JsonObject)?.get("include").texts()
                val excluded = (value as? JsonObject)?.get("exclude").texts()
                TriCheckboxes(
                    key,
                    type,
                    label,
                    options.map { (name, id) ->
                        val state = when (id) {
                            in included -> Filter.TriState.STATE_INCLUDE
                            in excluded -> Filter.TriState.STATE_EXCLUDE
                            else -> Filter.TriState.STATE_IGNORE
                        }
                        TriOption(name, id, state)
                    },
                )
            }
            else -> null
        }
    }

    private fun JsonElement?.text(): String = (this as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonElement?.texts(): List<String> = (this as? JsonArray).orEmpty().map { it.text() }

    private fun List<String>.toJson() = JsonArray(map(::JsonPrimitive))
}
