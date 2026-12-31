package io.github.reposo.monitor

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.reposo.MainActivity
import io.github.reposo.R
import io.github.reposo.data.MAX_SESSION_MS
import io.github.reposo.data.ReposoDatabase
import io.github.reposo.data.SettingsStore
import io.github.reposo.data.SnoreClip
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Foreground service que graba ronquidos mientras está activo: mantiene un ring
 * buffer de 2 s, y cuando el RMS supera el umbral guarda un clip WAV (pre-buffer
 * incluido). Se activa solo desde primer plano (Android 14+ lo exige).
 */
class SnoreService : Service() {

    private val settings by lazy { SettingsStore(this) }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureThread: Thread? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var running = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        // En Android 14+ llamar startForeground con tipo microphone sin RECORD_AUDIO
        // lanza SecurityException antes de poder comprobarlo después.
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            settings.snoreActive = false
            settings.snoreStartMs = 0L
            stopSelf()
            return START_NOT_STICKY
        }

        if (!settings.snoreActive) settings.snoreActive = true
        if (settings.snoreStartMs == 0L) settings.snoreStartMs = System.currentTimeMillis()

        startAsForeground()

        if (!running) beginCapture()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        val thread = captureThread
        captureThread = null
        thread?.interrupt()
        try {
            thread?.join(1_500)
        } catch (_: InterruptedException) {
        }
        settings.snoreActive = false
        settings.snoreStartMs = 0L
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        serviceScope.cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }

    private fun startAsForeground() {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, SnoreService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_snore_mic)
            .setContentTitle("Grabando ronquidos")
            .setContentText("Escuchando mientras duermes")
            .setOngoing(true)
            .setContentIntent(openApp)
            .addAction(0, "Detener", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }

        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "reposo:snore").apply {
                acquire(MAX_SESSION_MS)
            }
        }
    }

    private fun beginCapture() {
        running = true
        captureThread = Thread(::captureLoop, "snore-capture").also { it.start() }
    }

    private fun captureLoop() {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT,
        )
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT,
                max(minBuffer, READ_SAMPLES * 2) * 4,
            )
        } catch (_: Exception) {
            failCapture()
            return
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            failCapture()
            return
        }

        val ring = ShortArray(RING_SAMPLES)
        var ringIndex = 0
        var ringFilled = false
        val readBuf = ShortArray(READ_SAMPLES)
        val writeBuf = ByteArray(READ_SAMPLES * 2)

        var out: RandomAccessFile? = null
        var clipStartMs = 0L
        var clipPeak = 0
        val chunkMs = READ_SAMPLES * 1000L / SAMPLE_RATE
        val detector = SnoreDetector(
            loudThreshold = LOUD_THRESHOLD,
            quietThreshold = QUIET_THRESHOLD,
            triggerMs = TRIGGER_MS,
            quietMs = QUIET_MS,
            maxSamples = MAX_SAMPLES,
        )

        try {
            record.startRecording()
            while (running && !Thread.currentThread().isInterrupted) {
                val n = record.read(readBuf, 0, READ_SAMPLES)
                if (n < 0) break
                if (n == 0) continue

                var sumSquares = 0.0
                var peak = 0
                for (i in 0 until n) {
                    val s = readBuf[i].toInt()
                    sumSquares += s.toDouble() * s
                    val abs = if (s < 0) -s else s
                    if (abs > peak) peak = abs
                    ring[ringIndex] = s.toShort()
                    ringIndex++
                    if (ringIndex == RING_SAMPLES) {
                        ringIndex = 0
                        ringFilled = true
                    }
                }
                val rms = sqrt(sumSquares / n) / 32768.0
                val currentMs = System.currentTimeMillis()

                // La decisión de abrir y cerrar clips vive en SnoreDetector, que se prueba
                // aparte. Aquí solo se escribe el audio cuando toca.
                if (out != null) {
                    out.writePcm(readBuf, n, writeBuf)
                    clipPeak = max(clipPeak, peak)
                }
                when (detector.feed(rms, n, chunkMs)) {
                    SnoreDetector.Event.StartClip -> {
                        val back = RING_SAMPLES * 1000L / SAMPLE_RATE
                        val ringPeak = computeRingPeak(ring, ringIndex, ringFilled)
                        out = openClip(currentMs - back, ring, ringIndex, ringFilled)
                        if (out == null) {
                            failCapture()
                            return
                        }
                        clipStartMs = currentMs - back
                        clipPeak = max(peak, ringPeak)
                    }

                    SnoreDetector.Event.EndClip -> {
                        out?.let { closeClip(it, clipStartMs, clipPeak) }
                        out = null
                    }

                    null -> Unit
                }
            }
        } catch (_: Exception) {
            // micrófono inválido o interrupción: cierra lo que haya.
        } finally {
            try {
                out?.let { closeClip(it, clipStartMs, clipPeak) }
            } catch (_: Exception) {
            }
            try {
                record.stop()
            } catch (_: Exception) {
            }
            record.release()
        }

        if (running && !Thread.currentThread().isInterrupted) failCapture()
    }

    private fun computeRingPeak(ring: ShortArray, ringIndex: Int, filled: Boolean): Int {
        var maxAbs = 0
        val limit = if (filled) RING_SAMPLES else ringIndex
        for (i in 0 until limit) {
            val s = ring[i].toInt()
            val abs = if (s < 0) -s else s
            if (abs > maxAbs) maxAbs = abs
        }
        return maxAbs
    }

    /** Escribe el header WAV con placeholders y vierte el ring (pre-buffer) en bloque. */
    private fun openClip(startMs: Long, ring: ShortArray, ringIndex: Int, filled: Boolean): RandomAccessFile? {
        return try {
            val dir = File(filesDir, "snore").apply { mkdirs() }
            val file = File(dir, "clip_$startMs.wav")
            val raf = RandomAccessFile(file, "rw")
            raf.writeWavHeader(SAMPLE_RATE)
            if (filled) {
                val tailCount = RING_SAMPLES - ringIndex
                if (tailCount > 0) {
                    val tailBuf = ByteArray(tailCount * 2)
                    for (i in 0 until tailCount) putShortLE(tailBuf, i * 2, ring[ringIndex + i])
                    raf.write(tailBuf)
                }
            }
            if (ringIndex > 0) {
                val headBuf = ByteArray(ringIndex * 2)
                for (i in 0 until ringIndex) putShortLE(headBuf, i * 2, ring[i])
                raf.write(headBuf)
            }
            raf
        } catch (_: Exception) {
            null
        }
    }

    private fun closeClip(
        raf: RandomAccessFile,
        startMs: Long,
        peak: Int,
    ) {
        try {
            val totalData = raf.length() - 44
            // El mínimo se mide sobre el ARCHIVO, no sobre "samples". Los 2 s de
            // pre-buffer ya están escritos antes de que el detector abra el clip, así que
            // comparar solo lo escrito después tiraba clips válidos de menos de 250 ms
            // (un ronquido corto) aunque el wav tuviera segundos de audio.
            if (totalData <= 0 || totalData < MIN_CLIP_BYTES) {
                raf.close()
                File(filesDir, "snore/clip_$startMs.wav").delete()
                return
            }
            raf.seek(4)
            raf.writeIntLE((36 + totalData).toInt())
            raf.seek(40)
            raf.writeIntLE(totalData.toInt())
            raf.close()
            val durationMs = totalData * 1000L / (SAMPLE_RATE * 2L)
            val peakDb = if (peak <= 0) -96 else (20.0 * log10(peak / 32767.0)).toInt().coerceIn(-96, 0)
            val dao = ReposoDatabase.get(applicationContext).snoreClips()
            // Se ejecuta en el hilo de captura para garantizar que la inserción termina
            // antes de que onDestroy() cancele el scope del servicio.
            runBlocking(Dispatchers.IO) {
                dao.insert(
                    SnoreClip(
                        startMs = startMs,
                        durationMs = durationMs,
                        file = "clip_$startMs.wav",
                        peakDb = peakDb,
                    ),
                )
            }
        } catch (_: Exception) {
            // archivo corrupto: mejor dejarlo fuera de la BD; el cleanup lo borra.
        }
    }

    private fun failCapture() {
        // Se avisa en la notificación y se apaga el flag: antes el servicio se detenía
        // en silencio y la UI seguía diciendo "Grabando" aunque el micrófono estuviera
        // cerrado (por ejemplo, ocupado por otra app).
        running = false
        settings.snoreActive = false
        settings.snoreStartMs = 0L
        serviceScope.launch {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(
                NOTIF_ID + 1,
                NotificationCompat.Builder(this@SnoreService, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_snore_mic)
                    .setContentTitle("No se pudo usar el micrófono")
                    .setContentText("Otra app puede estar usándolo. La grabación se detuvo.")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build(),
            )
            stopSelf()
        }
    }

    private fun createChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Grabación de ronquidos", NotificationManager.IMPORTANCE_LOW),
        )
    }

    companion object {
        const val ACTION_START = "io.github.reposo.action.START_SNORE"
        const val ACTION_STOP = "io.github.reposo.action.STOP_SNORE"
        private const val CHANNEL_ID = "snore"
        private const val NOTIF_ID = 27

        private const val SAMPLE_RATE = 16_000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val READ_SAMPLES = 2048 // 128 ms
        private const val RING_SAMPLES = SAMPLE_RATE * 2 // 2 s de pre-buffer

        /**
         * Umbrales de nivel (RMS 0..1), medidos sobre el micrófono del teléfono.
         *
         * Estaban en 0.06 / 0.02, que en la práctica solo capturaban toses o hablar
         * cerca del móvil. Un ronquido real a un metro da 0.02–0.06 de RMS, y el sonido
         * de la habitación de noche ronda 0.005–0.015. Bajarlos a 0.02 / 0.008 es lo que
         * separa "respiración y ronquido" de "silencio".
         */
        private const val LOUD_THRESHOLD = 0.02
        private const val QUIET_THRESHOLD = 0.008

        /**
         * 800 ms de sonido sostenido para abrir un clip dejaba fuera los ronquidos
         * entrecortados. 350 ms detecta un ronquido suelto sin dispararse con un golpe
         * de sábanas.
         */
        private const val TRIGGER_MS = 350L
        private const val QUIET_MS = 4_000L
        private const val MIN_CLIP_BYTES = SAMPLE_RATE * 2 / 4 // 250 ms de PCM 16 bits mono
        private const val MAX_SAMPLES = SAMPLE_RATE * 60 // 60 s por clip

        fun start(context: Context) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                SettingsStore(context).apply {
                    snoreActive = false
                    snoreStartMs = 0L
                }
                return
            }
            context.startForegroundService(
                Intent(context, SnoreService::class.java).setAction(ACTION_START),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SnoreService::class.java))
        }
    }
}

private fun RandomAccessFile.writeWavHeader(sampleRate: Int) {
    val header = ByteArray(44)
    header[0] = 'R'.code.toByte()
    header[1] = 'I'.code.toByte()
    header[2] = 'F'.code.toByte()
    header[3] = 'F'.code.toByte()
    // 4..7: riff size, se parchea al cerrar
    header[8] = 'W'.code.toByte()
    header[9] = 'A'.code.toByte()
    header[10] = 'V'.code.toByte()
    header[11] = 'E'.code.toByte()
    header[12] = 'f'.code.toByte()
    header[13] = 'm'.code.toByte()
    header[14] = 't'.code.toByte()
    header[15] = ' '.code.toByte()
    putIntLE(header, 16, 16) // fmt chunk size
    putShortLE(header, 20, 1) // PCM
    putShortLE(header, 22, 1) // mono
    putIntLE(header, 24, sampleRate)
    putIntLE(header, 28, sampleRate * 2) // byte rate
    putShortLE(header, 32, 2) // block align
    putShortLE(header, 34, 16) // bits per sample
    header[36] = 'd'.code.toByte()
    header[37] = 'a'.code.toByte()
    header[38] = 't'.code.toByte()
    header[39] = 'a'.code.toByte()
    // 40..43: data size, se parchea al cerrar
    write(header)
}

private fun putShortLE(buf: ByteArray, offset: Int, v: Short) {
    val i = v.toInt()
    buf[offset] = (i and 0xFF).toByte()
    buf[offset + 1] = ((i shr 8) and 0xFF).toByte()
}

private fun putIntLE(buf: ByteArray, offset: Int, v: Int) {
    buf[offset] = (v and 0xFF).toByte()
    buf[offset + 1] = ((v shr 8) and 0xFF).toByte()
    buf[offset + 2] = ((v shr 16) and 0xFF).toByte()
    buf[offset + 3] = ((v shr 24) and 0xFF).toByte()
}

private fun RandomAccessFile.writeIntLE(v: Int) {
    val buf = ByteArray(4)
    putIntLE(buf, 0, v)
    write(buf)
}

private fun RandomAccessFile.writePcm(buf: ShortArray, n: Int, outBuf: ByteArray) {
    for (i in 0 until n) putShortLE(outBuf, i * 2, buf[i])
    write(outBuf, 0, n * 2)
}
