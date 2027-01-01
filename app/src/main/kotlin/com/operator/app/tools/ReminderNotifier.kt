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
 * reminder that was missed has to be somewhere. The lock screen shows only that there is one.
 */
class ReminderNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** [aloud] when it is also about to be said, and so needs no sound of its own. False when it could not be shown. */
    fun show(reminder: Reminder, aloud: Boolean): Boolean {
        if (manager == null || !manager.areNotificationsEnabled()) return false
        val channel = if (reminder.kind == Kind.ALARM) ALARMS else if (aloud) SAID else REMINDERS
        createChannels()
        if (manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        fun builder(title: String) = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_listening)
            .setContentTitle(title)
            .setWhen(reminder.atMillis)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setCategory(if (reminder.kind == Kind.REMINDER) Notification.CATEGORY_REMINDER else Notification.CATEGORY_ALARM)
        val title = reminder.kind.name.lowercase().replaceFirstChar(Char::titlecase)
        val notification = builder(title)
            .setContentText(reminder.line.removePrefix("Reminder: "))
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(builder(title).build())
            .setContentIntent(open())
            .build()
        // An alarm goes on until it is seen to, or for five minutes.
        if (reminder.kind == Kind.ALARM) notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager.notify(TAG, (reminder.atMillis to reminder.line).hashCode(), notification)
        return true
    }

    private fun open(): PendingIntent? = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }

    private fun createChannels() {
        manager?.createNotificationChannels(
            listOf(
                NotificationChannel(REMINDERS, "Reminders", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(SAID, "Reminders already said aloud", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) },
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

    private companion object {
        const val TAG = "reminder"
        const val REMINDERS = "operator-reminders"
        const val SAID = "operator-reminders-said"
        const val ALARMS = "operator-alarms"
    }
}
