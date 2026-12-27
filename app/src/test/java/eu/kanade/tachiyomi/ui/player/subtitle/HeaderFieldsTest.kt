package eu.kanade.tachiyomi.ui.player.subtitle

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HeaderFieldsTest {

    @Test
    fun `commas inside a value survive`() {
        val headers = parseHeaderFields("""user-agent: A (KHTML\, like Gecko),authorization: Bearer x""")
        assertEquals("A (KHTML, like Gecko)", headers["user-agent"])
        assertEquals("Bearer x", headers["authorization"])
    }
}
