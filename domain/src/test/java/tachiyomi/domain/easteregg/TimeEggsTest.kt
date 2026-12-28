package tachiyomi.domain.easteregg

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime

class TimeEggsTest {

    private val installed = LocalDate.of(2026, 3, 10)

    @Test
    fun `night owl runs from 3 to 5`() {
        assertFalse(isNightOwlTime(LocalTime.of(2, 59)))
        assertTrue(isNightOwlTime(LocalTime.of(3, 0)))
        assertTrue(isNightOwlTime(LocalTime.of(4, 59)))
        assertFalse(isNightOwlTime(LocalTime.of(5, 0)))
    }

    @Test
    fun `no birthday before the first year is over`() {
        assertNull(birthdayToCelebrate(installed, installed, 0))
        assertNull(birthdayToCelebrate(installed, LocalDate.of(2027, 3, 9), 0))
    }

    @Test
    fun `birthday shows on the day or at the first open after it, once a year`() {
        assertEquals(1, birthdayToCelebrate(installed, LocalDate.of(2027, 3, 10), 0))
        assertEquals(1, birthdayToCelebrate(installed, LocalDate.of(2027, 8, 1), 0))
        assertNull(birthdayToCelebrate(installed, LocalDate.of(2027, 8, 2), 1))
        assertEquals(2, birthdayToCelebrate(installed, LocalDate.of(2028, 3, 10), 1))
    }

    @Test
    fun `a leap day install has its birthday on 1 March`() {
        val leap = LocalDate.of(2028, 2, 29)
        assertNull(birthdayToCelebrate(leap, LocalDate.of(2029, 2, 28), 0))
        assertEquals(1, birthdayToCelebrate(leap, LocalDate.of(2029, 3, 1), 0))
    }
}
