package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.isAuthenticationSupported
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.LockTimesRoute
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Serializable
data object SettingsSecurityScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_security

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val securityPreferences = remember { context.appGraph.securityPreferences }
        val authSupported = remember { context.isAuthenticationSupported() }

        val useAuthPref = securityPreferences.useAuthenticator
        val useAuth by useAuthPref.collectAsState()

        return listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = useAuthPref,
                title = stringResource(MR.strings.lock_with_biometrics),
                enabled = authSupported,
                onValueChanged = {
                    (context as FragmentActivity).authenticate(
                        title = context.stringResource(MR.strings.lock_with_biometrics),
                    )
                },
            ),
            Preference.PreferenceItem.ListPreference(
                preference = securityPreferences.lockAppAfter(),
                entries = LockAfterValues
                    .associateWith {
                        when (it) {
                            -1 -> stringResource(MR.strings.lock_never)

                            0 -> stringResource(MR.strings.lock_always)

                            else -> pluralStringResource(
                                MR.plurals.lock_after_mins,
                                count = it,
                                it,
                            )
                        }
                    }
                    .toMap(),
                title = stringResource(MR.strings.lock_when_idle),
                enabled = authSupported && useAuth,
                onValueChanged = {
                    (context as FragmentActivity).authenticate(
                        title = context.stringResource(MR.strings.lock_when_idle),
                    )
                },
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = securityPreferences.hideNotificationContent(),
                title = stringResource(MR.strings.hide_notification_content),
            ),
            Preference.PreferenceItem.ListPreference(
                preference = securityPreferences.secureScreen(),
                entries = SecurityPreferences.SecureScreenMode.entries
                    .associateWith { stringResource(it.titleRes) }
                    .toMap(),
                title = stringResource(MR.strings.secure_screen),
            ),
            lockTimesPreference(securityPreferences, useAuth),
            lockDaysPreference(securityPreferences, useAuth),
            Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.secure_screen_summary)),
            downloadEncryptionGroup(),
        )
    }

    // The lock times and days are adapted from TachiyomiSY's (via Anikku) biometric lock times and days
    @Composable
    private fun lockTimesPreference(
        securityPreferences: SecurityPreferences,
        enabled: Boolean,
    ): Preference.PreferenceItem.TextPreference {
        val navigator = LocalNavigator.current
        val count by securityPreferences.authenticatorTimeRanges.collectAsState()
        return Preference.PreferenceItem.TextPreference(
            title = stringResource(TLMR.strings.lock_times),
            subtitle = pluralStringResource(TLMR.plurals.lock_times_count, count.size, count.size),
            enabled = enabled,
            onClick = { navigator.push(LockTimesRoute) },
        )
    }

    @Composable
    private fun lockDaysPreference(
        securityPreferences: SecurityPreferences,
        enabled: Boolean,
    ): Preference.PreferenceItem.TextPreference {
        val selection by securityPreferences.authenticatorDays.collectAsState()
        var dialogOpen by remember { mutableStateOf(false) }
        if (dialogOpen) {
            LockDaysDialog(
                initialSelection = selection,
                onDismissRequest = { dialogOpen = false },
                onDaysSelected = {
                    dialogOpen = false
                    securityPreferences.authenticatorDays.set(it)
                },
            )
        }
        return Preference.PreferenceItem.TextPreference(
            title = stringResource(TLMR.strings.lock_days),
            subtitle = stringResource(TLMR.strings.lock_days_summary),
            enabled = enabled,
            onClick = { dialogOpen = true },
        )
    }

    private val lockDays = listOf(
        DayOfWeek.SUNDAY to SecurityPreferences.LOCK_SUNDAY,
        DayOfWeek.MONDAY to SecurityPreferences.LOCK_MONDAY,
        DayOfWeek.TUESDAY to SecurityPreferences.LOCK_TUESDAY,
        DayOfWeek.WEDNESDAY to SecurityPreferences.LOCK_WEDNESDAY,
        DayOfWeek.THURSDAY to SecurityPreferences.LOCK_THURSDAY,
        DayOfWeek.FRIDAY to SecurityPreferences.LOCK_FRIDAY,
        DayOfWeek.SATURDAY to SecurityPreferences.LOCK_SATURDAY,
    )

    @Composable
    private fun LockDaysDialog(
        initialSelection: Int,
        onDismissRequest: () -> Unit,
        onDaysSelected: (Int) -> Unit,
    ) {
        var selection by remember { mutableStateOf(initialSelection) }
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = { Text(text = stringResource(TLMR.strings.lock_days)) },
            text = {
                Column {
                    lockDays.forEach { (day, bit) ->
                        LabeledCheckbox(
                            label = day.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                            checked = selection and bit != 0,
                            onCheckedChange = { selection = if (it) selection or bit else selection and bit.inv() },
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRequest) { Text(text = stringResource(MR.strings.action_cancel)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDaysSelected(selection)
                }) { Text(text = stringResource(MR.strings.action_ok)) }
            },
        )
    }
}

private val LockAfterValues = listOf(
    0, // Always
    1,
    2,
    5,
    10,
    -1, // Never
)
