package eu.kanade.tachiyomi.source.novel

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.net.UnknownHostException

class PluginErrorsTest {

    @Test
    fun `a request with no answer becomes an unreachable site`() {
        val error = pluginError(
            "Error: Royal Road request failed (HTTP 0). Try again later.\n    at https://localhost/:1624:19668",
        )
        assertEquals(UnknownHostException::class, error::class)
        assertEquals("Royal Road", error.message)
    }

    @Test
    fun `other plugin errors keep their message without the stack`() {
        val error = pluginError("TypeError: x is undefined\n    at Object.next (https://localhost/:1:2)\n    at i")
        assertEquals("TypeError: x is undefined", error.message)
    }
}
