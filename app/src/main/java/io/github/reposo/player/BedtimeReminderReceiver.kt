package io.github.reposo.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.reposo.MainActivity
import io.github.reposo.R

/** Muestra una notificación suave a la hora configurada de ir a dormir y reprograma la siguiente. */
class BedtimeReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        BedtimeReminderScheduler.rescheduleIfEnabled(app)

        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Recordatorio de dormir", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openApp = PendingIntent.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_sheep_sleep_a)
            .setContentTitle("Hora de preparar tu descanso 🐑")
            .setContentText("Toca para abrir Sheepsleep y empezar tu rutina")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        manager.notify(NOTIF_ID, notification)
    }

    private companion object {
        const val CHANNEL_ID = "bedtime_reminder"
        const val NOTIF_ID = 31
    }
}
