package io.github.reposo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class BedtimeStampsTest {

    private val zone = ZoneId.of("America/Costa_Rica")

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `cruce de medianoche calcula offset circular correcto`() {
        assertEquals(20, SleepClock.signedBedtimeOffsetMinutes(23, 45, 0, 5))
        assertEquals(-45, SleepClock.signedBedtimeOffsetMinutes(0, 15, 23, 30))
        assertEquals(40, SleepClock.signedBedtimeOffsetMinutes(23, 30, 0, 10))
        assertTrue(SleepClock.isWithinBedtimeWindow(20))
        assertTrue(SleepClock.isWithinBedtimeWindow(-45))
        assertFalse(SleepClock.isWithinBedtimeWindow(40))
        assertFalse(SleepClock.isWithinBedtimeWindow(-95))
    }

    @Test
    fun `fecha logica cambia a las 04 am`() {
        val lateNight = epoch(2026, 12, 30, 1, 30)
        val afterRollover = epoch(2026, 12, 30, 4, 1)
        assertEquals(LocalDate.of(2026, 12, 29), SleepClock.logicalSleepDate(lateNight, zone))
        assertEquals(LocalDate.of(2026, 12, 30), SleepClock.logicalSleepDate(afterRollover, zone))
    }

    @Test
    fun `cartilla semanal cuenta sellos de la semana y cartillas completas`() {
        val today = LocalDate.of(2026, 12, 30) // miércoles
        val stamps = (0..6).map { offset ->
            BedtimeStamp(
                dateIso = LocalDate.of(2026, 12, 21).plusDays(offset.toLong()).toString(),
                targetMinuteOfDay = 1350,
                actualMinuteOfDay = 1350,
                offsetMinutes = 0,
                onTime = true,
                earnedAtMs = 1L,
            )
        } + listOf(
            BedtimeStamp("2026-12-28", 1350, 1350, 0, true, 1L),
            BedtimeStamp("2026-12-29", 1350, 1400, 50, false, 1L),
            BedtimeStamp("2026-12-30", 1350, 1340, -10, true, 1L),
        )

        val card = BedtimeStampEngine.weekCardState(stamps, today)
        assertEquals("2026-12-28", card.weekStartIso)
        assertEquals(2, card.weeklyCount)
        assertEquals(9, card.totalOnTime)
        assertEquals(1, card.completedCards)
        assertTrue(card.days[0].stamped)
        assertFalse(card.days[1].stamped)
        assertTrue(card.days[2].stamped)
    }

    @Test
    fun `regularidad semanal evalua grados S y D y null con pocas noches`() {
        val today = LocalDate.of(2026, 12, 30)
        val oneNight = listOf(
            SleepSession(1, epoch(2026, 12, 29, 23, 0), epoch(2026, 12, 30, 7, 0)),
        )
        assertNull(BedtimeStampEngine.computeWeeklyRegularity(oneNight, zone, today))

        val steadyNights = (25..29).mapIndexed { idx, day ->
            SleepSession(idx.toLong() + 1, epoch(2026, 12, day, 23, 0), epoch(2026, 12, day + 1, 7, 0))
        }
        assertEquals(RegularityGrade.S, BedtimeStampEngine.computeWeeklyRegularity(steadyNights, zone, today))

        val erraticNights = listOf(
            SleepSession(1, epoch(2026, 12, 25, 20, 0), epoch(2026, 12, 26, 4, 0)),
            SleepSession(2, epoch(2026, 12, 26, 2, 0), epoch(2026, 12, 26, 10, 0)),
            SleepSession(3, epoch(2026, 12, 27, 21, 0), epoch(2026, 12, 28, 5, 0)),
            SleepSession(4, epoch(2026, 12, 29, 3, 0), epoch(2026, 12, 29, 11, 0)),
        )
        assertEquals(RegularityGrade.D, BedtimeStampEngine.computeWeeklyRegularity(erraticNights, zone, today))
    }
}
