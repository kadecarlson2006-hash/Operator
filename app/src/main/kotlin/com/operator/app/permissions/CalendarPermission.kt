package com.operator.app.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Reading the calendar. Not asked for until the user asks about it, and then when the app is next open. */
class CalendarPermission(private val context: Context) {
    private val _wanted = MutableStateFlow(false)

    /** The user asked about their calendar and it could not be read for want of this. */
    val wanted: StateFlow<Boolean> = _wanted.asStateFlow()

    val granted: Boolean get() = ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun want() { _wanted.value = true }

    /** Asked, whatever the answer was. */
    fun asked() { _wanted.value = false }

    companion object {
        const val PERMISSION = Manifest.permission.READ_CALENDAR
    }
}
