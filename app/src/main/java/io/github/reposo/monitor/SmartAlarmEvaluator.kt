package io.github.reposo.monitor

import java.time.Instant
import java.time.ZoneId

/**
 * Evalúa si conviene adelantar la alarma dentro de la ventana inteligente
 * cuando el acelerómetro detecta sueño ligero o movimiento.
 */
object SmartAlarmEvaluator {

    fun shouldTriggerSmartWake(
        nowMs: Long,
        recentScores: List<Int>,
        alarmEnabled: Boolean,
        alarmHour: Int,
        alarmMinute: Int,
        windowMinutes: Int,
        lastTriggeredDateIso: String,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String? {
        if (!alarmEnabled || windowMinutes <= 0 || recentScores.isEmpty()) return null

        val nowZoned = Instant.ofEpochMilli(nowMs).atZone(zone)
        var targetZoned = nowZoned
            .withHour(alarmHour.coerceIn(0, 23))
            .withMinute(alarmMinute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)
        if (!targetZoned.isAfter(nowZoned)) {
            targetZoned = targetZoned.plusDays(1)
        }

        val targetDateIso = targetZoned.toLocalDate().toString()
        if (lastTriggeredDateIso == targetDateIso) return null

        val targetMs = targetZoned.toInstant().toEpochMilli()
        val windowStartMs = targetMs - windowMinutes * 60_000L
        if (nowMs !in windowStartMs until targetMs) return null

        val isLightSleep = recentScores.last() >= 2 ||
            (recentScores.size >= 3 && recentScores.takeLast(3).count { it >= 1 } >= 2)

        return if (isLightSleep) targetDateIso else null
    }
}
