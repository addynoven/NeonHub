package eu.kanade.tachiyomi.network

import okhttp3.logging.HttpLoggingInterceptor

/** The header logger of verbose logging. */
internal fun verboseLoggingInterceptor(
    redactSensitiveHeaders: Boolean,
    logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT,
) = HttpLoggingInterceptor(logger).apply {
    level = HttpLoggingInterceptor.Level.HEADERS
    // These carry logins (E-Hentai cookies, tokens, the sync key), so they never reach a log
    redactHeader("Cookie")
    redactHeader("Set-Cookie")
    redactHeader("Authorization")
    redactHeader("X-API-Token")
    if (redactSensitiveHeaders) {
        redactHeader("Auth")
    }
}
