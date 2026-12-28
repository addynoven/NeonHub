package exh.source

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

@Inject
@SingleIn(AppScope::class)
class ExhPreferences(
    private val preferenceStore: PreferenceStore,
) {
    fun enableEHentai(): Preference<Boolean> = preferenceStore.getBoolean("eh_enable_ehentai", true)

    fun enableExhentai(): Preference<Boolean> = preferenceStore.getBoolean("eh_enable_exhentai", false)

    fun ipbMemberId(): Preference<String> = preferenceStore.getString("eh_ipb_member_id", "")

    fun ipbPassHash(): Preference<String> = preferenceStore.getString("eh_ipb_pass_hash", "")

    fun igneous(): Preference<String> = preferenceStore.getString("eh_igneous", "")

    fun imageQuality(): Preference<String> = preferenceStore.getString("eh_image_quality", "auto")

    fun useOriginalImages(): Preference<Boolean> = preferenceStore.getBoolean("eh_use_original_images", false)

    fun useHentaiAtHome(): Preference<Boolean> = preferenceStore.getBoolean("eh_use_hah", true)

    fun galleryTools(): Preference<Boolean> = preferenceStore.getBoolean("eh_gallery_tools", false)

    /** Whether the source's filters start with "Watched List" on. Off, as in Komikku. */
    fun watchedListDefault(): Preference<Boolean> =
        preferenceStore.getBoolean("eh_watched_list_default_state", false)

    /** Leaves out the E-Hentai extension, which doubles the built-in sources. */
    fun sourceBlacklist(): Preference<Boolean> = preferenceStore.getBoolean("eh_enable_source_blacklist", false)

    /** Rows of page previews on a gallery's entry page, shown only with the gallery tools on. */
    fun previewRows(): Preference<Int> = preferenceStore.getInt("pref_previews_row_count", 4)

    fun favoritesSync(): Preference<Boolean> = preferenceStore.getBoolean("eh_favorites_sync", false)

    /**
     * Whether the sync writes to the account. Read-only until confirmed on this device: as app state it is in
     * no backup, so restoring one never turns uploads on.
     */
    fun favoritesUpload(): Preference<Boolean> =
        preferenceStore.getBoolean(Preference.appStateKey("eh_favorites_upload"), false)

    /** Goes on past a gallery that fails, instead of stopping the sync. */
    fun favoritesLenientSync(): Preference<Boolean> = preferenceStore.getBoolean("eh_favorites_lenient", false)

    /** The account the sync's saved state belongs to. */
    fun favoritesSnapshotOwner(): Preference<String> =
        preferenceStore.getString(Preference.appStateKey("eh_favorites_owner"), "")

    /** Hours between runs of the gallery update checker, 0 for never. */
    fun updateFrequency(): Preference<Int> = preferenceStore.getInt("eh_update_frequency", 0)

    fun updateRestrictions(): Preference<Set<String>> = preferenceStore.getStringSet("eh_update_restrictions")

    /** `time:checked:due` of the checker's last run. */
    fun updateStats(): Preference<String> = preferenceStore.getString(Preference.appStateKey("eh_update_stats"), "")

    /** The sync and the update checker need a built-in source on and a login. */
    fun toolsAvailable(): Boolean = (enableEHentai().get() || enableExhentai().get()) && isLoggedIn()

    fun isLoggedIn(): Boolean =
        ipbMemberId().get().isNotBlank() && ipbPassHash().get().isNotBlank()

    fun clearCookies() {
        ipbMemberId().delete()
        ipbPassHash().delete()
        igneous().delete()
        enableExhentai().set(false)
    }
}
