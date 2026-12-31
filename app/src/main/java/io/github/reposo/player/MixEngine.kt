package io.github.reposo.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import io.github.reposo.data.SettingsStore
import io.github.reposo.sounds.SoundLibrary
import io.github.reposo.widget.MediaWidgetProvider
import io.github.reposo.widget.WidgetState

/**
 * Mezcla de sonidos en bucle: un ExoPlayer por capa, cada uno con su volumen.
 *
 * El volumen lógico de cada capa (lo que el usuario eligió) se guarda aquí y se
 * aplica como `lógico × cap × fadeFactor`, de modo que el límite nocturno y el
 * fundido del temporizador actúan sin pisar la mezcla del usuario.
 */
@OptIn(UnstableApi::class)
class MixEngine(private val context: Context) {

    private val mediaAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private val alarmAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_ALARM)
        .setContentType(C.AUDIO_CONTENT_TYPE_SONIFICATION)
        .build()

    private var activeAlarmMode = false

    val master: ExoPlayer = build(handleFocus = true, attributes = mediaAttributes).apply {
        repeatMode = Player.REPEAT_MODE_ONE
        setHandleAudioBecomingNoisy(true)
        addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                extras.values.forEach { it.playWhenReady = playWhenReady }
                if (!playWhenReady && activeAlarmMode) {
                    activeAlarmMode = false
                    setAudioAttributes(mediaAttributes, true)
                }
                // Tras el apagado del temporizador, reproducir de nuevo restaura el volumen.
                // (fadeRunnable != null → hay un fundido activo: fade-out de timer o fade-in de alarma.)
                if (playWhenReady && !timerActive && fadeRunnable == null && fadeFactor < 1f) {
                    fadeFactor = 1f
                    refreshVolumes()
                }
                WidgetState.savePlaying(context, playWhenReady)
                MediaWidgetProvider.requestUpdate(context)
            }
        })
    }

    private val extras = LinkedHashMap<String, ExoPlayer>()
    private val logicalVolumes = LinkedHashMap<String, Float>()
    private var masterId: String? = null

    private val settings = SettingsStore(context)
    private val handler = Handler(Looper.getMainLooper())

    /** Límite de volumen nocturno (persistido). */
    var nightCap: Float = settings.nightVolumeLimit
        private set

    /** Multiplicador del fundido: 1 mientras suena, baja a 0 durante el temporizador. */
    private var fadeFactor = 1f
    private var fadeRunnable: Runnable? = null
    private var timerWaitRunnable: Runnable? = null

    /** Un temporizador está armado (espera o fundiendo). */
    private var timerActive = false

    fun setMix(
        ids: List<String>,
        volumes: List<Float>,
        title: String,
        autoplay: Boolean = true,
        fadeInMs: Long = 0L,
        alarmMode: Boolean = false,
    ) {
        disarmTimer()
        extras.values.forEach { it.release() }
        extras.clear()
        logicalVolumes.clear()
        masterId = null

        activeAlarmMode = alarmMode
        val attributes = if (alarmMode) alarmAttributes else mediaAttributes
        master.setAudioAttributes(attributes, true)

        val layers = ids.zip(volumes).mapNotNull { (id, vol) ->
            val uri = SoundLibrary.resolveUri(context, id) ?: return@mapNotNull null
            Triple(id, uri, vol.coerceIn(0f, 1f))
        }
        if (layers.isEmpty()) {
            master.clearMediaItems()
            return
        }

        // Fija fadeFactor antes de preparar los reproductores para evitar un golpe
        // fuerte en el primer fotograma cuando la alarma arranca con fundido.
        fadeFactor = if (fadeInMs > 0L && autoplay) 0f else 1f
        layers.forEach { (id, _, vol) -> logicalVolumes[id] = vol }

        layers.drop(1).forEach { (id, uri, _) ->
            extras[id] = build(handleFocus = false, attributes = attributes).apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = volumeFor(id)
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                playWhenReady = autoplay
            }
        }

        val (firstId, firstUri, _) = layers.first()
        masterId = firstId
        master.volume = volumeFor(firstId)
        master.setMediaItem(
            MediaItem.Builder()
                .setUri(firstUri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                .build()
        )
        master.prepare()
        master.playWhenReady = autoplay
        refreshVolumes()
        if (fadeInMs > 0L && autoplay) {
            startFadeIn(fadeInMs)
        }
        WidgetState.save(context, title, autoplay)
        MediaWidgetProvider.requestUpdate(context)
    }

    fun setVolume(id: String, volume: Float) {
        logicalVolumes[id] = volume.coerceIn(0f, 1f)
        refreshVolumes()
    }

    /** Aplica (y persiste) el límite de volumen nocturno en caliente. */
    fun setNightCap(cap: Float) {
        nightCap = cap.coerceIn(0.2f, 1f)
        settings.nightVolumeLimit = nightCap
        refreshVolumes()
    }

    /**
     * Apaga la mezcla con fundido durante los últimos minutos del temporizador
     * y pausa al llegar a 0. `minutes = 0` cancela.
     */
    fun setSleepTimer(minutes: Int) {
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        disarmTimer()

        val fadeMinutes = settings.fadeOutMinutes
        val totalMs = minutes * 60_000L
        val fadeMs = (fadeMinutes * 60_000L).coerceAtMost(totalMs)
        timerActive = true

        if (fadeMs >= totalMs) {
            startFade(fadeMs)
        } else {
            val wait = Runnable {
                timerWaitRunnable = null
                startFade(fadeMs)
            }
            timerWaitRunnable = wait
            handler.postDelayed(wait, totalMs - fadeMs)
        }
    }

    /** Cancela el temporizador y devuelve el volumen a su valor lógico. */
    fun cancelSleepTimer() {
        disarmTimer()
        fadeFactor = 1f
        refreshVolumes()
    }

    fun release() {
        disarmTimer()
        extras.values.forEach { it.release() }
        extras.clear()
        master.release()
    }

    private fun startFade(durationMs: Long) {
        // Si un fundido anterior ya llegó a 0 (mezcla pausada), el nuevo empieza desde arriba.
        val from = if (fadeFactor <= 0f) 1f else fadeFactor
        runFade(from = from, to = 0f, durationMs = durationMs) {
            master.pause()
            timerActive = false
        }
    }

    /** Sube el volumen de 0 a 1 (alarma): no toca timerActive ni pausa al final. */
    private fun startFadeIn(durationMs: Long) {
        runFade(from = 0f, to = 1f, durationMs = durationMs) {}
    }

    /**
     * Fundido independiente del VSYNC de pantalla: ValueAnimator se congela con la
     * pantalla apagada o salta en 0 ms si el usuario desactiva las animaciones.
     */
    private fun runFade(from: Float, to: Float, durationMs: Long, onFinish: () -> Unit) {
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = null
        if (durationMs <= 0L) {
            fadeFactor = to
            refreshVolumes()
            onFinish()
            return
        }
        val startElapsed = SystemClock.elapsedRealtime()
        fadeFactor = from
        refreshVolumes()
        val tick = object : Runnable {
            override fun run() {
                val elapsed = (SystemClock.elapsedRealtime() - startElapsed).coerceAtLeast(0L)
                val progress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                fadeFactor = from + (to - from) * progress
                refreshVolumes()
                if (progress >= 1f) {
                    fadeRunnable = null
                    onFinish()
                } else {
                    handler.postDelayed(this, FADE_TICK_MS)
                }
            }
        }
        fadeRunnable = tick
        handler.postDelayed(tick, FADE_TICK_MS)
    }

    private fun disarmTimer() {
        timerWaitRunnable?.let { handler.removeCallbacks(it) }
        timerWaitRunnable = null
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = null
        timerActive = false
    }

    private fun refreshVolumes() {
        master.volume = volumeFor(masterId ?: return)
        extras.forEach { (id, player) -> player.volume = volumeFor(id) }
    }

    private fun volumeFor(id: String): Float {
        val logical = logicalVolumes[id] ?: 1f
        return if (activeAlarmMode) {
            logical * fadeFactor
        } else {
            logical * nightCap * fadeFactor
        }
    }

    private fun build(handleFocus: Boolean, attributes: AudioAttributes): ExoPlayer =
        ExoPlayer.Builder(context)
            .setAudioAttributes(attributes, handleFocus)
            .apply { if (handleFocus) setWakeMode(C.WAKE_MODE_LOCAL) }
            .build()

    private companion object {
        const val FADE_TICK_MS = 250L
    }
}
