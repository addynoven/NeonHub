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

    fun ipbMemberId(): Preference<String> = preferenceStore.getString(Preference.privateKey("eh_ipb_member_id"), "")

    fun ipbPassHash(): Preference<String> = preferenceStore.getString(Preference.privateKey("eh_ipb_pass_hash"), "")

    fun igneous(): Preference<String> = preferenceStore.getString(Preference.privateKey("eh_igneous"), "")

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

    fun isLoggedIn(): Boolean =
        ipbMemberId().get().isNotBlank() && ipbPassHash().get().isNotBlank()

    fun clearCookies() {
        ipbMemberId().delete()
        ipbPassHash().delete()
        igneous().delete()
        enableExhentai().set(false)
    }
}
