package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.sync.SyncNotifier
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.i18n.stringResource
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

class WebDavSyncServiceTest {

    private val notifier = mockk<SyncNotifier>(relaxed = true)
    private val requests = CopyOnWriteArrayList<String>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

    private var stored: ByteArray? = null
    private var tag = "\"one\""
    private var refuseUpload = false
    private var lastETag = ""
    private var sentIfMatch: String? = null
    private val oldFiles = mutableSetOf<String>()
    private var folder = "/apps/ikki/"
    private var folderChosen = true

    @BeforeEach
    fun start() {
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        server.createContext("/dav") { it.answer() }
        server.start()
    }

    @AfterEach
    fun stop() {
        server.stop(0)
        unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
    }

    @Test
    fun `the first sync creates each folder and uploads the library`() = runTest {
        service().doSync(library("/local"))?.urls() shouldBe listOf("/local")

        requests shouldContainExactly listOf(
            "HEAD /dav/apps/ikki/neonhub_sync.proto",
            "GET /dav/apps/ikki/ikki_sync.proto",
            "MKCOL /dav/apps",
            "MKCOL /dav/apps/ikki",
            "PUT /dav/apps/ikki/ikki_sync.proto",
        )
        storedUrls() shouldBe listOf("/local")
        lastETag shouldBe "\"one\""
    }

    @Test
    fun `a file under the old name goes on being used`() = runTest {
        stored = encode(library("/remote"))
        oldFiles += "/dav/apps/ikki/neonhub_sync.proto"

        service().doSync(library("/local"))

        requests.last() shouldBe "PUT /dav/apps/ikki/neonhub_sync.proto"
    }

    @Test
    fun `without a chosen folder the old one is kept when it has the file`() = runTest {
        folder = "ikki"
        folderChosen = false
        stored = encode(library("/remote"))
        oldFiles += "/dav/neonhub/neonhub_sync.proto"

        service().doSync(library("/local"))

        folder shouldBe "neonhub"
        requests.last() shouldBe "PUT /dav/neonhub/neonhub_sync.proto"
    }

    @Test
    fun `entries of both devices are kept`() = runTest {
        stored = encode(library("/remote"))

        service().doSync(library("/local"))?.urls().orEmpty() shouldContainExactlyInAnyOrder
            listOf("/local", "/remote")

        storedUrls() shouldContainExactlyInAnyOrder listOf("/local", "/remote")
        sentIfMatch shouldBe "\"one\""
    }

    @Test
    fun `a file that can't be read is left alone`() = runTest {
        val unreadable = "<html>not a backup</html>".toByteArray()
        stored = unreadable

        service().doSync(library("/local")) shouldBe null

        stored shouldBe unreadable
        verify(exactly = 1) { notifier.showSyncError(any()) }
    }

    @Test
    fun `an upload another device got ahead of is a failed sync`() = runTest {
        stored = encode(library("/remote"))
        refuseUpload = true

        service().doSync(library("/local")) shouldBe null

        lastETag shouldBe ""
        verify(exactly = 1) { notifier.showSyncError(any()) }
    }

    @Test
    fun `a weak tag isn't sent with the upload`() = runTest {
        stored = encode(library("/remote"))
        tag = "W/\"one\""

        service().doSync(library("/local"))

        sentIfMatch shouldBe null
        storedUrls() shouldContainExactlyInAnyOrder listOf("/local", "/remote")
    }

    @Test
    fun `missing settings fail with one error and no request`() = runTest {
        service(password = "").doSync(library("/local")) shouldBe null
        service(url = "").doSync(library("/local")) shouldBe null

        requests shouldBe emptyList()
        verify(exactly = 2) { notifier.showSyncError(any()) }
    }

    private fun HttpExchange.answer() {
        requests += "$requestMethod $requestURI"
        val body = requestBody.readBytes()
        val current = stored
        when (requestMethod) {
            "HEAD" -> reply(if (requestURI.path in oldFiles) 200 else 404)

            "MKCOL" -> reply(201)

            "PUT" -> {
                sentIfMatch = requestHeaders.getFirst("If-Match")
                if (refuseUpload) {
                    reply(412)
                } else {
                    stored = body
                    reply(201)
                }
            }

            else -> if (current == null) reply(404) else reply(200, current)
        }
    }

    private fun HttpExchange.reply(code: Int, body: ByteArray = ByteArray(0)) {
        responseHeaders.add("ETag", tag)
        sendResponseHeaders(code, if (body.isEmpty()) -1 else body.size.toLong())
        if (body.isNotEmpty()) responseBody.write(body)
        close()
    }

    private fun service(
        url: String = "http://127.0.0.1:${server.address.port}/dav",
        password: String = "secret",
    ): WebDavSyncService {
        val context = mockk<Context>()
        every { context.stringResource(any()) } returns "error"
        every { context.stringResource(any(), *anyVararg()) } returns "error"
        val preferences = mockk<SyncPreferences> {
            every { uniqueDeviceID() } returns "test"
            every { webDavUrl().get() } returns url
            every { webDavUsername().get() } returns "user"
            every { webDavPassword().get() } returns password
            every { webDavFolder().get() } answers { folder }
            every { webDavFolder().isSet() } answers { folderChosen }
            every { webDavFolder().set(any()) } answers { folder = firstArg() }
            every { lastSyncEtag().get() } answers { lastETag }
            every { lastSyncEtag().set(any()) } answers { lastETag = firstArg() }
        }
        return WebDavSyncService(context, Json, preferences, notifier, ProtoBuf)
    }

    private fun library(url: String) =
        SyncData(backup = Backup(backupManga = listOf(BackupManga(source = 1, url = url, title = url))))

    private fun encode(data: SyncData) = ProtoBuf.encodeToByteArray(Backup.serializer(), data.backup!!)

    private fun storedUrls() = ProtoBuf.decodeFromByteArray(Backup.serializer(), stored!!).urls()

    private fun Backup.urls() = backupManga.map { it.url }
}
