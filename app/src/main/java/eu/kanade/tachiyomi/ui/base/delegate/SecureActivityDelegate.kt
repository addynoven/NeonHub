package eu.kanade.tachiyomi.ui.base.delegate

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import dev.zacsweers.metro.Inject
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.ui.category.biometric.TimeRange
import eu.kanade.tachiyomi.ui.security.UnlockActivity
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.isAuthenticationSupported
import eu.kanade.tachiyomi.util.view.setSecureScreen
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import mihon.app.di.appGraph
import java.util.Calendar
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

interface SecureActivityDelegate {
    fun registerSecureActivity(activity: AppCompatActivity)

    companion object {
        /**
         * Set to true if we need the first activity to authenticate.
         *
         * Always require unlock if app is killed.
         */
        var requireUnlock = true

        fun onApplicationStopped(context: Context) {
            val preferences = context.appGraph.securityPreferences
            if (!preferences.useAuthenticator.get()) return

            if (!AuthenticatorUtil.isAuthenticating) {
                // Return if app is closed in locked state
                if (requireUnlock) return
                // Save app close time if lock is delayed
                if (preferences.lockAppAfter.get() > 0) {
                    preferences.lastAppClosed.set(System.currentTimeMillis())
                }
            }
        }

        /**
         * The lock only applies at the chosen times of day and on the chosen days. Adapted from TachiyomiSY's
         * SecureActivityDelegate (via Komikku/Anikku). With nothing chosen the app locks at any time.
         */
        private fun canLockNow(preferences: SecurityPreferences): Boolean {
            val today = Calendar.getInstance()
            val timeRanges = preferences.authenticatorTimeRanges.get().mapNotNull { TimeRange.fromPreferenceString(it) }
            val canLockNow = if (timeRanges.isNotEmpty()) {
                val now = today.get(Calendar.HOUR_OF_DAY).hours + today.get(Calendar.MINUTE).minutes
                timeRanges.any { now in it }
            } else {
                true
            }

            val lockedDays = preferences.authenticatorDays.get()
            val canLockToday = lockedDays == SecurityPreferences.LOCK_ALL_DAYS ||
                when (today.get(Calendar.DAY_OF_WEEK)) {
                    Calendar.SUNDAY -> (lockedDays and SecurityPreferences.LOCK_SUNDAY) != 0
                    Calendar.MONDAY -> (lockedDays and SecurityPreferences.LOCK_MONDAY) != 0
                    Calendar.TUESDAY -> (lockedDays and SecurityPreferences.LOCK_TUESDAY) != 0
                    Calendar.WEDNESDAY -> (lockedDays and SecurityPreferences.LOCK_WEDNESDAY) != 0
                    Calendar.THURSDAY -> (lockedDays and SecurityPreferences.LOCK_THURSDAY) != 0
                    Calendar.FRIDAY -> (lockedDays and SecurityPreferences.LOCK_FRIDAY) != 0
                    Calendar.SATURDAY -> (lockedDays and SecurityPreferences.LOCK_SATURDAY) != 0
                    else -> false
                }

            return canLockNow && canLockToday
        }

        /**
         * Checks if unlock is needed when app comes foreground.
         */
        fun onApplicationStart(context: Context) {
            val preferences = context.appGraph.securityPreferences
            if (!preferences.useAuthenticator.get()) return

            val lastClosedPref = preferences.lastAppClosed

            // `requireUnlock` can be true on process start or if app was closed in locked state
            if (!AuthenticatorUtil.isAuthenticating && !requireUnlock) {
                requireUnlock = canLockNow(preferences) && when (val lockDelay = preferences.lockAppAfter.get()) {
                    -1 -> false

                    // Never
                    0 -> true

                    // Always
                    else -> lastClosedPref.get() + lockDelay * 60_000 <= System.currentTimeMillis()
                }
            }

            lastClosedPref.delete()
        }

        fun unlock() {
            requireUnlock = false
        }
    }
}

class SecureActivityDelegateImpl : SecureActivityDelegate, DefaultLifecycleObserver {

    private lateinit var activity: AppCompatActivity

    @Inject private lateinit var preferences: BasePreferences

    @Inject private lateinit var securityPreferences: SecurityPreferences

    override fun registerSecureActivity(activity: AppCompatActivity) {
        this.activity = activity
        activity.appGraph.inject(this)
        activity.lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        setSecureScreen()
    }

    override fun onResume(owner: LifecycleOwner) {
        setAppLock()
    }

    private fun setSecureScreen() {
        val secureScreenFlow = securityPreferences.secureScreen().changes()
        val incognitoModeFlow = preferences.incognitoMode.changes()
        combine(secureScreenFlow, incognitoModeFlow) { secureScreen, incognitoMode ->
            secureScreen == SecurityPreferences.SecureScreenMode.ALWAYS ||
                (
                    secureScreen == SecurityPreferences.SecureScreenMode.INCOGNITO &&
                        incognitoMode
                    )
        }
            .onEach(activity.window::setSecureScreen)
            .launchIn(activity.lifecycleScope)
    }

    private fun setAppLock() {
        if (!securityPreferences.useAuthenticator().get()) return
        if (activity.isAuthenticationSupported()) {
            if (!SecureActivityDelegate.requireUnlock) return
            activity.startActivity(Intent(activity, UnlockActivity::class.java))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
        } else {
            securityPreferences.useAuthenticator().set(false)
        }
    }
}
