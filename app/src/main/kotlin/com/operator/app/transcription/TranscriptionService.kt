package com.operator.app.transcription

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
import android.util.Log
import androidx.core.app.NotificationCompat
import com.operator.app.MainActivity
import com.operator.app.OperatorApplication
import com.operator.app.R
import com.operator.app.reach.Ask
import com.operator.app.di.OperatorContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps listening alive when the app is not in front (Milestone 11).
 *
 * Android only permits continuous capture from a foreground service, and from API 34 that service
 * must declare the `microphone` type. It is started from a user action while the app is visible,
 * which is the path Android 14+ still allows; it is never started from the background.
 *
 * The ongoing notification is not just a platform requirement. An assistant that listens without
 * a visible sign of it is exactly what the brief's privacy rules are against, so the notification
 * says plainly that Operator is listening and carries a STOP action that works without opening
 * the app.
 *
 * The service owns no audio itself. It holds the process in the foreground for the lifetime of a
 * listening session; `GlassesAudioCoordinator` (Milestone 10) decides who actually holds the
 * microphone, pausing capture while Operator speaks. The service always goes through the
 * coordinator, never straight to [ListenController], so those pauses and resumes stay consistent.
 */
class TranscriptionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watching: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopListening()
                return START_NOT_STICKY
            }
            ACTION_ASK -> {
                (application as? OperatorApplication)?.container?.askNow()
                return START_STICKY
            }
            ACTION_MUTE -> {
                (application as? OperatorApplication)?.container?.stateManager?.emergencyMute()
                return START_STICKY
            }
            ACTION_UNMUTE -> {
                (application as? OperatorApplication)?.container?.stateManager?.unmute()
                return START_STICKY
            }
            null -> {
                // Android ended the process and is putting the service back. A microphone may not
                // be opened from the background, and trying crashes, so say so and offer the way back.
                offerToResume()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val container = (application as? OperatorApplication)?.container
        if (container == null) {
            Log.e(TAG, "No container; refusing to run without somewhere to send audio")
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            startInForeground()
        } catch (e: RuntimeException) {
            // Refused: started from the background, or the microphone permission was taken away.
            Log.w(TAG, "Could not hold the foreground: ${e::class.simpleName}")
            offerToResume()
            stopSelf()
            return START_NOT_STICKY
        }
        // Milestone 10 owns whether the microphone may be taken at all — it refuses while
        // Operator is speaking, muted, or OFF. Holding the foreground with no microphone would be
        // a notification that lies, so if the coordinator says no, this service stands down.
        if (!container.glassesAudio.startListening()) {
            Log.i(TAG, "Coordinator declined the microphone; not holding the foreground")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        watch(container)
        return START_STICKY
    }

    /** Keeps the notification truthful, and ends with the session however the session ends. */
    private fun watch(container: OperatorContainer) {
        if (watching?.isActive == true) return
        watching = scope.launch {
            launch {
                combine(container.stateManager.state, container.listen.state, container.calls.active, container.glassesAway) { operator, listen, onCall, away ->
                    when {
                        !operator.isProcessing -> Shown.OFF
                        operator.muted -> Shown.MUTED
                        onCall -> Shown.ON_CALL
                        away -> Shown.AWAY
                        listen.status == ListenStatus.TAKEN -> Shown.MICROPHONE_TAKEN
                        listen.status.deaf -> Shown.NO_MICROPHONE
                        else -> Shown.LISTENING
                    }
                }.distinctUntilChanged().collect { shown ->
                    getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildNotification(shown))
                }
            }
            container.glassesAudio.session.first { !it }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun offerToResume() {
        createChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_listening)
            .setContentTitle("Operator stopped listening")
            .setContentText("Tap to start again.")
            .setAutoCancel(true)
            .setContentIntent(Ask.pending(this, Ask.RESUME))
            .build()
        getSystemService(NotificationManager::class.java)?.notify(RESUME_NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        scope.cancel()
        // Whatever ends the service ends the microphone: the notification going away and capture
        // continuing would be the dishonest combination. Through the coordinator, so a pending
        // auto-resume after speech is revoked rather than reopening the microphone behind us.
        (application as? OperatorApplication)?.container?.glassesAudio?.stopListening()
        super.onDestroy()
    }

    private fun stopListening() {
        (application as? OperatorApplication)?.container?.glassesAudio?.stopListening()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startInForeground() {
        createChannel()
        getSystemService(NotificationManager::class.java)?.cancel(RESUME_NOTIFICATION_ID)
        val notification = buildNotification(Shown.LISTENING)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Listening", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown whenever Operator has the microphone open."
                setShowBadge(false)
            },
        )
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun command(requestCode: Int, action: String): PendingIntent = PendingIntent.getService(
        this,
        requestCode,
        Intent(this, TranscriptionService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private enum class Shown(val title: String, val text: String) {
        LISTENING("Operator is listening", "Say “Hey Operator”, or press Ask."),
        MUTED("Operator is muted", "The microphone is closed."),
        ON_CALL("Operator is waiting", "The microphone is closed while you are on a call."),
        AWAY("Operator is waiting for your glasses", "The microphone is closed until they are back."),
        OFF("Operator is off", "The microphone is closed."),
        MICROPHONE_TAKEN("Operator can't hear", "Another app is using the microphone."),
        NO_MICROPHONE("Operator can't hear", "The microphone is not available. Trying again."),
    }

    private fun buildNotification(shown: Shown): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_listening)
            .setContentTitle(shown.title)
            // Deliberately no transcript text: the notification is visible on a lock screen.
            .setContentText(shown.text)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openApp())
            .apply {
                if (shown == Shown.LISTENING) addAction(0, "Ask", command(3, ACTION_ASK))
                if (shown == Shown.LISTENING || shown == Shown.NO_MICROPHONE || shown == Shown.MICROPHONE_TAKEN) addAction(0, "Mute", command(4, ACTION_MUTE))
                if (shown == Shown.MUTED) addAction(0, "Unmute", command(2, ACTION_UNMUTE))
            }
            .addAction(0, "Stop listening", command(1, ACTION_STOP))
            .build()
    }

    companion object {
        private const val TAG = "TranscriptionService"
        private const val CHANNEL_ID = "operator-listening"
        private const val NOTIFICATION_ID = 1
        private const val RESUME_NOTIFICATION_ID = 2
        const val ACTION_START = "com.operator.app.action.START_LISTENING"
        const val ACTION_ASK = "com.operator.app.action.ASK"
        const val ACTION_MUTE = "com.operator.app.action.MUTE"
        const val ACTION_UNMUTE = "com.operator.app.action.UNMUTE"
        const val ACTION_STOP = "com.operator.app.action.STOP_LISTENING"

        /** Call only from the foreground, in response to a user action. */
        fun start(context: Context) {
            context.startForegroundService(Intent(context, TranscriptionService::class.java).setAction(ACTION_START))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, TranscriptionService::class.java).setAction(ACTION_STOP))
        }
    }
}
