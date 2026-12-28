package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import eu.kanade.presentation.more.settings.Preference
import kotlinx.collections.immutable.persistentListOf
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun downloadEncryptionGroup(): Preference.PreferenceGroup {
    val context = LocalContext.current
    val encryption = remember { context.appGraph.downloadEncryption }
    val password by encryption.hasPassword.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        PasswordDialog(
            onDismiss = { showDialog = false },
            onConfirm = {
                encryption.setPassword(it)
                showDialog = false
            },
        )
    }

    return Preference.PreferenceGroup(
        title = stringResource(TLMR.strings.pref_category_download_encryption),
        preferenceItems = persistentListOf(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(TLMR.strings.pref_download_password),
                onClick = { showDialog = true },
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = encryption.enabled,
                title = stringResource(TLMR.strings.pref_protect_downloads),
                enabled = password.isNotEmpty(),
            ),
            Preference.PreferenceItem.InfoPreference(stringResource(TLMR.strings.pref_protect_downloads_info)),
        ),
    )
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    val options = KeyboardOptions(keyboardType = KeyboardType.Password)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(TLMR.strings.pref_download_password)) },
        text = {
            Column {
                OutlinedTextField(
                    value = first,
                    onValueChange = { first = it },
                    label = { Text(stringResource(TLMR.strings.download_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = options,
                    singleLine = true,
                )
                OutlinedTextField(
                    value = second,
                    onValueChange = { second = it },
                    label = { Text(stringResource(TLMR.strings.download_password_repeat)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = options,
                    singleLine = true,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(first) }, enabled = first.isNotEmpty() && first == second) {
                Text(stringResource(MR.strings.action_ok))
            }
        },
    )
}
