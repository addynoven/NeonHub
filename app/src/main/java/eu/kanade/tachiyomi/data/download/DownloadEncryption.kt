package eu.kanade.tachiyomi.data.download

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Password protection for CBZ downloads, after Komikku's CbzCrypto.
 *
 * Passwords are stored encrypted with an Android Keystore key. Every password ever set is kept, so
 * turning protection off or changing the password never makes an older download unreadable.
 */
@Inject
@SingleIn(AppScope::class)
class DownloadEncryption(
    preferenceStore: PreferenceStore,
) {
    val enabled: Preference<Boolean> = preferenceStore.getBoolean("password_protect_downloads", false)

    private val current = preferenceStore.getString(Preference.privateKey("cbz_password"), "")
    private val all = preferenceStore.getStringSet(Preference.privateKey("cbz_passwords"), emptySet())

    @Volatile
    private var cache: List<ByteArray>? = null

    val hasPassword: Preference<String> get() = current

    fun setPassword(password: String) {
        val encrypted = encrypt(password)
        val known = all.get().filter { decrypt(it) != password }.toSet()
        all.set(known + encrypted)
        current.set(encrypted)
        cache = null
    }

    fun passphrases(): List<ByteArray> {
        return cache ?: all.get().mapNotNull { decrypt(it)?.toByteArray() }.also { cache = it }
    }

    /** The password for a new download, or null when protection is off. */
    fun passphraseForNewDownload(): ByteArray? {
        if (!enabled.get()) return null
        // Fail the download rather than quietly writing an unprotected file.
        return decrypt(current.get())?.toByteArray()
            ?: throw IOException("Set the download password again in Settings > Security")
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, purposes)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }

    private fun encrypt(password: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(cipher.iv + cipher.doFinal(password.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String? {
        if (value.isEmpty()) return null
        return runCatching {
            val bytes = Base64.decode(value, Base64.NO_WRAP)
            val spec = GCMParameterSpec(TAG_BITS, bytes, 0, IV_SIZE)
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key(), spec) }
            String(cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE))
        }.getOrNull()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "neonhub_cbz_password"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
