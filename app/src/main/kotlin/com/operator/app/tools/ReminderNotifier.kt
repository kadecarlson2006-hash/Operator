package com.operator.app.tools

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import com.operator.app.R
import com.operator.core.tools.LocalRequest.Kind

/**
 * Leaves every reminder on the screen as well as saying it. Speech can fail in many ways, and a
 * reminder that was missed has to be somewhere. It always makes a sound: that the glasses are connected
 * does not mean they are being worn. A reminder's words are not shown on the lock screen.
 */
class ReminderNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Whether an alarm set now would be heard. */
    fun canRing(): Boolean = allowed(ALARMS)

    private fun allowed(channel: String): Boolean {
        if (manager == null || !manager.areNotificationsEnabled()) return false
        createChannels()
        return manager.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** False when it could not be shown. */
    fun show(reminder: Reminder): Boolean = show(reminder, if (reminder.kind == Kind.ALARM) ALARMS else REMINDERS)

    /** Stops every alarm going off now. False when none is. */
    fun stopRinging(): Boolean {
        val ringing = manager?.activeNotifications.orEmpty().filter { it.tag == TAG && it.notification.channelId == ALARMS }
        ringing.forEach { manager?.cancel(TAG, it.id) }
        return ringing.isNotEmpty()
    }

    /** An alarm nobody stopped goes quiet and stays on the screen. */
    fun settle(reminder: Reminder) {
        val id = id(reminder)
        if (manager?.activeNotifications.orEmpty().none { it.tag == TAG && it.id == id && it.notification.channelId == ALARMS }) return
        manager?.cancel(TAG, id)
        show(reminder, MISSED)
    }

    private fun show(reminder: Reminder, channel: String): Boolean {
        if (manager == null || !allowed(channel)) return false
        val builder = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_listening)
            .setContentTitle((if (channel == MISSED) "Missed: " else "") + reminder.kind.name.lowercase().replaceFirstChar(Char::titlecase))
            .setWhen(reminder.atMillis)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setCategory(if (reminder.kind == Kind.REMINDER) Notification.CATEGORY_REMINDER else Notification.CATEGORY_ALARM)
            .setContentText(reminder.line.removePrefix("Reminder: "))
            .setVisibility(if (reminder.kind == Kind.REMINDER) Notification.VISIBILITY_SECRET else Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open())
        // An alarm goes on until it is stopped, or for five minutes. The timeout is for when the app is gone by then.
        if (channel == ALARMS) builder.setTimeoutAfter(RING_MILLIS + 30_000).addAction(Notification.Action.Builder(null, "STOP", ReminderAlarm.stop(context)).build())
        val notification = builder.build()
        if (channel == ALARMS) notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager.notify(TAG, id(reminder), notification)
        return true
    }

    private fun id(reminder: Reminder) = (reminder.atMillis to reminder.line).hashCode()

    private fun open(): PendingIntent? = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }

    private fun createChannels() {
        manager?.createNotificationChannels(
            listOf(
                NotificationChannel(REMINDERS, "Reminders", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(MISSED, "Missed alarms", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) },
                NotificationChannel(ALARMS, "Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    )
                    enableVibration(true)
                },
            ),
        )
    }

    companion object {
        const val RING_MILLIS = 5 * 60_000L
        private const val TAG = "reminder"
        private const val REMINDERS = "operator-reminders"
        private const val MISSED = "operator-alarms-missed"
        private const val ALARMS = "operator-alarms"
    }
}
