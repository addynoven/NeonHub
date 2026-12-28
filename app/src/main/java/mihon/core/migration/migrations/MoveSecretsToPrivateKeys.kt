package mihon.core.migration.migrations

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

private val SECRET_KEYS = setOf(
    "eh_ipb_member_id",
    "eh_ipb_pass_hash",
    "eh_igneous",
    "discord_accounts",
    "sync_client_api_key",
    "webdav_username",
)

private val SECRET_KEY_PREFIXES = listOf(
    "pref_anime_connections_username_",
    "pref_anime_connections_password_",
    "connection_token_",
)

/**
 * Moves logins saved under plain keys to private ones, which backups and sync leave out unless asked.
 *
 * Runs on every start, not as a versioned migration: installs already on the current version code have the
 * plain keys, and restoring an older backup writes them again. Without them it does nothing.
 */
fun moveSecretsToPrivateKeys(preferenceStore: PreferenceStore) {
    replacePreferences(
        preferenceStore = preferenceStore,
        filterPredicate = { (key, _) -> key in SECRET_KEYS || SECRET_KEY_PREFIXES.any(key::startsWith) },
        newKey = { Preference.privateKey(it) },
    )
}
