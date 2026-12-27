package eu.kanade.tachiyomi.source.novel

import java.net.UnknownHostException

private val NO_RESPONSE = Regex("""(?:Error: )?(.+?) request failed \(HTTP 0\)""")

/**
 * Turns a plugin's JavaScript error into an exception fit to show: no stack trace, and a request
 * that got no answer (HTTP 0) becomes [UnknownHostException], which the app already words as
 * "no internet" or "couldn't reach the site".
 */
internal fun pluginError(raw: String): Exception {
    val message = raw.lineSequence()
        .takeWhile { !it.trimStart().startsWith("at ") }
        .joinToString("\n")
        .trim()
    val site = NO_RESPONSE.find(message)?.groupValues?.get(1)
    return if (site != null) UnknownHostException(site) else IllegalStateException(message.ifEmpty { raw })
}
