package tachiyomi.domain.easteregg

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** From 3:00 up to, but not including, 5:00. */
fun isNightOwlTime(time: LocalTime): Boolean = time.hour in 3..4

/**
 * How many full years after [installed] the birthday to celebrate is, or `null` when there is none:
 * the first year is not over, or that year was already [celebrated].
 */
fun birthdayToCelebrate(installed: LocalDate, today: LocalDate, celebrated: Int): Int? =
    ChronoUnit.YEARS.between(installed, today).toInt().takeIf { it >= 1 && it > celebrated }
