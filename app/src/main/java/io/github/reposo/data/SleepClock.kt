package io.github.reposo.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Utilidades de calendario lógico para el sueño.
 *
 * El día de sueño cambia a las 04:00 a. m. hora local: una noche iniciada a la
 * 01:30 pertenece al mismo día lógico que una iniciada a las 23:30.
 */
object SleepClock {

    private const val DAY_ROLLOVER_HOUR = 4
    private const val MINUTES_PER_DAY = 1440
    private const val HALF_DAY_MINUTES = 720

    const val BEDTIME_WINDOW_EARLY_MINUTES = -90
    const val BEDTIME_WINDOW_LATE_MINUTES = 30

    fun logicalSleepDate(
        epochMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): LocalDate {
        val zoned = Instant.ofEpochMilli(epochMs).atZone(zone)
        val localDate = zoned.toLocalDate()
        return if (zoned.hour < DAY_ROLLOVER_HOUR) localDate.minusDays(1) else localDate
    }

    fun weekStartDate(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Diferencia circular con signo en [-720, +719] minutos respecto a la meta. */
    fun signedBedtimeOffsetMinutes(
        targetHour: Int,
        targetMinute: Int,
        actualHour: Int,
        actualMinute: Int,
    ): Int {
        val target = targetHour * 60 + targetMinute
        val actual = actualHour * 60 + actualMinute
        return (((actual - target + HALF_DAY_MINUTES) % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY - HALF_DAY_MINUTES
    }

    fun isWithinBedtimeWindow(offsetMinutes: Int): Boolean =
        offsetMinutes in BEDTIME_WINDOW_EARLY_MINUTES..BEDTIME_WINDOW_LATE_MINUTES
}
