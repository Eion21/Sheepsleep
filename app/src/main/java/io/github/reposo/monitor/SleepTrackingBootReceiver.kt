package io.github.reposo.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.reposo.data.ReposoDatabase
import io.github.reposo.player.AlarmScheduler
import io.github.reposo.player.BedtimeReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Al reiniciar el teléfono muere todo el proceso: se reprograman la alarma y el
 * recordatorio de dormir, y si quedó una noche abierta se intenta reanudar el
 * seguimiento de movimiento.
 */
class SleepTrackingBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                resumeIfNeeded(appContext)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Reprograma alarmas/recordatorios y reanuda el seguimiento si quedó una noche abierta. */
        suspend fun resumeIfNeeded(context: Context) {
            AlarmScheduler.rescheduleIfEnabled(context)
            BedtimeReminderScheduler.rescheduleIfEnabled(context)
            val dao = ReposoDatabase.get(context).sleepSessions()
            if (dao.openSession() != null) {
                try {
                    SleepTrackingService.start(context)
                } catch (_: Exception) {
                    // Android 14+ puede bloquear startForegroundService desde BOOT_COMPLETED.
                }
            }
        }
    }
}
