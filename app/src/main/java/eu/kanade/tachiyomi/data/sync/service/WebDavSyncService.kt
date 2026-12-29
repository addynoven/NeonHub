package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.sync.SyncNotifier
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.PUT
import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import logcat.logcat
import okhttp3.Credentials
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import java.net.HttpURLConnection
import java.util.concurrent.TimeUnit

/**
 * Syncs through one file on a WebDAV server, such as Nextcloud.
 *
 * Adapted from Anikku's WebDavSyncService (Apache License 2.0). Unlike the original, it never replaces a file it can't
 * read, and reports a sync another device got in the way of as failed.
 */
class WebDavSyncService(
    context: Context,
    json: Json,
    syncPreferences: SyncPreferences,
    private val notifier: SyncNotifier,
    private val protoBuf: ProtoBuf,
) : SyncService(context, json, syncPreferences) {

    private class WebDavException(message: String) : Exception(message)

    private class RemoteFile(val data: SyncData?, val eTag: String)

    private val authorization = Credentials.basic(
        syncPreferences.webDavUsername().get().trim(),
        syncPreferences.webDavPassword().get(),
        Charsets.UTF_8,
    )

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun doSync(syncData: SyncData): Backup? {
        return try {
            val server = serverUrl()
            keepOldFolder(server)
            val folders = folderUrls(server)
            val parent = folders.lastOrNull() ?: server
            // A file under the old name goes on being the one, so that all devices stay on the same file
            val old = parent.newBuilder().addPathSegment(OLD_FILE_NAME).build()
            val file = if (exists(old)) old else parent.newBuilder().addPathSegment(FILE_NAME).build()

            val remote = pull(file)
            // Only a missing file may mean a missing folder
            if (remote.data == null && remote.eTag.isEmpty()) folders.forEach { createFolder(it) }
            val merged = remote.data?.let { mergeSyncData(syncData, it) } ?: syncData
            push(file, merged, remote.eTag)
            merged.backup
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR) { "WebDAV sync failed: ${e.message}" }
            notifier.showSyncError(e.message)
            null
        }
    }

    private fun serverUrl(): HttpUrl {
        val url = syncPreferences.webDavUrl().get().trim().toHttpUrlOrNull()
            ?: throw WebDavException(context.stringResource(TLMR.strings.webdav_invalid_url))
        if (syncPreferences.webDavUsername().get().isBlank() || syncPreferences.webDavPassword().get().isEmpty()) {
            throw WebDavException(context.stringResource(TLMR.strings.webdav_missing_login))
        }
        return url
    }

    /** Every folder on the way to the data, outermost first, since WebDAV only creates one level at a time. */
    private fun folderUrls(server: HttpUrl): List<HttpUrl> =
        syncPreferences.webDavFolder().get().split('/').map { it.trim() }.filter { it.isNotEmpty() }
            .runningFold(server) { parent, name -> parent.newBuilder().addPathSegment(name).build() }
            .drop(1)

    /** Someone who never chose a folder and synced into the old default one stays there. */
    private suspend fun keepOldFolder(server: HttpUrl) {
        val folder = syncPreferences.webDavFolder()
        if (folder.isSet()) return
        val old = server.newBuilder().addPathSegment(OLD_FOLDER).addPathSegment(OLD_FILE_NAME).build()
        if (exists(old)) folder.set(OLD_FOLDER)
    }

    /** Only "not found" means no. Anything else that fails ends the sync, rather than starting a second file. */
    private suspend fun exists(file: HttpUrl): Boolean {
        val request = Request.Builder().url(file).headers(headers().build()).head().build()
        return client.newCall(request).await().use { response ->
            when {
                response.isSuccessful -> true

                response.code == HttpURLConnection.HTTP_NOT_FOUND ||
                    response.code == HttpURLConnection.HTTP_CONFLICT -> false

                else -> throw httpError(response.code)
            }
        }
    }

    private fun headers() = Headers.Builder().add("Authorization", authorization)

    private suspend fun createFolder(url: HttpUrl) {
        val request = Request.Builder().url(url).headers(headers().build()).method("MKCOL", null).build()
        client.newCall(request).await().use { response ->
            // 405 is how servers say that the folder is already there
            if (!response.isSuccessful && response.code != HttpURLConnection.HTTP_BAD_METHOD) {
                throw httpError(response.code)
            }
        }
    }

    private suspend fun pull(file: HttpUrl): RemoteFile {
        val lastETag = syncPreferences.lastSyncEtag().get()
        val headers = headers().apply { if (lastETag.isNotEmpty()) add("If-None-Match", lastETag) }.build()

        return client.newCall(GET(file.toString(), headers)).await().use { response ->
            when {
                response.code == HttpURLConnection.HTTP_NOT_MODIFIED -> RemoteFile(null, lastETag)

                response.code == HttpURLConnection.HTTP_NOT_FOUND ||
                    response.code == HttpURLConnection.HTTP_CONFLICT -> RemoteFile(null, "")

                !response.isSuccessful -> throw httpError(response.code)

                else -> {
                    val backup = try {
                        protoBuf.decodeFromByteArray(Backup.serializer(), response.body.bytes())
                    } catch (e: SerializationException) {
                        logcat(LogPriority.ERROR) { "Unreadable WebDAV sync file: ${e.message}" }
                        throw WebDavException(context.stringResource(TLMR.strings.webdav_unreadable_file, file.pathSegments.last()))
                    }
                    RemoteFile(SyncData(backup = backup), response.headers["ETag"].orEmpty())
                }
            }
        }
    }

    private suspend fun push(file: HttpUrl, syncData: SyncData, eTag: String) {
        val backup = syncData.backup ?: return
        val bytes = protoBuf.encodeToByteArray(Backup.serializer(), backup)
        if (bytes.isEmpty()) throw WebDavException(context.stringResource(MR.strings.empty_backup_error))

        // Servers never match a weak tag here, so sending one would refuse every upload
        val headers = headers()
            .apply { if (eTag.isNotEmpty() && !eTag.startsWith(WEAK_TAG)) add("If-Match", eTag) }
            .build()
        val body = bytes.toRequestBody("application/octet-stream".toMediaType())

        client.newCall(PUT(file.toString(), headers, body)).await().use { response ->
            if (response.code == HttpURLConnection.HTTP_PRECON_FAILED) {
                throw WebDavException(context.stringResource(TLMR.strings.webdav_conflict))
            }
            if (!response.isSuccessful) throw httpError(response.code)
            // Without a tag the next sync downloads the file again instead of trusting an old one
            syncPreferences.lastSyncEtag().set(response.headers["ETag"].orEmpty())
        }
    }

    private fun httpError(code: Int) = WebDavException(
        when (code) {
            HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN ->
                context.stringResource(TLMR.strings.webdav_login_refused)

            else -> context.stringResource(TLMR.strings.webdav_http_error, code)
        },
    )

    private companion object {
        const val FILE_NAME = "ikki_sync.proto"
        const val OLD_FILE_NAME = "neonhub_sync.proto"
        const val OLD_FOLDER = "neonhub"
        const val WEAK_TAG = "W/"
        const val TIMEOUT_SECONDS = 30L
    }
}
