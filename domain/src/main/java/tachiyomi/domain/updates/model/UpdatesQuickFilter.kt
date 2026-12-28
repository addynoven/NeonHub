package tachiyomi.domain.updates.model

/**
 * The one-tap chips above the updates list. They are a second view of [UpdatesStateFilters]: a chip reads and
 * writes the same stored filters as the filter sheet.
 */
enum class UpdatesQuickFilter {
    ALL,
    UNSEEN,
    STARTED,
    DOWNLOADED,
}
