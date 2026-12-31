package io.github.reposo.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import io.github.reposo.MainActivity
import io.github.reposo.R
import io.github.reposo.data.SettingsStore

/**
 * Sonó la alarma: muestra notificación con botón para detener, vibra (si está
 * activo) y sube la última mezcla (o el preset por defecto) desde 0 con fundido de 60 s.
 * Reprograma la siguiente alarma diaria.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        if (intent.action == ACTION_DISMISS) {
            dismissAlarm(app)
            return
        }

        val settings = SettingsStore(app)
        val smartWake = intent.getBooleanExtra(EXTRA_SMART_WAKE, false)
        if (smartWake && settings.alarmEnabled) {
            AlarmScheduler.scheduleNextDay(app, settings.alarmHour, settings.alarmMinute)
        } else {
            AlarmScheduler.rescheduleIfEnabled(app)
        }
        postAlarmNotification(app, smartWake)

        if (settings.alarmVibration) {
            vibrate(app)
        }

        val mix = MixStore(app).loadLast()
            ?: Presets.all.first().let { SavedMix(it.title, it.layers) }

        val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "reposo:alarm").apply {
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }

        val pending = goAsync()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()

        future.addListener({
            var finished = false
            val done = {
                if (!finished) {
                    finished = true
                    if (wakeLock.isHeld) wakeLock.release()
                    MediaController.releaseFuture(future)
                    pending.finish()
                }
            }
            try {
                val controller = future.get()
                val args = Bundle().apply {
                    putString(PlaybackCommands.KEY_TITLE, mix.title)
                    putStringArray(PlaybackCommands.KEY_IDS, mix.layers.keys.toTypedArray())
                    putFloatArray(PlaybackCommands.KEY_VOLUMES, mix.layers.values.toFloatArray())
                    putLong(PlaybackCommands.KEY_FADE_MS, ALARM_FADE_MS)
                    putBoolean(PlaybackCommands.KEY_IS_ALARM, true)
                }
                val command = controller.sendCustomCommand(PlaybackCommands.SET_MIX, args)
                command.addListener(
                    {
                        // Deja que el servicio arranque y el fade tome el control.
                        Handler(Looper.getMainLooper()).postDelayed({ done() }, 2_000)
                    },
                    ContextCompat.getMainExecutor(app),
                )
            } catch (_: Exception) {
                done()
            }
        }, ContextCompat.getMainExecutor(app))
    }

    private fun dismissAlarm(app: Context) {
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(ALARM_NOTIF_ID)
        cancelVibration(app)

        val pending = goAsync()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            try {
                val controller = future.get()
                controller.pause()
            } catch (_: Exception) {
            } finally {
                MediaController.releaseFuture(future)
                pending.finish()
            }
        }, ContextCompat.getMainExecutor(app))
    }

    private fun postAlarmNotification(context: Context, smartWake: Boolean = false) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Alarma", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisos del despertador de Sheepsleep"
            },
        )
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismiss = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_DISMISS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (smartWake) "Despertar inteligente · fase ligera" else "Es hora de despertar"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sheep_sleep_a)
            .setContentTitle("Buenos días ☀️")
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setContentIntent(openApp)
            .addAction(0, "Detener", dismiss)
            .build()
        manager.notify(ALARM_NOTIF_ID, notification)
    }

    private fun vibrate(context: Context) {
        val vibrator = getVibrator(context)
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 600, 500, 600, 500, 600), -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_ALARM)
                .build()
            vibrator.vibrate(effect, attrs)
        } else {
            @Suppress("DEPRECATION")
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, attrs)
        }
    }

    private fun cancelVibration(context: Context) {
        getVibrator(context).cancel()
    }

    private fun getVibrator(context: Context): Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    companion object {
        const val ACTION_DISMISS = "io.github.reposo.action.DISMISS_ALARM"
        const val EXTRA_SMART_WAKE = "io.github.reposo.extra.SMART_WAKE"
        private const val CHANNEL_ID = "alarm"
        private const val ALARM_NOTIF_ID = 30
        private const val ALARM_FADE_MS = 60_000L
        private const val WAKE_LOCK_TIMEOUT_MS = 10_000L

        fun triggerSmartAlarm(context: Context) {
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra(EXTRA_SMART_WAKE, true)
            }
            context.sendBroadcast(intent)
        }
    }
}
