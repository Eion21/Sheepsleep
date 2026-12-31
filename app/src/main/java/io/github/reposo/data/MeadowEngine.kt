package io.github.reposo.data

import java.time.LocalDate
import java.time.ZoneId

enum class MeadowTier(val label: String) {
    BASICO("Básico"),
    SUPER("Súper"),
    ULTRA("Ultra"),
    MAESTRO("Maestro"),
}

enum class NightScene(
    val id: String,
    val title: String,
    val subtitle: String,
    val requiredPoses: Int,
) {
    PRADO_ESTRELLADO("prado", "Prado estrellado", "Cielo lavanda y estrellas serenas", 0),
    PLAYA_LUNAR("playa", "Playa lunar", "Brisa nocturna y reflejos en el agua", 3),
    BOSQUE_LUCIERNAGAS("bosque", "Bosque de luciérnagas", "Pinos en penumbra y luces doradas", 7),
    CABANA_NEVADA("cabana", "Cabaña nevada", "Nieve suave y refugio cálido", 12);

    fun isUnlocked(discoveredCount: Int): Boolean = discoveredCount >= requiredPoses

    companion object {
        fun fromId(id: String): NightScene =
            entries.firstOrNull { it.id == id } ?: PRADO_ESTRELLADO
    }
}

data class MeadowStatus(
    val weekStartIso: String,
    val strength: Long,
    val tier: MeadowTier,
    val subRank: Int,
    val rankLabel: String,
    val progressToNext: Float,
    val nextRankStrength: Long?,
    val sleepStrength: Long,
    val stampStrength: Long,
    val windDownStrength: Long,
)

private data class RankThreshold(val tier: MeadowTier, val subRank: Int, val minStrength: Long)

object MeadowEngine {

    const val STRENGTH_PER_SCORE_POINT = 120L
    const val STRENGTH_PER_STAMP = 1_500L
    const val STRENGTH_PER_WIND_DOWN = 500L
    const val MIN_BASE_STRENGTH = 1_000L

    private val thresholds: List<RankThreshold> = listOf(
        RankThreshold(MeadowTier.BASICO, 1, 0L),
        RankThreshold(MeadowTier.BASICO, 2, 2_500L),
        RankThreshold(MeadowTier.BASICO, 3, 5_500L),
        RankThreshold(MeadowTier.BASICO, 4, 9_000L),
        RankThreshold(MeadowTier.BASICO, 5, 12_000L),
        RankThreshold(MeadowTier.SUPER, 1, 15_000L),
        RankThreshold(MeadowTier.SUPER, 2, 20_000L),
        RankThreshold(MeadowTier.SUPER, 3, 25_000L),
        RankThreshold(MeadowTier.SUPER, 4, 30_000L),
        RankThreshold(MeadowTier.SUPER, 5, 35_000L),
        RankThreshold(MeadowTier.ULTRA, 1, 40_000L),
        RankThreshold(MeadowTier.ULTRA, 2, 46_000L),
        RankThreshold(MeadowTier.ULTRA, 3, 52_000L),
        RankThreshold(MeadowTier.ULTRA, 4, 58_000L),
        RankThreshold(MeadowTier.ULTRA, 5, 64_000L),
        RankThreshold(MeadowTier.MAESTRO, 1, 70_000L),
        RankThreshold(MeadowTier.MAESTRO, 2, 80_000L),
        RankThreshold(MeadowTier.MAESTRO, 3, 90_000L),
        RankThreshold(MeadowTier.MAESTRO, 4, 100_000L),
        RankThreshold(MeadowTier.MAESTRO, 5, 115_000L),
    )

    fun evaluateWeek(
        sessions: List<SleepSession>,
        buckets: List<MovementBucket>,
        stamps: List<BedtimeStamp>,
        windDownDates: Set<String>,
        goalMinutes: Int,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): MeadowStatus {
        val weekStart = SleepClock.weekStartDate(today)
        val weekEnd = weekStart.plusDays(6)
        val weekDates = (0L..6L).map { weekStart.plusDays(it).toString() }.toSet()

        val dailyScores = sessions
            .filter { s ->
                s.endMs != null &&
                    SleepClock.logicalSleepDate(s.startMs, zone).let { !it.isBefore(weekStart) && !it.isAfter(weekEnd) }
            }
            .groupBy { SleepClock.logicalSleepDate(it.startMs, zone) }
            .values
            .sumOf { daySessions ->
                val raw = daySessions
                    .sortedBy { it.startMs }
                    .take(2)
                    .sumOf { s ->
                        val end = s.endMs ?: return@sumOf 0
                        val report = SleepAnalysis.analyze(s.startMs, end, buckets, goalMinutes)
                        if (report.tooShort) 0 else report.score
                    }
                raw.coerceAtMost(100)
            }

        val sleepStrength = dailyScores * STRENGTH_PER_SCORE_POINT
        val stampCount = stamps
            .asSequence()
            .filter { it.onTime && it.dateIso in weekDates }
            .map { it.dateIso }
            .distinct()
            .count()
        val stampStrength = stampCount * STRENGTH_PER_STAMP
        val windDownCount = windDownDates.count { it in weekDates }
        val windDownStrength = windDownCount * STRENGTH_PER_WIND_DOWN

        val total = sleepStrength + stampStrength + windDownStrength
        return statusFromStrength(
            weekStartIso = weekStart.toString(),
            total = total,
            sleepStrength = sleepStrength,
            stampStrength = stampStrength,
            windDownStrength = windDownStrength,
        )
    }

    fun statusFromStrength(
        weekStartIso: String,
        total: Long,
        sleepStrength: Long = total,
        stampStrength: Long = 0L,
        windDownStrength: Long = 0L,
    ): MeadowStatus {
        val currentIdx = thresholds.indexOfLast { total >= it.minStrength }.coerceAtLeast(0)
        val current = thresholds[currentIdx]
        val next = thresholds.getOrNull(currentIdx + 1)
        val progress = if (next == null) {
            1f
        } else {
            val span = (next.minStrength - current.minStrength).coerceAtLeast(1L)
            ((total - current.minStrength).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
        return MeadowStatus(
            weekStartIso = weekStartIso,
            strength = total,
            tier = current.tier,
            subRank = current.subRank,
            rankLabel = "${current.tier.label} ${current.subRank}",
            progressToNext = progress,
            nextRankStrength = next?.minStrength,
            sleepStrength = sleepStrength,
            stampStrength = stampStrength,
            windDownStrength = windDownStrength,
        )
    }

    fun drowsyPower(meadowStrength: Long, effectiveScore: Int): Long =
        meadowStrength.coerceAtLeast(MIN_BASE_STRENGTH) * effectiveScore.coerceIn(0, 100)
}
