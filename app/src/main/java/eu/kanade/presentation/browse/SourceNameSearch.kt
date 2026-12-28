package eu.kanade.presentation.browse

// Source search by name in Sources and Migrate, following Komikku's search box on those tabs.

fun sourceNameMatches(name: String, query: String?): Boolean =
    query.isNullOrBlank() || name.contains(query.trim(), ignoreCase = true)

/**
 * Keeps the rows of a sectioned source list whose source matches [query], each under its header. Rows that are
 * neither a header nor a source (the downloads row) are left out while searching.
 */
fun <T> List<T>.searchSources(query: String?, isHeader: (T) -> Boolean, sourceName: (T) -> String?): List<T> {
    if (query.isNullOrBlank()) return this

    val result = mutableListOf<T>()
    var header: T? = null
    forEach { row ->
        if (isHeader(row)) {
            header = row
        } else if (sourceName(row)?.let { sourceNameMatches(it, query) } == true) {
            header?.let(result::add)
            header = null
            result.add(row)
        }
    }
    return result
}
