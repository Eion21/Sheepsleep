package io.github.reposo.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class SmartAlarmEvaluatorTest {

    private val zone = ZoneId.of("America/Costa_Rica")

    private fun epoch(day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `dispara en ventana inteligente cuando hay sueno ligero`() {
        val result = SmartAlarmEvaluator.shouldTriggerSmartWake(
            nowMs = epoch(30, 6, 50),
            recentScores = listOf(0, 1, 1),
            alarmEnabled = true,
            alarmHour = 7,
            alarmMinute = 0,
            windowMinutes = 15,
            lastTriggeredDateIso = "",
            zone = zone,
        )
        assertEquals("2026-12-30", result)
    }

    @Test
    fun `no dispara en sueno profundo dentro de la ventana`() {
        val result = SmartAlarmEvaluator.shouldTriggerSmartWake(
            nowMs = epoch(30, 6, 50),
            recentScores = listOf(0, 0, 0),
            alarmEnabled = true,
            alarmHour = 7,
            alarmMinute = 0,
            windowMinutes = 15,
            lastTriggeredDateIso = "",
            zone = zone,
        )
        assertNull(result)
    }

    @Test
    fun `no dispara fuera de ventana ni si ya disparo hoy`() {
        val tooEarly = SmartAlarmEvaluator.shouldTriggerSmartWake(
            nowMs = epoch(30, 6, 30),
            recentScores = listOf(3, 3, 3),
            alarmEnabled = true,
            alarmHour = 7,
            alarmMinute = 0,
            windowMinutes = 15,
            lastTriggeredDateIso = "",
            zone = zone,
        )
        assertNull(tooEarly)

        val alreadyFired = SmartAlarmEvaluator.shouldTriggerSmartWake(
            nowMs = epoch(30, 6, 55),
            recentScores = listOf(2, 2, 2),
            alarmEnabled = true,
            alarmHour = 7,
            alarmMinute = 0,
            windowMinutes = 15,
            lastTriggeredDateIso = "2026-12-30",
            zone = zone,
        )
        assertNull(alreadyFired)
    }
}
