package eu.kanade.tachiyomi.core.security

import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.i18n.MR

@Inject
@SingleIn(AppScope::class)
class SecurityPreferences(
    preferenceStore: PreferenceStore,
) {

    val useAuthenticator: Preference<Boolean> = preferenceStore.getBoolean("use_biometric_lock", false)

    val lockAppAfter: Preference<Int> = preferenceStore.getInt("lock_app_after", 0)

    val secureScreen: Preference<SecureScreenMode> = preferenceStore.getEnum(
        "secure_screen_v2",
        SecureScreenMode.NEVER,
    )

    val hideNotificationContent: Preference<Boolean> = preferenceStore.getBoolean("hide_notification_content", false)

    /**
     * For app lock. Will be set when there is a pending timed lock.
     * Otherwise, this pref should be deleted.
     */
    val lastAppClosed: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("last_app_closed"),
        0,
    )

    /** Times of day the app lock applies to, as "startMinute,endMinute". Empty means any time. */
    val authenticatorTimeRanges: Preference<Set<String>> = preferenceStore.getStringSet(
        "biometric_time_ranges",
        emptySet(),
    )

    /** Days of the week the app lock applies to, one bit per day (see [LOCK_ALL_DAYS]). */
    val authenticatorDays: Preference<Int> = preferenceStore.getInt("biometric_days", LOCK_ALL_DAYS)

    fun useAuthenticator() = useAuthenticator
    fun lockAppAfter() = lockAppAfter
    fun secureScreen() = secureScreen
    fun hideNotificationContent() = hideNotificationContent
    fun lastAppClosed() = lastAppClosed

    companion object {
        // Adapted from Komikku's/Anikku's SecureActivityDelegate (TachiyomiSY lock days)
        const val LOCK_SUNDAY = 0x40
        const val LOCK_MONDAY = 0x20
        const val LOCK_TUESDAY = 0x10
        const val LOCK_WEDNESDAY = 0x8
        const val LOCK_THURSDAY = 0x4
        const val LOCK_FRIDAY = 0x2
        const val LOCK_SATURDAY = 0x1
        const val LOCK_ALL_DAYS = 0x7F
    }

    enum class SecureScreenMode(val titleRes: StringResource) {
        ALWAYS(MR.strings.lock_always),
        INCOGNITO(MR.strings.pref_incognito_mode),
        NEVER(MR.strings.lock_never),
    }
}
