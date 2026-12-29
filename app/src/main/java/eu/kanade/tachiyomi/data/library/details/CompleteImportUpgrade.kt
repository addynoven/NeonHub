package eu.kanade.tachiyomi.data.library.details

import dev.zacsweers.metro.Inject
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_TRACKER_COMPLETED

/**
 * What an existing install needs once. Not a versioned migration: it has to run on the first start of the new code
 * whatever the version number is, and never again.
 */
@Inject
class CompleteImportUpgrade(
    private val libraryPreferences: LibraryPreferences,
    private val detailsRepair: DetailsRepair,
    preferenceStore: PreferenceStore,
) {
    private val ruleAdded = preferenceStore.getBoolean(Preference.appStateKey("tracker_completed_rule_added"), false)
    private val repaired = preferenceStore.getBoolean(Preference.appStateKey("missing_details_repaired"), false)

    suspend fun await() {
        if (!ruleAdded.get()) {
            // Someone who never changed Smart update has it through the default
            val restrictions = libraryPreferences.autoUpdateMangaRestrictions
            if (restrictions.isSet()) restrictions += ENTRY_TRACKER_COMPLETED
            ruleAdded.set(true)
        }
        // Left unset when it fails, so the next start tries again
        if (!repaired.get() && detailsRepair.awaitLogged()) repaired.set(true)
    }
}
