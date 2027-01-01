package com.operator.app.tools

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.operator.app.OperatorApplication
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Android starting the app, or waking it, because a reminder is due. Also after a restart of the
 * phone or an update, which lose the alarm: starting the app sets it again.
 */
class ReminderAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as OperatorApplication).container
        if (intent.action == STOP) { container.stopRinging(); return }
        val saying = container.reminders.check() ?: return
        // Without this Android may end the process in the middle of the sentence. It allows about ten seconds.
        val pending = goAsync()
        container.appScope.launch {
            withTimeoutOrNull(MOST_MILLIS) { saying.join() }
            pending.finish()
        }
    }

    companion object {
        private const val STOP = "com.operator.app.STOP_ALARM"

        /** What the STOP button on a ringing alarm does. */
        fun stop(context: Context): PendingIntent =
            PendingIntent.getBroadcast(context, 1, Intent(context, ReminderAlarm::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)

        private const val MOST_MILLIS = 9_000L

        fun set(context: Context, atMillis: Long?) {
            val manager = context.getSystemService(AlarmManager::class.java) ?: return
            val pending = PendingIntent.getBroadcast(
                context, 0, Intent(context, ReminderAlarm::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (atMillis == null) return manager.cancel(pending)
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
            } catch (e: SecurityException) {
                // Exact alarms can be refused. A late one is better than none.
                Log.w("ReminderAlarm", "Exact alarms are not allowed; this may be late")
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
            }
        }
    }
}
