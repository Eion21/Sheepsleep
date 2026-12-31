package io.github.reposo.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlin.random.Random

@Entity(tableName = "borrega_discoveries")
data class BorregaDiscovery(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val poseId: String,
    val discoveredAtMs: Long,
    val drowsyPower: Long,
)

@Dao
interface BorregaDiscoveryDao {
    @Insert
    suspend fun insertAll(discoveries: List<BorregaDiscovery>)

    @Query("SELECT * FROM borrega_discoveries ORDER BY discoveredAtMs DESC")
    fun observeAll(): Flow<List<BorregaDiscovery>>

    @Query("SELECT * FROM borrega_discoveries WHERE sessionId = :sessionId ORDER BY id ASC")
    suspend fun forSession(sessionId: Long): List<BorregaDiscovery>

    @Query("DELETE FROM borrega_discoveries WHERE sessionId = :sessionId")
    suspend fun deleteForSession(sessionId: Long)

    @Query("DELETE FROM borrega_discoveries")
    suspend fun deleteAll()
}

enum class SheepPoseVisual {
    CURLED_BALL,
    BELLY_UP,
    CLOUD_FLOAT,
    STAR_GAZE,
    SCARF_COZY,
    EAR_FLOP,
    MOON_CRADLE,
    ATOP_GUARDIAN,
}

data class BorregaPose(
    val id: String,
    val number: Int,
    val name: String,
    val poseTitle: String,
    val style: SleepStyle,
    val stars: Int,
    val minPower: Long,
    val description: String,
    val woolColorHex: Long,
    val accentColorHex: Long,
    val visual: SheepPoseVisual,
)

data class DiscoveredPoseResult(
    val pose: BorregaPose,
    val isNew: Boolean,
)

object BorregodexCatalog {

    val all: List<BorregaPose> = listOf(
        // SOSEGADA (8 posturas: 2x1★, 2x2★, 2x3★, 2x4★)
        BorregaPose(
            id = "sos_01", number = 1, name = "Ovejita Ovillo", poseTitle = "Hecha bolita",
            style = SleepStyle.SOSEGADA, stars = 1, minPower = 0L,
            description = "Se enrosca tanto en su propia lana que parece una nube redonda.",
            woolColorHex = 0xFFF7F2FF, accentColorHex = 0xFF9C8CE8, visual = SheepPoseVisual.CURLED_BALL,
        ),
        BorregaPose(
            id = "sos_02", number = 2, name = "Copo Sereno", poseTitle = "Orejas caídas",
            style = SleepStyle.SOSEGADA, stars = 1, minPower = 0L,
            description = "Apoya la barbilla en el pasto tibio y no se mueve en toda la noche.",
            woolColorHex = 0xFFEFF6FF, accentColorHex = 0xFF7FA6E8, visual = SheepPoseVisual.EAR_FLOP,
        ),
        BorregaPose(
            id = "sos_03", number = 3, name = "Bufanda Tibia", poseTitle = "Arropada",
            style = SleepStyle.SOSEGADA, stars = 2, minPower = 150_000L,
            description = "Se envuelve con una bufanda tejida de lavanda para conservar la calma.",
            woolColorHex = 0xFFFDF0F5, accentColorHex = 0xFFD987A8, visual = SheepPoseVisual.SCARF_COZY,
        ),
        BorregaPose(
            id = "sos_04", number = 4, name = "Suspiro Dulce", poseTitle = "Panza al cielo",
            style = SleepStyle.SOSEGADA, stars = 2, minPower = 150_000L,
            description = "Solo se deja ver boca arriba cuando el prado está completamente quieto.",
            woolColorHex = 0xFFF5F9F0, accentColorHex = 0xFF8CC49B, visual = SheepPoseVisual.BELLY_UP,
        ),
        BorregaPose(
            id = "sos_05", number = 5, name = "Nube Serena", poseTitle = "Flotando en calma",
            style = SleepStyle.SOSEGADA, stars = 3, minPower = 600_000L,
            description = "Su lana es tan ligera que parece mecerse a dos palmos de la hierba.",
            woolColorHex = 0xFFEAE8FF, accentColorHex = 0xFF7868D8, visual = SheepPoseVisual.CLOUD_FLOAT,
        ),
        BorregaPose(
            id = "sos_06", number = 6, name = "Vigía de Estrellas", poseTitle = "Bajo la luna",
            style = SleepStyle.SOSEGADA, stars = 3, minPower = 600_000L,
            description = "Se duerme mirando al cielo despejado con una sonrisa tranquila.",
            woolColorHex = 0xFFEAF3FA, accentColorHex = 0xFF5FA3D6, visual = SheepPoseVisual.STAR_GAZE,
        ),
        BorregaPose(
            id = "sos_07", number = 7, name = "Luna Dormida", poseTitle = "En cuna lunar",
            style = SleepStyle.SOSEGADA, stars = 4, minPower = 1_800_000L,
            description = "Acuna su descanso en un cuarto creciente de plata que brilla suavemente.",
            woolColorHex = 0xFFEDE4FF, accentColorHex = 0xFFE3BE5B, visual = SheepPoseVisual.MOON_CRADLE,
        ),
        BorregaPose(
            id = "sos_08", number = 8, name = "Corona del Prado", poseTitle = "Sobre la guardiana",
            style = SleepStyle.SOSEGADA, stars = 4, minPower = 1_800_000L,
            description = "El rango más raro de calma: confía tanto que duerme sobre la oveja guardiana.",
            woolColorHex = 0xFFFFF8E8, accentColorHex = 0xFFDDA83F, visual = SheepPoseVisual.ATOP_GUARDIAN,
        ),

        // SONADORA (8 posturas: 2x1★, 2x2★, 2x3★, 2x4★)
        BorregaPose(
            id = "son_01", number = 9, name = "Brisa Soñadora", poseTitle = "Cabeceando",
            style = SleepStyle.SONADORA, stars = 1, minPower = 0L,
            description = "Mueve una orejita al compás de la brisa mientras sueña con praderas.",
            woolColorHex = 0xFFEAF8FF, accentColorHex = 0xFF59B6E8, visual = SheepPoseVisual.EAR_FLOP,
        ),
        BorregaPose(
            id = "son_02", number = 10, name = "Algodón Tibio", poseTitle = "Siesta redonda",
            style = SleepStyle.SONADORA, stars = 1, minPower = 0L,
            description = "Cambia suavemente de lado un par de veces buscando el mejor rincón.",
            woolColorHex = 0xFFF3EEFF, accentColorHex = 0xFF9F88E8, visual = SheepPoseVisual.CURLED_BALL,
        ),
        BorregaPose(
            id = "son_03", number = 11, name = "Cielo Pastel", poseTitle = "Soñando nubes",
            style = SleepStyle.SONADORA, stars = 2, minPower = 150_000L,
            description = "Su lana refleja tonos celestes y lilas como el atardecer.",
            woolColorHex = 0xFFE3F4FF, accentColorHex = 0xFF7B9CE8, visual = SheepPoseVisual.CLOUD_FLOAT,
        ),
        BorregaPose(
            id = "son_04", number = 12, name = "Tejedora de Niebla", poseTitle = "Bufanda larga",
            style = SleepStyle.SONADORA, stars = 2, minPower = 150_000L,
            description = "Entrelaza briznas de sueño ligero hasta formar un collar acogedor.",
            woolColorHex = 0xFFF4ECF8, accentColorHex = 0xFFB97AD9, visual = SheepPoseVisual.SCARF_COZY,
        ),
        BorregaPose(
            id = "son_05", number = 13, name = "Estrella Fugaz", poseTitle = "Contando luces",
            style = SleepStyle.SONADORA, stars = 3, minPower = 600_000L,
            description = "Se queda mirando el cielo hasta que un bostezo la atrapa.",
            woolColorHex = 0xFFE7F0FF, accentColorHex = 0xFF6B8CE3, visual = SheepPoseVisual.STAR_GAZE,
        ),
        BorregaPose(
            id = "son_06", number = 14, name = "Panza de Nube", poseTitle = "Relajada al sol",
            style = SleepStyle.SONADORA, stars = 3, minPower = 600_000L,
            description = "Duerme tan cómoda que sus cuatro patitas flotan hacia arriba.",
            woolColorHex = 0xFFFAF1F6, accentColorHex = 0xFFE08BB2, visual = SheepPoseVisual.BELLY_UP,
        ),
        BorregaPose(
            id = "son_07", number = 15, name = "Mecedora Celeste", poseTitle = "Arrullo de luna",
            style = SleepStyle.SONADORA, stars = 4, minPower = 1_800_000L,
            description = "Solo visita las noches equilibradas con un gran Poder de Descanso.",
            woolColorHex = 0xFFE8FAFF, accentColorHex = 0xFF63BCE0, visual = SheepPoseVisual.MOON_CRADLE,
        ),
        BorregaPose(
            id = "son_08", number = 16, name = "Oráculo del Alba", poseTitle = "Mirador real",
            style = SleepStyle.SONADORA, stars = 4, minPower = 1_800_000L,
            description = "Vigila los sueños ligeros desde el lomo tibio de la oveja guardiana.",
            woolColorHex = 0xFFF3ECFF, accentColorHex = 0xFFE7B85A, visual = SheepPoseVisual.ATOP_GUARDIAN,
        ),

        // INQUIETA (8 posturas: 2x1★, 2x2★, 2x3★, 2x4★)
        BorregaPose(
            id = "inq_01", number = 17, name = "Patitas Bailarinas", poseTitle = "Pateando sueños",
            style = SleepStyle.INQUIETA, stars = 1, minPower = 0L,
            description = "Corre por colinas imaginarias sin soltar la almohada.",
            woolColorHex = 0xFFFFF3E6, accentColorHex = 0xFFEC9B54, visual = SheepPoseVisual.BELLY_UP,
        ),
        BorregaPose(
            id = "inq_02", number = 18, name = "Pomponcito Ágil", poseTitle = "Media vuelta",
            style = SleepStyle.INQUIETA, stars = 1, minPower = 0L,
            description = "Se acomoda una y otra vez hasta encontrar el pliegue exacto.",
            woolColorHex = 0xFFFFEFEF, accentColorHex = 0xFFE07A82, visual = SheepPoseVisual.CURLED_BALL,
        ),
        BorregaPose(
            id = "inq_03", number = 19, name = "Brinco Tibio", poseTitle = "Orejas alertas",
            style = SleepStyle.INQUIETA, stars = 2, minPower = 150_000L,
            description = "Cualquier ruido lejano la hace inclinar una oreja antes de seguir durmiendo.",
            woolColorHex = 0xFFFFF6DE, accentColorHex = 0xFFE5AE42, visual = SheepPoseVisual.EAR_FLOP,
        ),
        BorregaPose(
            id = "inq_04", number = 20, name = "Chispa Nocturna", poseTitle = "Bufanda suelta",
            style = SleepStyle.INQUIETA, stars = 2, minPower = 150_000L,
            description = "Se mueve tanto que su bufanda amanece como una capa de exploradora.",
            woolColorHex = 0xFFFFEDE3, accentColorHex = 0xFFE58258, visual = SheepPoseVisual.SCARF_COZY,
        ),
        BorregaPose(
            id = "inq_05", number = 21, name = "Salto de Medianoche", poseTitle = "Sobre las nubes",
            style = SleepStyle.INQUIETA, stars = 3, minPower = 600_000L,
            description = "Sabe saltar la cerca incluso con los ojos cerrados.",
            woolColorHex = 0xFFFFF1E8, accentColorHex = 0xFFE88D63, visual = SheepPoseVisual.CLOUD_FLOAT,
        ),
        BorregaPose(
            id = "inq_06", number = 22, name = "Cometa Traviesa", poseTitle = "Cazando estrellas",
            style = SleepStyle.INQUIETA, stars = 3, minPower = 600_000L,
            description = "Sigue el trazo de las constelaciones desde el borde del prado.",
            woolColorHex = 0xFFFFF5E2, accentColorHex = 0xFFD9943B, visual = SheepPoseVisual.STAR_GAZE,
        ),
        BorregaPose(
            id = "inq_07", number = 23, name = "Equilibrista Lunar", poseTitle = "En la punta",
            style = SleepStyle.INQUIETA, stars = 4, minPower = 1_800_000L,
            description = "Se mece con energía sobre los cuernos de la luna sin despertarse.",
            woolColorHex = 0xFFFFEED9, accentColorHex = 0xFFD9873E, visual = SheepPoseVisual.MOON_CRADLE,
        ),
        BorregaPose(
            id = "inq_08", number = 24, name = "Capitana del Alba", poseTitle = "Salto real",
            style = SleepStyle.INQUIETA, stars = 4, minPower = 1_800_000L,
            description = "Usa el lomo de la guardiana como trampolín hacia la mañana.",
            woolColorHex = 0xFFFFF7E6, accentColorHex = 0xFFE09F36, visual = SheepPoseVisual.ATOP_GUARDIAN,
        ),
    )

    private val byIdMap: Map<String, BorregaPose> = all.associateBy { it.id }

    fun byId(id: String): BorregaPose? = byIdMap[id]
}

object BorregodexEngine {

    fun spawnCountForPower(drowsyPower: Long): Int = when {
        drowsyPower < 120_000L -> 1
        drowsyPower < 400_000L -> 2
        drowsyPower < 1_000_000L -> 3
        drowsyPower < 2_500_000L -> 4
        else -> 5
    }

    /**
     * Selecciona de forma determinista de 1 a 5 posturas para una sesión.
     * Prioriza el estilo de la noche y las posturas aún no descubiertas,
     * y limita las posturas de 4 estrellas a un máximo de 1 por noche.
     */
    fun discoverForNight(
        sessionId: Long,
        report: NightReport,
        drowsyPower: Long,
        alreadyDiscoveredIds: Set<String>,
    ): List<DiscoveredPoseResult> {
        if (report.tooShort) return emptyList()
        val targetCount = spawnCountForPower(drowsyPower)
        val eligible = BorregodexCatalog.all.filter { it.minPower <= drowsyPower }
        if (eligible.isEmpty()) return emptyList()

        val rng = Random(sessionId * 31L + drowsyPower)
        val pool = eligible.toMutableList()
        val chosen = mutableListOf<BorregaPose>()
        var hasFourStar = false

        while (chosen.size < targetCount) {
            val candidates = pool.filter { !hasFourStar || it.stars < 4 }
            val activeList = if (candidates.isNotEmpty()) {
                candidates
            } else {
                // Solo si ya no quedan opciones distintas, permitimos repetir de las elegibles < 4★ (o cualquiera).
                eligible.filter { !hasFourStar || it.stars < 4 }.ifEmpty { eligible }
            }

            val selected = pickWeighted(activeList, report.style, alreadyDiscoveredIds, rng)
            chosen.add(selected)
            if (selected.stars == 4) hasFourStar = true
            pool.removeAll { it.id == selected.id }
        }

        val seenInNight = mutableSetOf<String>()
        return chosen.map { pose ->
            val isNew = pose.id !in alreadyDiscoveredIds && seenInNight.add(pose.id)
            DiscoveredPoseResult(pose = pose, isNew = isNew)
        }
    }

    private fun pickWeighted(
        candidates: List<BorregaPose>,
        nightStyle: SleepStyle,
        alreadyDiscoveredIds: Set<String>,
        rng: Random,
    ): BorregaPose {
        val weights = candidates.map { pose ->
            val styleWeight = if (pose.style == nightStyle) 3.0 else 1.0
            val newWeight = if (pose.id !in alreadyDiscoveredIds) 2.0 else 1.0
            styleWeight * newWeight
        }
        val total = weights.sum()
        var pick = rng.nextDouble() * total
        for (i in candidates.indices) {
            pick -= weights[i]
            if (pick <= 0.0) return candidates[i]
        }
        return candidates.last()
    }
}
