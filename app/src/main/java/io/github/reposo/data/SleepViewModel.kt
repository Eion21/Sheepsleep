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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SleepViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = ReposoDatabase.get(app).sleepSessions()
    private val snoreDao = ReposoDatabase.get(app).snoreClips()
    private val movementDao = ReposoDatabase.get(app).movementBuckets()

    val sessions: StateFlow<List<SleepSession>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val snoreClips: StateFlow<List<SnoreClip>> =
        snoreDao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Buckets de los últimos 90 días (alineado con MAX_CLIP_RETENTION_DAYS y el calendario de 12 semanas). */
    val movementBuckets: StateFlow<List<MovementBucket>> =
        movementDao.observeRecent(System.currentTimeMillis() - 90L * 24 * 3600_000)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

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
            StatsWidgetProvider.requestUpdate(getApplication())
        }
    }

    /** La sesión en curso, si la hay. */
    val active: StateFlow<SleepSession?> =
        sessions.map { list -> list.firstOrNull { it.endMs == null } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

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
     * clips de ronquido (incluidos los wav), buckets de movimiento y mezclas guardadas.
     */
    fun clearAllData(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            SleepTrackingService.stop(app)
            SnoreService.stop(app)
            SettingsStore(app).apply {
                snoreActive = false
                snoreStartMs = 0L
            }
            withContext(Dispatchers.IO) {
                dao.deleteAll()
                snoreDao.deleteAll()
                movementDao.deleteAll()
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
