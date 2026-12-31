package io.github.reposo.data

import java.time.ZoneId
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Estilo de la noche según el patrón de movimiento, el espejo local de los tres
 * tipos de Pokémon Sleep: sosegada (casi todo quieto), sonadora (intermedia) e
 * inquieta (mucho movimiento).
 */
enum class SleepStyle { SOSEGADA, SONADORA, INQUIETA }

/** Media histórica de proporciones de movimiento para clasificar de forma relativa. */
data class StyleBaseline(
    val avgSosegada: Float,
    val avgSonadora: Float,
    val avgInquieta: Float,
    val sampleCount: Int,
)

/** Desglose diario con tope de 100 puntos sumando hasta 2 sesiones por día lógico. */
data class DailyScoreBreakdown(
    val rawScore: Int,
    val effectiveScore: Int,
    val previousPointsToday: Int,
    val isSecondSession: Boolean,
    val isNap: Boolean,
)

/**
 * Resumen de una noche: puntaje 0–100 desglosado en sus tres partes, número de
 * episodios de inquietud y estilo. Lo calcula [SleepAnalysis.analyze] a partir de
 * la sesión y sus buckets de movimiento, sin tocar la base de datos.
 */
data class NightReport(
    val score: Int,
    val durationPart: Int,
    val calmPart: Int,
    val interruptionsPart: Int,
    val interruptions: Int,
    val calmShare: Float,
    val style: SleepStyle,
    val tooShort: Boolean = false,
    val sosegadaShare: Float = 0f,
    val sonadoraShare: Float = 0f,
    val inquietaShare: Float = 0f,
    val isRelativeStyle: Boolean = false,
    val styleReason: String = "",
    val timeToFallAsleepMinutes: Int? = null,
    val isNap: Boolean = false,
)

object SleepAnalysis {

    const val BUCKET_MS = 10_000L
    const val MIN_SESSION_MINUTES = 5
    const val NAP_THRESHOLD_MINUTES = 180
    const val MIN_BASELINE_SESSIONS = 3
    private const val MAX_BASELINE_SESSIONS = 14
    private const val RELATIVE_DELTA_THRESHOLD = 0.04f

    private const val DURATION_MAX = 50
    private const val CALM_MAX = 30
    private const val INTERRUPTIONS_MAX = 20
    private const val INTERRUPTION_COST = 5

    /** Un episodio de inquietud es un minuto o más de movimiento sostenido. */
    private const val EPISODE_BUCKETS = 6

    /** Dos buckets seguidos con un hueco mayor que esto cuentan como rachas separadas. */
    private const val CONTIGUOUS_MS = 2 * BUCKET_MS

    /** Con menos de 5 minutos de muestreo no hay base para juzgar la calidad. */
    private const val MIN_BUCKETS = 30

    private const val DEFAULT_GOAL_MINUTES = 480

    /**
     * Puntaje de una noche, estilo Pokémon Sleep pero con datos propios:
     * - 50 puntos por duración frente al objetivo (dormir de más no puntúa extra).
     * - 30 puntos por quieta: proporción de buckets en calma (score 0 o 1).
     * - 20 puntos que se pierden a razón de 5 por cada episodio largo de inquietud.
     *
     * Sin datos de movimiento (monitor muerto, noches viejas) no se juzga la
     * calidad: mitad de puntos de calma y cero interrupciones.
     */
    fun analyze(
        startMs: Long,
        endMs: Long,
        buckets: List<MovementBucket>,
        goalMinutes: Int,
        baseline: StyleBaseline? = null,
    ): NightReport {
        val durationMinutes = ((endMs - startMs).coerceAtLeast(0) / 60_000L).toInt()
        val isNap = durationMinutes in MIN_SESSION_MINUTES until NAP_THRESHOLD_MINUTES
        if (durationMinutes < MIN_SESSION_MINUTES) {
            return NightReport(
                score = 0,
                durationPart = 0,
                calmPart = 0,
                interruptionsPart = 0,
                interruptions = 0,
                calmShare = 0f,
                style = SleepStyle.SONADORA,
                tooShort = true,
                isNap = isNap,
            )
        }
        val goal = if (goalMinutes > 0) goalMinutes else DEFAULT_GOAL_MINUTES
        val durationPart = (DURATION_MAX * min(1f, durationMinutes.toFloat() / goal)).roundToInt()

        val noche = buckets.filter { it.startMs in startMs until endMs }.sortedBy { it.startMs }
        val sinDatos = noche.size < MIN_BUCKETS

        val sosegadaShare = if (sinDatos) 0f else noche.count { it.score == 0 }.toFloat() / noche.size
        val sonadoraShare = if (sinDatos) 0f else noche.count { it.score == 1 }.toFloat() / noche.size
        val inquietaShare = if (sinDatos) 0f else noche.count { it.score >= 2 }.toFloat() / noche.size

        val calmShare = if (sinDatos) 0.5f else noche.count { it.score <= 1 }.toFloat() / noche.size
        val calmPart = (CALM_MAX * calmShare).roundToInt()

        val interruptions = if (sinDatos) 0 else countInterruptions(noche)
        val interruptionsPart = (INTERRUPTIONS_MAX - INTERRUPTION_COST * interruptions).coerceAtLeast(0)

        val useRelative = !sinDatos && baseline != null && baseline.sampleCount >= MIN_BASELINE_SESSIONS
        val style: SleepStyle
        val styleReason: String

        if (sinDatos) {
            style = SleepStyle.SONADORA
            styleReason = "Sin suficientes datos de movimiento"
        } else if (useRelative) {
            val dSos = sosegadaShare - baseline.avgSosegada
            val dSon = sonadoraShare - baseline.avgSonadora
            val dInq = inquietaShare - baseline.avgInquieta
            val best = listOf(
                SleepStyle.SOSEGADA to dSos,
                SleepStyle.SONADORA to dSon,
                SleepStyle.INQUIETA to dInq,
            ).maxByOrNull { it.second }!!
            if (best.second >= RELATIVE_DELTA_THRESHOLD) {
                style = best.first
                val pct = (best.second * 100f).roundToInt()
                styleReason = when (style) {
                    SleepStyle.SOSEGADA -> "+$pct % más calma que tu media"
                    SleepStyle.SONADORA -> "+$pct % más sueño ligero que tu media"
                    SleepStyle.INQUIETA -> "+$pct % más movimiento que tu media"
                }
            } else {
                style = SleepStyle.SONADORA
                styleReason = "Equilibrada respecto a tu media"
            }
        } else {
            val heavyShare = noche.count { it.score == 3 }.toFloat() / noche.size
            when {
                heavyShare >= 0.15f || calmShare < 0.55f -> {
                    style = SleepStyle.INQUIETA
                    styleReason = "Más movimiento que el umbral base"
                }
                calmShare >= 0.80f -> {
                    style = SleepStyle.SOSEGADA
                    styleReason = "Noche muy tranquila"
                }
                else -> {
                    style = SleepStyle.SONADORA
                    styleReason = "Equilibrio habitual de movimiento"
                }
            }
        }

        val timeToFallAsleep = if (sinDatos) null else estimateTimeToFallAsleep(startMs, noche)

        return NightReport(
            score = (durationPart + calmPart + interruptionsPart).coerceIn(0, 100),
            durationPart = durationPart,
            calmPart = calmPart,
            interruptionsPart = interruptionsPart,
            interruptions = interruptions,
            calmShare = calmShare,
            style = style,
            sosegadaShare = sosegadaShare,
            sonadoraShare = sonadoraShare,
            inquietaShare = inquietaShare,
            isRelativeStyle = useRelative,
            styleReason = styleReason,
            timeToFallAsleepMinutes = timeToFallAsleep,
            isNap = isNap,
        )
    }

    /**
     * Calcula la línea base personal con hasta 14 sesiones previas que tengan
     * suficientes buckets de movimiento. Devuelve null si hay menos de 3.
     */
    fun computeBaseline(
        pastSessions: List<SleepSession>,
        buckets: List<MovementBucket>,
        excludeSessionId: Long? = null,
    ): StyleBaseline? {
        val shares = pastSessions
            .asSequence()
            .filter { it.endMs != null && (excludeSessionId == null || it.id != excludeSessionId) }
            .sortedByDescending { it.startMs }
            .mapNotNull { session ->
                val end = session.endMs ?: return@mapNotNull null
                val slice = buckets.filter { it.startMs in session.startMs until end }
                if (slice.size < MIN_BUCKETS) return@mapNotNull null
                val size = slice.size.toFloat()
                Triple(
                    slice.count { it.score == 0 } / size,
                    slice.count { it.score == 1 } / size,
                    slice.count { it.score >= 2 } / size,
                )
            }
            .take(MAX_BASELINE_SESSIONS)
            .toList()

        if (shares.size < MIN_BASELINE_SESSIONS) return null

        val n = shares.size.toFloat()
        return StyleBaseline(
            avgSosegada = shares.sumOf { it.first.toDouble() }.toFloat() / n,
            avgSonadora = shares.sumOf { it.second.toDouble() }.toFloat() / n,
            avgInquieta = shares.sumOf { it.third.toDouble() }.toFloat() / n,
            sampleCount = shares.size,
        )
    }

    /**
     * Estima el tiempo hasta dormirse buscando el primer bloque de 30 buckets (5 min)
     * con score <= 1, tolerando como máximo 1 bucket con score == 2.
     */
    fun estimateTimeToFallAsleep(
        startMs: Long,
        sessionBuckets: List<MovementBucket>,
    ): Int? {
        val sorted = sessionBuckets.sortedBy { it.startMs }
        if (sorted.size < MIN_BUCKETS) return null

        for (i in 0..sorted.size - MIN_BUCKETS) {
            var toleratedTwo = 0
            var valid = true
            for (j in i until i + MIN_BUCKETS) {
                val s = sorted[j].score
                if (s >= 3) {
                    valid = false
                    break
                }
                if (s == 2) {
                    toleratedTwo++
                    if (toleratedTwo > 1) {
                        valid = false
                        break
                    }
                }
            }
            if (valid) {
                val minutes = ((sorted[i].startMs - startMs).coerceAtLeast(0L) / 60_000L).toInt()
                return minutes.coerceAtLeast(1)
            }
        }
        return null
    }

    /**
     * Construye una curva suave de actividad (0f = sosegada, 1f = inquieta) con
     * interpolación lineal de huecos y promedio móvil de 3 puntos.
     */
    fun buildSleepCurve(
        startMs: Long,
        endMs: Long,
        buckets: List<MovementBucket>,
        targetPoints: Int = 36,
    ): List<Float> {
        val durationMs = endMs - startMs
        if (durationMs <= 0L) return emptyList()
        val slice = buckets.filter { it.startMs in startMs until endMs }
        if (slice.isEmpty()) return emptyList()

        val points = targetPoints.coerceAtLeast(12)
        val raw = arrayOfNulls<Float>(points)
        val grouped = slice.groupBy { bucket ->
            val frac = ((bucket.startMs - startMs).toDouble() / durationMs.toDouble()).coerceIn(0.0, 0.999999)
            (frac * points).toInt().coerceIn(0, points - 1)
        }
        grouped.forEach { (idx, list) ->
            raw[idx] = (list.map { it.score / 3f }.average()).toFloat().coerceIn(0f, 1f)
        }

        // Interpolación lineal para rellenar huecos vacíos.
        val filled = FloatArray(points)
        var lastKnown = -1
        for (i in 0 until points) {
            val v = raw[i]
            if (v != null) {
                filled[i] = v
                if (lastKnown == -1) {
                    for (j in 0 until i) filled[j] = v
                } else if (i - lastKnown > 1) {
                    val startVal = filled[lastKnown]
                    val gap = i - lastKnown
                    for (j in (lastKnown + 1) until i) {
                        val t = (j - lastKnown).toFloat() / gap.toFloat()
                        filled[j] = startVal + (v - startVal) * t
                    }
                }
                lastKnown = i
            }
        }
        if (lastKnown in 0 until (points - 1)) {
            val tailVal = filled[lastKnown]
            for (j in (lastKnown + 1) until points) filled[j] = tailVal
        }

        // Suavizado con promedio móvil de 3 puntos.
        return List(points) { i ->
            val prev = filled[(i - 1).coerceAtLeast(0)]
            val curr = filled[i]
            val next = filled[(i + 1).coerceAtMost(points - 1)]
            ((prev + curr + next) / 3f).coerceIn(0f, 1f)
        }
    }

    /**
     * Evalúa el puntaje efectivo de una sesión considerando hasta 2 sesiones por día
     * lógico (corte 04:00 a. m.) y un tope diario combinado de 100 puntos.
     */
    fun evaluateDailyScore(
        session: SleepSession,
        allSessions: List<SleepSession>,
        buckets: List<MovementBucket>,
        goalMinutes: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): DailyScoreBreakdown {
        val end = session.endMs ?: return DailyScoreBreakdown(0, 0, 0, false, false)
        val durationMin = ((end - session.startMs).coerceAtLeast(0L) / 60_000L).toInt()
        val isNap = durationMin in MIN_SESSION_MINUTES until NAP_THRESHOLD_MINUTES
        val ownReport = analyze(session.startMs, end, buckets, goalMinutes)
        if (ownReport.tooShort) {
            return DailyScoreBreakdown(0, 0, 0, false, isNap)
        }

        val day = SleepClock.logicalSleepDate(session.startMs, zone)
        val earlierSameDay = allSessions
            .filter { other ->
                val otherEnd = other.endMs ?: return@filter false
                if (other.id == session.id) return@filter false
                val sameDay = SleepClock.logicalSleepDate(other.startMs, zone) == day
                val isEarlier = other.startMs < session.startMs ||
                    (other.startMs == session.startMs && other.id < session.id)
                sameDay && isEarlier && ((otherEnd - other.startMs) / 60_000L) >= MIN_SESSION_MINUTES
            }
            .sortedBy { it.startMs }

        val countedPrior = earlierSameDay.take(2)
        val previousPoints = countedPrior.sumOf { other ->
            val otherEnd = other.endMs ?: return@sumOf 0
            analyze(other.startMs, otherEnd, buckets, goalMinutes).score
        }.coerceAtMost(100)

        val isSecondSession = countedPrior.isNotEmpty()
        val effectiveScore = if (countedPrior.size >= 2) {
            0
        } else {
            min(ownReport.score, (100 - previousPoints).coerceAtLeast(0))
        }

        return DailyScoreBreakdown(
            rawScore = ownReport.score,
            effectiveScore = effectiveScore,
            previousPointsToday = previousPoints,
            isSecondSession = isSecondSession,
            isNap = isNap,
        )
    }

    private fun countInterruptions(buckets: List<MovementBucket>): Int {
        var episodes = 0
        var run = 0
        var prevStart = Long.MIN_VALUE
        for (b in buckets) {
            val contiguous = prevStart != Long.MIN_VALUE && b.startMs - prevStart <= CONTIGUOUS_MS
            run = when {
                b.score < 2 -> 0
                contiguous -> run + 1
                else -> 1
            }
            // El episodio se cuenta al llegar al umbral; seguir moviéndose no suma otro.
            if (run == EPISODE_BUCKETS) episodes++
            prevStart = b.startMs
        }
        return episodes
    }
}
