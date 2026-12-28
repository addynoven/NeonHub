package eu.kanade.presentation.more.settings.screen.data

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.google.zxing.client.android.Intents
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource

/** SY: fills the sync API key from the QR code the sync server shows. */
@Composable
fun syncQrScanPreference(syncPreferences: SyncPreferences): Preference.PreferenceItem.TextPreference {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ScanContract()) {
        val contents = it.contents
        if (!contents.isNullOrEmpty()) {
            syncPreferences.clientAPIKey().set(contents)
        }
    }

    return Preference.PreferenceItem.TextPreference(
        title = stringResource(TLMR.strings.scan_qr_code),
        onClick = {
            launcher.launch(
                ScanOptions().apply {
                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    setOrientationLocked(false)
                    setPrompt(context.stringResource(TLMR.strings.scan_qr_code))
                    addExtra(Intents.Scan.SCAN_TYPE, Intents.Scan.MIXED_SCAN)
                },
            )
        },
    )
}
