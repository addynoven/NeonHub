package mihon.core.migration.migrations

import eu.kanade.domain.connections.service.ConnectionsPreferences
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.create.BackupCreateJob
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.connections.ConnectionsService
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.manga.MangaLibraryUpdateJob
import exh.source.ExhPreferences
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class MoveSecretsToPrivateKeysTest {

    private val store = MapPreferenceStore()
    private val creator = PreferenceBackupCreator(mockk(), mockk(), store)
    private val service = mockk<ConnectionsService> { every { id } returns 200L }

    private val plainKeys = listOf(
        "eh_ipb_member_id",
        "eh_ipb_pass_hash",
        "eh_igneous",
        "discord_accounts",
        "sync_client_api_key",
        "webdav_username",
        "pref_anime_connections_username_200",
        "pref_anime_connections_password_200",
        "connection_token_200",
    )

    /** Every login, read the way the app reads it. */
    private fun logins(): List<Preference<String>> {
        val exh = ExhPreferences(store)
        val connections = ConnectionsPreferences(store)
        val sync = SyncPreferences(store)
        return listOf(
            exh.ipbMemberId(),
            exh.ipbPassHash(),
            exh.igneous(),
            connections.discordAccounts(),
            sync.clientAPIKey(),
            sync.webDavUsername(),
            connections.connectionsUsername(service),
            connections.connectionsPassword(service),
            connections.connectionsToken(service),
            sync.webDavPassword(),
        )
    }

    private fun backupKeys(includePrivate: Boolean) = creator.createApp(includePrivate).map { it.key }

    @Test
    fun `a backup without private settings holds no login`() {
        logins().forEach { it.set("secret") }
        store.getString("harmless", "").set("kept")

        backupKeys(includePrivate = false) shouldBe listOf("harmless")
        backupKeys(includePrivate = true) shouldHaveSize logins().size + 1
    }

    @Test
    fun `plain logins move to the private keys once and the old ones go`() {
        plainKeys.forEach { store.getString(it, "").set("old $it") }

        moveSecretsToPrivateKeys(store)
        moveSecretsToPrivateKeys(store)

        store.getAll().keys.filterNot { Preference.isPrivate(it) }.shouldBeEmpty()
        plainKeys.forEach { store.getString(Preference.privateKey(it), "").get() shouldBe "old $it" }
        logins().filter { it.isSet() } shouldHaveSize plainKeys.size
        backupKeys(includePrivate = false).shouldBeEmpty()
    }

    @Test
    fun `restoring an older backup moves its logins without another start`() = runTest {
        mockkObject(AnimeLibraryUpdateJob.Companion, MangaLibraryUpdateJob.Companion, BackupCreateJob.Companion)
        try {
            every { AnimeLibraryUpdateJob.setupTask(any(), any()) } just Runs
            every { MangaLibraryUpdateJob.setupTask(any(), any()) } just Runs
            every { BackupCreateJob.setupTask(any(), any()) } just Runs
            val backup = plainKeys.map { BackupPreference(it, StringPreferenceValue("old $it")) }

            PreferenceRestorer(mockk(), mockk(), mockk(), store).restoreApp(backup, backupCategories = null)

            store.getAll().keys.filterNot { Preference.isPrivate(it) }.shouldBeEmpty()
            plainKeys.forEach { store.getString(Preference.privateKey(it), "").get() shouldBe "old $it" }
        } finally {
            unmockkObject(AnimeLibraryUpdateJob.Companion, MangaLibraryUpdateJob.Companion, BackupCreateJob.Companion)
        }
    }

    /** A store that keeps what is set, unlike InMemoryPreferenceStore. Only what these tests touch. */
    private class MapPreferenceStore : PreferenceStore {
        private val values = mutableMapOf<String, Any>()

        private fun <T : Any> preference(key: String, default: T) = object : Preference<T> {
            override fun key() = key

            @Suppress("UNCHECKED_CAST")
            override fun get() = values[key] as T? ?: default
            override fun isSet() = key in values
            override fun delete() {
                values.remove(key)
            }
            override fun defaultValue() = default
            override fun changes(): Flow<T> = error("unused")
            override fun stateIn(scope: kotlinx.coroutines.CoroutineScope): StateFlow<T> = error("unused")
            override fun set(value: T) {
                values[key] = value
            }
        }

        override fun getString(key: String, defaultValue: String) = preference(key, defaultValue)
        override fun getLong(key: String, defaultValue: Long) = preference(key, defaultValue)
        override fun getInt(key: String, defaultValue: Int) = preference(key, defaultValue)
        override fun getFloat(key: String, defaultValue: Float) = preference(key, defaultValue)
        override fun getBoolean(key: String, defaultValue: Boolean) = preference(key, defaultValue)
        override fun getStringSet(key: String, defaultValue: Set<String>) = preference(key, defaultValue)

        override fun <T> getObject(
            key: String,
            defaultValue: T,
            serializer: (T) -> String,
            deserializer: (String) -> T,
        ): Preference<T> = error("unused")

        override fun <T> getObjectFromInt(
            key: String,
            defaultValue: T,
            serializer: (T) -> Int,
            deserializer: (Int) -> T,
        ): Preference<T> = error("unused")

        override fun <T> getObjectSetFromStringSet(
            key: String,
            defaultValue: Set<T>,
            serializer: (T) -> String,
            deserializer: (String) -> T?,
        ): Preference<Set<T>> = error("unused")

        override fun getAll(): Map<String, *> = values.toMap()
    }
}
