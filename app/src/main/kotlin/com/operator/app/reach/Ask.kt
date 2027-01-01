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

    /** Through the same door: go on listening, without asking anything. */
    const val RESUME = "com.operator.app.action.RESUME"

    fun intent(context: Context, action: String = Intent.ACTION_VIEW): Intent = Intent(action).setClassName(context, DOOR)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun pending(context: Context, action: String = Intent.ACTION_VIEW): PendingIntent = PendingIntent.getActivity(context, 10, intent(context, action), PendingIntent.FLAG_IMMUTABLE)

    /** What was pressed, or null. Picking Operator from the recent apps repeats the intent it was first opened with, and is not a press. */
    fun pressed(intent: Intent?): String? =
        intent?.takeIf { it.component?.className == DOOR && it.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 }?.let { it.action ?: Intent.ACTION_VIEW }
}
