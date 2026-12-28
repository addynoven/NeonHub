package eu.kanade.tachiyomi.network

import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test

class VerboseLoggingInterceptorTest {

    @Test
    fun `logins never reach the log, even with redaction switched off`() {
        val log = StringBuilder()
        val client = OkHttpClient.Builder()
            .addInterceptor(verboseLoggingInterceptor(redactSensitiveHeaders = false) { log.appendLine(it) })
            // Answers in place of a server
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .addHeader("Set-Cookie", "igneous=secret-set-cookie")
                    .body("".toResponseBody())
                    .build()
            }
            .build()
        val request = Request.Builder()
            .url("https://example.com/")
            .addHeader("Cookie", "ipb_pass_hash=secret-cookie")
            .addHeader("Authorization", "Bearer secret-token")
            .addHeader("X-API-Token", "secret-key")
            .addHeader("Accept", "kept")
            .build()

        client.newCall(request).execute().close()

        log.toString() shouldContain "Accept: kept"
        log.toString() shouldContain "Set-Cookie"
        log.toString() shouldNotContain "secret"
    }
}
