package io.github.reposo.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import io.github.reposo.MainActivity
import io.github.reposo.R
import io.github.reposo.data.MAX_SESSION_MS
import io.github.reposo.data.SettingsStore
import io.github.reposo.player.AlarmReceiver

/**
 * Foreground service que mantiene el muestreo de movimiento mientras hay una
 * sesión de sueño abierta. Antes el monitor dependía de la Activity: al cerrar
 * la app de noche (deslizarla de recientes, muerte del proceso) el acelerómetro
 * dejaba de apuntar aunque la sesión siguiera abierta, y al depender de
 * PlaybackService una noche sin sonido no registraba nada.
 *
 * Es idempotente: arrancarlo con la sesión ya activa no cambia nada, y
 * START_STICKY lo reanuda si el sistema mata el proceso. El tipo specialUse está
 * declarado para Android 14+; en versiones anteriores el seguimiento de sensores
 * no exige tipo.
 */
class SleepTrackingService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private val recentScores = ArrayDeque<Int>(3)

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Seguimiento del sueño", NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        // Siempre antes de cualquier return: si se llegó vía startForegroundService,
        // no llamarlo en <5 s provoca crash en Android 12+.
        startAsForeground()
        MovementMonitor.onBucketClosed = { bucket ->
            synchronized(recentScores) {
                if (recentScores.size >= 3) recentScores.removeFirst()
                recentScores.addLast(bucket.score)
                val snapshot = recentScores.toList()
                val settings = SettingsStore(this)
                val targetDateIso = SmartAlarmEvaluator.shouldTriggerSmartWake(
                    nowMs = bucket.startMs,
                    recentScores = snapshot,
                    alarmEnabled = settings.alarmEnabled,
                    alarmHour = settings.alarmHour,
                    alarmMinute = settings.alarmMinute,
                    windowMinutes = settings.smartAlarmWindowMinutes,
                    lastTriggeredDateIso = settings.smartAlarmLastTriggeredDate,
                )
                if (targetDateIso != null) {
                    settings.smartAlarmLastTriggeredDate = targetDateIso
                    AlarmReceiver.triggerSmartAlarm(this)
                }
            }
        }
        MovementMonitor.start(this)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        MovementMonitor.onBucketClosed = null
        // Vuelca el último bucket pendiente a la base de datos.
        MovementMonitor.stop()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }

    private fun startAsForeground() {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sheep_sleep_a)
            .setContentTitle("Registrando tu noche")
            .setContentText("El movimiento se apunta aunque cierres la app")
            .setOngoing(true)
            .setContentIntent(openApp)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }

        // Sin esto, Doze suspende los sensores con la pantalla apagada y la noche
        // vuelve a quedar a cero. Mismo enfoque que SnoreService.
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "reposo:sleep_tracking").apply {
                acquire(MAX_SESSION_MS)
            }
        }
    }

    companion object {
        const val ACTION_STOP = "io.github.reposo.action.STOP_SLEEP_TRACKING"
        private const val CHANNEL_ID = "sleep_tracking"
        private const val NOTIF_ID = 28

        fun start(context: Context) {
            context.startForegroundService(Intent(context, SleepTrackingService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SleepTrackingService::class.java))
        }
    }
}
