package eu.kanade.presentation.more.settings.screen

import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import tachiyomi.presentation.core.util.collectAsState
import exh.eh.EhUpdateWorker
import exh.source.ExhPreferences
import exh.ui.login.EhLoginActivity
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_CHARGING
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_ONLY_ON_WIFI
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

@Serializable
data object SettingsEhScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = TLMR.strings.pref_category_ehentai

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val exhPreferences = remember { context.appGraph.exhPreferences }
        var loggedIn by remember { mutableStateOf(exhPreferences.isLoggedIn()) }
        val navigator = mihon.core.navigation.LocalNavigator.current
        val galleryTools by exhPreferences.galleryTools().collectAsState()
        val previewRows by exhPreferences.previewRows().collectAsState()
        val ehEnabled by exhPreferences.enableEHentai().collectAsState()
        val exEnabled by exhPreferences.enableExhentai().collectAsState()
        // The sync and the update checker are only shown with a source on and a login
        val tools = if ((ehEnabled || exEnabled) && loggedIn) {
            listOf(favoritesSyncGroup(exhPreferences), updateCheckerGroup(exhPreferences))
        } else {
            emptyList()
        }

        return listOf<Preference>(
            Preference.PreferenceItem.SwitchPreference(
                preference = exhPreferences.enableEHentai(),
                title = stringResource(TLMR.strings.pref_eh_enable_ehentai),
                subtitle = stringResource(TLMR.strings.pref_eh_enable_ehentai_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = exhPreferences.enableExhentai(),
                title = stringResource(TLMR.strings.pref_eh_enable_exhentai),
                subtitle = stringResource(TLMR.strings.pref_eh_enable_exhentai_summary),
                enabled = loggedIn,
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(
                    if (loggedIn) TLMR.strings.pref_eh_logout else TLMR.strings.pref_eh_login,
                ),
                subtitle = if (loggedIn) {
                    stringResource(TLMR.strings.pref_eh_logged_in_as, exhPreferences.ipbMemberId().get())
                } else {
                    stringResource(TLMR.strings.pref_eh_login_summary)
                },
                onClick = {
                    if (loggedIn) {
                        exhPreferences.clearCookies()
                        loggedIn = false
                    } else {
                        context.startActivity(Intent(context, EhLoginActivity::class.java))
                    }
                },
            ),
            Preference.PreferenceItem.ListPreference(
                preference = exhPreferences.imageQuality(),
                entries = persistentMapOf(
                    "auto" to "Auto",
                    "780" to "780px",
                    "980" to "980px",
                    "1280" to "1280px",
                    "1600" to "1600px",
                    "2400" to "2400px",
                ),
                title = stringResource(TLMR.strings.pref_eh_image_quality),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = exhPreferences.useOriginalImages(),
                title = stringResource(TLMR.strings.pref_eh_use_original_images),
                subtitle = stringResource(TLMR.strings.pref_eh_use_original_images_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = exhPreferences.useHentaiAtHome(),
                title = stringResource(TLMR.strings.pref_eh_use_hah),
                subtitle = stringResource(TLMR.strings.pref_eh_use_hah_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = exhPreferences.galleryTools(),
                title = stringResource(TLMR.strings.pref_eh_gallery_tools),
                subtitle = stringResource(TLMR.strings.pref_eh_gallery_tools_summary),
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(TLMR.strings.eh_add_galleries),
                enabled = galleryTools,
                onClick = { navigator.push(mihon.core.navigation.EhImportRoute) },
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(TLMR.strings.pref_eh_watched_tags),
                enabled = galleryTools && loggedIn,
                onClick = {
                    val site = if (exhPreferences.enableExhentai().get()) "exhentai" else "e-hentai"
                    context.startActivity(WebViewActivity.newIntent(context, "https://$site.org/mytags"))
                },
            ),
            // KMK -->
            Preference.PreferenceItem.SwitchPreference(
                preference = exhPreferences.watchedListDefault(),
                title = stringResource(TLMR.strings.pref_eh_watched_default),
                subtitle = stringResource(TLMR.strings.pref_eh_watched_default_summary),
                enabled = galleryTools && loggedIn,
            ),
            Preference.PreferenceItem.SliderPreference(
                value = previewRows,
                valueRange = 0..10,
                title = stringResource(TLMR.strings.pref_eh_preview_rows),
                subtitle = if (previewRows > 0) {
                    previewRows.toString()
                } else {
                    stringResource(MR.strings.disabled)
                },
                enabled = galleryTools,
                onValueChanged = {
                    exhPreferences.previewRows().set(it)
                    true
                },
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = exhPreferences.sourceBlacklist(),
                title = stringResource(TLMR.strings.pref_eh_source_blacklist),
                subtitle = stringResource(TLMR.strings.pref_eh_source_blacklist_summary),
            ),
            // KMK <--
        ) + tools
    }

    @Composable
    private fun favoritesSyncGroup(exhPreferences: ExhPreferences): Preference.PreferenceGroup {
        val navigator = mihon.core.navigation.LocalNavigator.current
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val syncOn by exhPreferences.favoritesSync().collectAsState()
        var confirmUpload by remember { mutableStateOf(false) }
        var confirmReset by remember { mutableStateOf(false) }

        if (confirmUpload) {
            ConfirmDialog(
                title = stringResource(TLMR.strings.eh_sync_upload_confirm_title),
                text = stringResource(TLMR.strings.eh_sync_upload_confirm),
                onConfirm = {
                    exhPreferences.favoritesUpload().set(true)
                    confirmUpload = false
                },
                onDismiss = { confirmUpload = false },
            )
        }
        if (confirmReset) {
            ConfirmDialog(
                title = stringResource(TLMR.strings.eh_sync_reset),
                text = stringResource(TLMR.strings.eh_sync_reset_message),
                onConfirm = {
                    scope.launchNonCancellable { context.appGraph.ehFavoritesStore.reset() }
                    confirmReset = false
                },
                onDismiss = { confirmReset = false },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(TLMR.strings.eh_sync_title),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = exhPreferences.favoritesSync(),
                    title = stringResource(TLMR.strings.pref_eh_sync),
                    subtitle = stringResource(TLMR.strings.pref_eh_sync_summary),
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(TLMR.strings.eh_sync_now),
                    enabled = syncOn,
                    onClick = { navigator.push(mihon.core.navigation.EhSyncRoute) },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = exhPreferences.favoritesUpload(),
                    title = stringResource(TLMR.strings.pref_eh_sync_upload),
                    subtitle = stringResource(TLMR.strings.pref_eh_sync_upload_summary),
                    enabled = syncOn,
                    onValueChanged = {
                        // Turning uploads on only happens through the dialog
                        if (it) confirmUpload = true
                        !it
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = exhPreferences.favoritesLenientSync(),
                    title = stringResource(TLMR.strings.pref_eh_sync_lenient),
                    subtitle = stringResource(TLMR.strings.pref_eh_sync_lenient_summary),
                    enabled = syncOn,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(TLMR.strings.eh_sync_reset),
                    enabled = syncOn,
                    onClick = { confirmReset = true },
                ),
            ),
        )
    }

    @Composable
    private fun updateCheckerGroup(exhPreferences: ExhPreferences): Preference.PreferenceGroup {
        val context = LocalContext.current
        val frequency by exhPreferences.updateFrequency().collectAsState()
        val stats by exhPreferences.updateStats().collectAsState()
        val hours = listOf(1, 2, 3, 6, 12, 24, 48)

        return Preference.PreferenceGroup(
            title = stringResource(TLMR.strings.eh_update_title),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = exhPreferences.updateFrequency(),
                    entries = mapOf(0 to stringResource(MR.strings.update_never)) +
                        hours.associateWith { stringResource(TLMR.strings.eh_update_every_hours, it) },
                    title = stringResource(TLMR.strings.pref_eh_update_frequency),
                    dialogMessage = stringResource(
                        TLMR.strings.pref_eh_update_frequency_summary,
                        EhUpdateWorker.UPDATES_PER_RUN,
                    ),
                    onValueChanged = {
                        EhUpdateWorker.setupTask(context, prefInterval = it)
                        true
                    },
                ),
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = exhPreferences.updateRestrictions(),
                    entries = mapOf(
                        DEVICE_ONLY_ON_WIFI to stringResource(MR.strings.connected_to_wifi),
                        DEVICE_CHARGING to stringResource(MR.strings.charging),
                    ),
                    title = stringResource(MR.strings.pref_library_update_restriction),
                    subtitle = stringResource(MR.strings.restrictions),
                    enabled = frequency > 0,
                    onValueChanged = {
                        EhUpdateWorker.setupTask(context, prefRestrictions = it)
                        true
                    },
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(TLMR.strings.eh_update_last_run),
                    subtitle = updateStatsText(stats),
                ),
            ),
        )
    }

    @Composable
    private fun updateStatsText(stats: String): String {
        val parts = stats.split(':').mapNotNull { it.toLongOrNull() }
        if (parts.size != 3) return stringResource(TLMR.strings.eh_update_not_run)
        val (time, checked, due) = parts
        return stringResource(
            TLMR.strings.eh_update_stats,
            DateUtils.getRelativeTimeSpanString(time).toString(),
            checked.toInt(),
            due.toInt(),
        )
    }

    @Composable
    private fun ConfirmDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = onConfirm) { Text(stringResource(MR.strings.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}
