package com.operator.app.tools

import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.util.Log
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One thing on the calendar. All-day ones begin at midnight here, whatever zone they were written in. */
data class CalendarEvent(val title: String, val beginMillis: Long, val endMillis: Long, val allDay: Boolean = false) {
    override fun toString() = "CalendarEvent(at=$beginMillis, allDay=$allDay)"
}

/** What is on the phone's calendars, for reading out and nothing else. */
interface CalendarReader {
    val allowed: Boolean

    /** In order, those the user declined and those on hidden calendars left out. Null when it cannot be read. */
    suspend fun between(fromMillis: Long, toMillis: Long): List<CalendarEvent>?
}

class PhoneCalendar(private val context: Context, private val permitted: () -> Boolean, private val zone: () -> ZoneId = ZoneId::systemDefault) : CalendarReader {
    override val allowed: Boolean get() = permitted()

    override suspend fun between(fromMillis: Long, toMillis: Long): List<CalendarEvent>? = withContext(Dispatchers.IO) {
        try {
            // A day more on each side, because an all-day event is stored as a day in Greenwich.
            val uri = Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, fromMillis - DAY_MILLIS); ContentUris.appendId(it, toMillis + DAY_MILLIS) }.build()
            context.contentResolver.query(
                uri,
                arrayOf(Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY),
                "${Instances.VISIBLE} = 1 AND ${Instances.SELF_ATTENDEE_STATUS} != ${Attendees.ATTENDEE_STATUS_DECLINED} AND (${Instances.STATUS} IS NULL OR ${Instances.STATUS} != ${Events.STATUS_CANCELED})",
                null,
                "${Instances.BEGIN} ASC",
            )?.use { rows ->
                buildList {
                    while (rows.moveToNext()) {
                        val allDay = rows.getInt(3) == 1
                        add(CalendarEvent(rows.getString(0).orEmpty(), here(rows.getLong(1), allDay), here(rows.getLong(2), allDay), allDay))
                    }
                }.filter { it.endMillis > fromMillis && it.beginMillis < toMillis }
                    // The same meeting on two calendars is one meeting.
                    .distinctBy { it.title.trim().lowercase() to it.beginMillis }.sortedBy { it.beginMillis }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PhoneCalendar", "Calendar not read: ${e::class.simpleName}")
            null
        }
    }

    private fun here(millis: Long, allDay: Boolean) = if (allDay) startOfDayHere(millis, zone()) else millis

    companion object {
        private const val DAY_MILLIS = 86_400_000L

        /** The start here of the day that [utcMillis] is the start of in Greenwich. */
        fun startOfDayHere(utcMillis: Long, zone: ZoneId): Long = LocalDate.ofInstant(Instant.ofEpochMilli(utcMillis), ZoneOffset.UTC).atTime(LocalTime.MIN).atZone(zone).toInstant().toEpochMilli()
    }
}
