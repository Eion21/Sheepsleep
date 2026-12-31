package io.github.reposo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class MeadowAndBorregodexTest {

    private val zone = ZoneId.of("America/Costa_Rica")

    private fun epoch(day: Int, hour: Int, minute: Int = 0): Long =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `fuerza semanal suma sueno con tope diario, sellos y bonus de relajacion`() {
        val today = LocalDate.of(2026, 12, 30)
        // Lunes 28: sesión de 8h sin datos -> puntaje 85 -> 10_200 fuerza.
        val sessions = listOf(
            SleepSession(1, epoch(28, 22, 30), epoch(29, 6, 30)),
            // Dos sesiones el mismo martes 29: 8h + 8h -> tope diario 100 -> 12_000 fuerza.
            SleepSession(2, epoch(29, 13, 0), epoch(29, 17, 0)),
            SleepSession(3, epoch(29, 22, 0), epoch(30, 6, 0)),
        )
        val stamps = listOf(
            BedtimeStamp("2026-12-28", 1350, 1350, 0, true, 1L),
            BedtimeStamp("2026-12-29", 1350, 1400, 50, false, 1L),
        )
        val windDown = setOf("2026-12-28", "2026-12-30", "2026-12-01") // solo 2 en semana actual

        val status = MeadowEngine.evaluateWeek(
            sessions = sessions,
            buckets = emptyList(),
            stamps = stamps,
            windDownDates = windDown,
            goalMinutes = 480,
            today = today,
            zone = zone,
        )

        assertEquals("2026-12-28", status.weekStartIso)
        assertEquals(185 * 120L, status.sleepStrength)
        assertEquals(1_500L, status.stampStrength)
        assertEquals(1_000L, status.windDownStrength)
        assertEquals(24_700L, status.strength)
        assertEquals(MeadowTier.SUPER, status.tier)
        assertEquals("Súper 2", status.rankLabel)
    }

    @Test
    fun `rangos cubren desde basico 1 hasta maestro 5`() {
        assertEquals("Básico 1", MeadowEngine.statusFromStrength("2026-12-28", 0L).rankLabel)
        assertEquals("Súper 1", MeadowEngine.statusFromStrength("2026-12-28", 15_000L).rankLabel)
        assertEquals("Ultra 1", MeadowEngine.statusFromStrength("2026-12-28", 40_000L).rankLabel)
        val max = MeadowEngine.statusFromStrength("2026-12-28", 200_000L)
        assertEquals("Maestro 5", max.rankLabel)
        assertEquals(1f, max.progressToNext, 0.001f)
    }

    @Test
    fun `borregodex tiene 24 posturas balanceadas y descubrimiento determinista`() {
        assertEquals(24, BorregodexCatalog.all.size)
        assertEquals(8, BorregodexCatalog.all.count { it.style == SleepStyle.SOSEGADA })
        assertEquals(8, BorregodexCatalog.all.count { it.style == SleepStyle.SONADORA })
        assertEquals(8, BorregodexCatalog.all.count { it.style == SleepStyle.INQUIETA })

        val shortReport = NightReport(0, 0, 0, 0, 0, 0f, SleepStyle.SONADORA, tooShort = true)
        assertTrue(BorregodexEngine.discoverForNight(10L, shortReport, 500_000L, emptySet()).isEmpty())

        val validReport = NightReport(90, 50, 20, 20, 0, 0.9f, SleepStyle.SOSEGADA)
        val firstRun = BorregodexEngine.discoverForNight(42L, validReport, 3_000_000L, emptySet())
        val secondRun = BorregodexEngine.discoverForNight(42L, validReport, 3_000_000L, emptySet())
        assertEquals(5, firstRun.size)
        assertEquals(firstRun.map { it.pose.id }, secondRun.map { it.pose.id })
        assertTrue(firstRun.count { it.pose.stars == 4 } <= 1)
        assertEquals(firstRun.size, firstRun.map { it.pose.id }.distinct().size)
        assertTrue(firstRun.all { it.pose.minPower <= 3_000_000L })
    }

    @Test
    fun `escenas nocturnas se desbloquean por cantidad de posturas`() {
        assertTrue(NightScene.PRADO_ESTRELLADO.isUnlocked(0))
        assertFalse(NightScene.PLAYA_LUNAR.isUnlocked(2))
        assertTrue(NightScene.PLAYA_LUNAR.isUnlocked(3))
        assertTrue(NightScene.BOSQUE_LUCIERNAGAS.isUnlocked(7))
        assertTrue(NightScene.CABANA_NEVADA.isUnlocked(12))
    }
}
