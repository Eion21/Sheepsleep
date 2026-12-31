package io.github.reposo.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.reposo.monitor.MovementMonitor
import io.github.reposo.monitor.SleepTrackingService
import io.github.reposo.monitor.SnoreService
import io.github.reposo.player.MixStore
import io.github.reposo.widget.MediaWidgetProvider
import io.github.reposo.widget.StatsWidgetProvider
import io.github.reposo.widget.WidgetState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Resultado completo para alimentar la experiencia guiada de Investigación Matutina. */
data class MorningResearchData(
    val session: SleepSession,
    val report: NightReport,
    val dailyBreakdown: DailyScoreBreakdown,
    val curve: List<Float>,
    val earnedStamp: BedtimeStamp?,
    val meadowStatus: MeadowStatus,
    val drowsyPower: Long,
    val discoveredPoses: List<DiscoveredPoseResult>,
)

class SleepViewModel(app: Application) : AndroidViewModel(app) {
    private val db = ReposoDatabase.get(app)
    private val dao = db.sleepSessions()
    private val snoreDao = db.snoreClips()
    private val movementDao = db.movementBuckets()
    private val borregaDao = db.borregaDiscoveries()
    private val stampDao = db.bedtimeStamps()
    private val settings = SettingsStore(app)

    val sessions: StateFlow<List<SleepSession>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val snoreClips: StateFlow<List<SnoreClip>> =
        snoreDao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Buckets de los últimos 90 días (alineado con MAX_CLIP_RETENTION_DAYS y el calendario de 12 semanas). */
    val movementBuckets: StateFlow<List<MovementBucket>> =
        movementDao.observeRecent(System.currentTimeMillis() - 90L * 24 * 3600_000)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val discoveries: StateFlow<List<BorregaDiscovery>> =
        borregaDao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bedtimeStamps: StateFlow<List<BedtimeStamp>> =
        stampDao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _windDownDates = MutableStateFlow(settings.windDownBonusDates)
    val windDownDates: StateFlow<Set<String>> = _windDownDates.asStateFlow()

    private val _nightSceneId = MutableStateFlow(settings.nightSceneId)
    val nightSceneId: StateFlow<String> = _nightSceneId.asStateFlow()

    /**
     * Registra el bonus diario de relajación (+500 fuerza semanal).
     * Devuelve true únicamente si se ganó por primera vez en el día lógico actual.
     */
    fun recordWindDownBonus(): Boolean {
        val todayIso = SleepClock.logicalSleepDate(System.currentTimeMillis()).toString()
        val current = settings.windDownBonusDates
        if (todayIso in current) return false
        val updated = current + todayIso
        settings.windDownBonusDates = updated
        _windDownDates.value = settings.windDownBonusDates
        return true
    }

    fun selectNightScene(sceneId: String) {
        settings.nightSceneId = sceneId
        _nightSceneId.value = sceneId
    }

    fun updateSessionNotes(sessionId: Long, note: String?, tags: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val cleanedTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                .takeIf { it.isNotEmpty() }?.joinToString(",")
            dao.updateNotes(sessionId, cleanedNote, cleanedTags)
        }
    }

    /**
     * Borra clips, archivos y buckets más antiguos que la retención configurada.
     * El valor sale de SettingsStore, así que respeta el slider de Ajustes.
     */
    fun cleanupSnore() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val days = SettingsStore(app).clipRetentionDays
            val cutoff = System.currentTimeMillis() - days * 24L * 3600_000
            snoreDao.cleanupOld(cutoff)
            movementDao.cleanupOld(cutoff)
            withContext(Dispatchers.IO) {
                val dir = File(app.filesDir, "snore")
                dir.listFiles()?.forEach { f -> if (f.lastModified() < cutoff) f.delete() }
            }
        }
    }

    fun deleteSnore(clip: SnoreClip) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            snoreDao.delete(clip.id)
            withContext(Dispatchers.IO) {
                File(app.filesDir, "snore/${clip.file}").delete()
            }
        }
    }

    fun deleteSession(session: SleepSession) {
        viewModelScope.launch {
            dao.delete(session.id)
            borregaDao.deleteForSession(session.id)
            StatsWidgetProvider.requestUpdate(getApplication())
        }
    }

    /** La sesión en curso, si la hay. */
    val active: StateFlow<SleepSession?> =
        sessions.map { list -> list.firstOrNull { it.endMs == null } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Construye de forma atómica e idempotente el reporte de Investigación Matutina,
     * registrando sello de hora de dormir (si aplica) y descubrimientos del Borregodex.
     */
    suspend fun buildMorningResearch(sessionId: Long): MorningResearchData? =
        withContext(Dispatchers.IO) {
            val finished = dao.byId(sessionId) ?: return@withContext null
            val endMs = finished.endMs ?: return@withContext null
            val goal = settings.sleepGoalMinutes

            val sessionBuckets = movementDao.forRange(finished.startMs, endMs)
            val recentSessions = dao.recentCompleted(60)
            val recentCutoff = System.currentTimeMillis() - 90L * 24 * 3600_000L
            val allBuckets = (movementBuckets.value.ifEmpty { sessionBuckets })
                .filter { it.startMs >= recentCutoff }
                .let { list ->
                    if (sessionBuckets.isEmpty()) list
                    else (list + sessionBuckets).distinctBy { it.id.takeIf { id -> id != 0L } ?: it.startMs }
                }

            val baseline = SleepAnalysis.computeBaseline(
                pastSessions = recentSessions,
                buckets = allBuckets,
                excludeSessionId = finished.id,
            )
            val report = SleepAnalysis.analyze(
                startMs = finished.startMs,
                endMs = endMs,
                buckets = sessionBuckets,
                goalMinutes = goal,
                baseline = baseline,
            )
            val dailyBreakdown = SleepAnalysis.evaluateDailyScore(
                session = finished,
                allSessions = recentSessions,
                buckets = allBuckets,
                goalMinutes = goal,
            )
            val curve = SleepAnalysis.buildSleepCurve(finished.startMs, endMs, sessionBuckets)
            val today = SleepClock.logicalSleepDate(finished.startMs)

            var earnedStamp: BedtimeStamp? = null
            var stampsSnapshot = bedtimeStamps.value
            if (!report.tooShort) {
                val evaluated = BedtimeStampEngine.evaluateStamp(
                    startMs = finished.startMs,
                    bedtimeHour = settings.bedtimeHour,
                    bedtimeMinute = settings.bedtimeMinute,
                )
                if (evaluated.onTime) {
                    val inserted = stampDao.insertIgnore(evaluated) != -1L
                    if (inserted) {
                        earnedStamp = evaluated
                        stampsSnapshot = (stampsSnapshot + evaluated).distinctBy { it.dateIso }
                    }
                }
            }

            val meadowStatus = MeadowEngine.evaluateWeek(
                sessions = recentSessions,
                buckets = allBuckets,
                stamps = stampsSnapshot,
                windDownDates = settings.windDownBonusDates,
                goalMinutes = goal,
                today = today,
            )
            val drowsyPower = if (report.tooShort) {
                0L
            } else {
                MeadowEngine.drowsyPower(meadowStatus.strength, dailyBreakdown.effectiveScore)
            }

            val discoveredPoses: List<DiscoveredPoseResult> = if (report.tooShort) {
                emptyList()
            } else {
                val existingForSession = borregaDao.forSession(sessionId)
                if (existingForSession.isNotEmpty()) {
                    val previousIds = discoveries.value
                        .filter { it.sessionId != sessionId }
                        .map { it.poseId }
                        .toSet()
                    existingForSession.mapNotNull { record ->
                        val pose = BorregodexCatalog.byId(record.poseId) ?: return@mapNotNull null
                        DiscoveredPoseResult(pose = pose, isNew = pose.id !in previousIds)
                    }
                } else {
                    val knownIds = discoveries.value.map { it.poseId }.toSet()
                    val generated = BorregodexEngine.discoverForNight(
                        sessionId = sessionId,
                        report = report,
                        drowsyPower = drowsyPower,
                        alreadyDiscoveredIds = knownIds,
                    )
                    if (generated.isNotEmpty()) {
                        val nowMs = System.currentTimeMillis()
                        borregaDao.insertAll(
                            generated.map { result ->
                                BorregaDiscovery(
                                    sessionId = sessionId,
                                    poseId = result.pose.id,
                                    discoveredAtMs = nowMs,
                                    drowsyPower = drowsyPower,
                                )
                            },
                        )
                    }
                    generated
                }
            }

            MorningResearchData(
                session = finished,
                report = report,
                dailyBreakdown = dailyBreakdown,
                curve = curve,
                earnedStamp = earnedStamp,
                meadowStatus = meadowStatus,
                drowsyPower = drowsyPower,
                discoveredPoses = discoveredPoses,
            )
        }

    /**
     * Empieza una noche. No consulta el estado en memoria de la UI: cierra en BD
     * cualquier sesión atascada (proceso muerto, reinicio, "Pausar" sin pulsar) y
     * siempre inserta la nueva. Antes, una sesión abierta hacía que start() no
     * insertara nada y todas las noches siguientes se perdían en silencio.
     */
    fun start(mixTitle: String?) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val now = System.currentTimeMillis()
            dao.closeOpen(now, MAX_SESSION_MS)
            dao.insert(SleepSession(startMs = now, mixTitle = mixTitle))
            // El muestreo de movimiento vive en un servicio en primer plano: sobrevive
            // a cerrar la app y a Doze, que era como se perdían las noches.
            if (SettingsStore(app).autoMonitor) {
                SleepTrackingService.start(app)
            }
            StatsWidgetProvider.requestUpdate(app)
        }
    }

    fun stop() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            MovementMonitor.stopAndFlush()
            SleepTrackingService.stop(app)
            SnoreService.stop(app)
            SettingsStore(app).apply {
                snoreActive = false
                snoreStartMs = 0L
            }
            dao.closeOpen(System.currentTimeMillis(), MAX_SESSION_MS)
            StatsWidgetProvider.requestUpdate(app)
        }
    }

    /**
     * Borra todo lo que la app guarda del usuario: detiene servicios, borra sesiones,
     * clips de ronquido (incluidos los wav), buckets de movimiento, descubrimientos,
     * sellos y mezclas guardadas.
     */
    fun clearAllData(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            SleepTrackingService.stop(app)
            SnoreService.stop(app)
            settings.apply {
                snoreActive = false
                snoreStartMs = 0L
                clearPhase2Preferences()
            }
            _windDownDates.value = emptySet()
            _nightSceneId.value = NightScene.PRADO_ESTRELLADO.id
            withContext(Dispatchers.IO) {
                dao.deleteAll()
                snoreDao.deleteAll()
                movementDao.deleteAll()
                borregaDao.deleteAll()
                stampDao.deleteAll()
                val files = app.filesDir
                File(files, "snore").listFiles()?.forEach { it.delete() }
                File(files, "custom_audio").listFiles()?.forEach { it.delete() }
                File(files, "custom_sounds.json").delete()
                MixStore(app).clearAll()
                WidgetState.save(app, null, false)
            }
            StatsWidgetProvider.requestUpdate(app)
            MediaWidgetProvider.requestUpdate(app)
            onDone()
        }
    }
}
