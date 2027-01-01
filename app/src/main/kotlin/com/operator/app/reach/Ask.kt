package com.operator.app.reach

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * Opens Operator already listening for a question: the app shortcut, the tile and the widget.
 *
 * The door is an alias of the main screen that other apps cannot use, or any of them could open the
 * microphone.
 */
object Ask {
    const val DOOR = "com.operator.app.Ask"

    fun intent(context: Context): Intent = Intent(Intent.ACTION_VIEW).setClassName(context, DOOR)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun pending(context: Context): PendingIntent = PendingIntent.getActivity(context, 10, intent(context), PendingIntent.FLAG_IMMUTABLE)

    fun isAsked(intent: Intent?): Boolean = intent?.component?.className == DOOR
}
