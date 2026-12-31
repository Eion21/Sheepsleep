package io.github.reposo.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** Sello diario ganado al empezar una sesión dentro de la ventana de hora de dormir. */
@Entity(tableName = "bedtime_stamps")
data class BedtimeStamp(
    @PrimaryKey val dateIso: String,
    val targetMinuteOfDay: Int,
    val actualMinuteOfDay: Int,
    val offsetMinutes: Int,
    val onTime: Boolean,
    val earnedAtMs: Long,
)

@Dao
interface BedtimeStampDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(stamp: BedtimeStamp): Long

    @Query("SELECT * FROM bedtime_stamps ORDER BY dateIso DESC")
    fun observeAll(): Flow<List<BedtimeStamp>>

    @Query("DELETE FROM bedtime_stamps")
    suspend fun deleteAll()
}

enum class RegularityGrade(val letter: String, val label: String) {
    S("S", "Ritmo estelar"),
    A("A", "Muy constante"),
    B("B", "Buen ritmo"),
    C("C", "Algo variable"),
    D("D", "Horario irregular"),
}

data class StampDayStatus(
    val dateIso: String,
    val dayLabel: String,
    val stamped: Boolean,
    val isToday: Boolean,
)

data class WeekStampCardState(
    val weekStartIso: String,
    val days: List<StampDayStatus>,
    val weeklyCount: Int,
    val totalOnTime: Int,
    val completedCards: Int,
)

object BedtimeStampEngine {

    private const val MIN_MAIN_SESSION_MS = 30L * 60_000L
    private const val MINUTES_PER_DAY = 1440.0
    private val DAY_LABELS = listOf("L", "M", "X", "J", "V", "S", "D")

    fun evaluateStamp(
        startMs: Long,
        bedtimeHour: Int,
        bedtimeMinute: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): BedtimeStamp {
        val zoned = Instant.ofEpochMilli(startMs).atZone(zone)
        val dateIso = SleepClock.logicalSleepDate(startMs, zone).toString()
        val offset = SleepClock.signedBedtimeOffsetMinutes(
            targetHour = bedtimeHour,
            targetMinute = bedtimeMinute,
            actualHour = zoned.hour,
            actualMinute = zoned.minute,
        )
        return BedtimeStamp(
            dateIso = dateIso,
            targetMinuteOfDay = bedtimeHour * 60 + bedtimeMinute,
            actualMinuteOfDay = zoned.hour * 60 + zoned.minute,
            offsetMinutes = offset,
            onTime = SleepClock.isWithinBedtimeWindow(offset),
            earnedAtMs = startMs,
        )
    }

    /**
     * Evalúa la regularidad de los últimos 7 días lógicos a partir del punto medio
     * circular del sueño de las sesiones principales (>= 30 min).
     */
    fun computeWeeklyRegularity(
        sessions: List<SleepSession>,
        zone: ZoneId = ZoneId.systemDefault(),
        today: LocalDate = SleepClock.logicalSleepDate(System.currentTimeMillis(), zone),
    ): RegularityGrade? {
        val cutoffDate = today.minusDays(6)
        val mainNights = sessions
            .filter { s ->
                val end = s.endMs ?: return@filter false
                if (end - s.startMs < MIN_MAIN_SESSION_MS) return@filter false
                val date = SleepClock.logicalSleepDate(s.startMs, zone)
                !date.isBefore(cutoffDate) && !date.isAfter(today)
            }
            .groupBy { SleepClock.logicalSleepDate(it.startMs, zone) }
            .values
            .mapNotNull { list -> list.maxByOrNull { (it.endMs ?: it.startMs) - it.startMs } }

        if (mainNights.size < 2) return null

        val angles = mainNights.map { session ->
            val end = session.endMs ?: session.startMs
            val midMs = session.startMs + (end - session.startMs) / 2L
            val z = Instant.ofEpochMilli(midMs).atZone(zone)
            val minuteOfDay = z.hour * 60.0 + z.minute + z.second / 60.0
            (minuteOfDay / MINUTES_PER_DAY) * 2.0 * PI
        }

        val meanSin = angles.sumOf { sin(it) } / angles.size
        val meanCos = angles.sumOf { cos(it) } / angles.size
        val r = sqrt(meanSin * meanSin + meanCos * meanCos).coerceIn(1e-6, 1.0)
        // Desviación estándar circular (Mardia) convertida de radianes a minutos del día.
        val stdRad = sqrt((-2.0 * ln(r)).coerceAtLeast(0.0))
        val spreadMin = (stdRad / (2.0 * PI)) * MINUTES_PER_DAY

        return when {
            spreadMin <= 30.0 && mainNights.size >= 5 -> RegularityGrade.S
            spreadMin <= 60.0 && mainNights.size >= 4 -> RegularityGrade.A
            spreadMin <= 95.0 -> RegularityGrade.B
            spreadMin <= 140.0 -> RegularityGrade.C
            else -> RegularityGrade.D
        }
    }

    fun weekCardState(
        stamps: List<BedtimeStamp>,
        today: LocalDate,
    ): WeekStampCardState {
        val weekStart = SleepClock.weekStartDate(today)
        val onTimeDates = stamps.asSequence().filter { it.onTime }.map { it.dateIso }.toSet()
        val days = (0L..6L).map { offset ->
            val date = weekStart.plusDays(offset)
            val iso = date.toString()
            StampDayStatus(
                dateIso = iso,
                dayLabel = DAY_LABELS[offset.toInt()],
                stamped = iso in onTimeDates,
                isToday = date == today,
            )
        }
        val totalOnTime = onTimeDates.size
        return WeekStampCardState(
            weekStartIso = weekStart.toString(),
            days = days,
            weeklyCount = days.count { it.stamped },
            totalOnTime = totalOnTime,
            completedCards = totalOnTime / 7,
        )
    }
}
