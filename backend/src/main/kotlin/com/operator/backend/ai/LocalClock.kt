package com.operator.backend.ai

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The time where the user is. Their phone says which zone that is: the backend's own is a guess,
 * and wrong in a container, which runs on UTC and calls Thursday evening in Kansas Friday.
 */
internal object LocalClock {
    const val DATE = "EEEE, MMMM d, yyyy"
    const val DATE_AND_TIME = "EEEE, MMMM d, yyyy, h:mm a"

    fun zone(name: String?, fallback: ZoneId = ZoneId.systemDefault()): ZoneId =
        name?.let { runCatching { ZoneId.of(it.trim()) }.getOrNull() } ?: fallback

    fun now(
        zoneName: String?,
        pattern: String = DATE_AND_TIME,
        atMillis: Long = System.currentTimeMillis(),
        fallback: ZoneId = ZoneId.systemDefault(),
    ): String = Instant.ofEpochMilli(atMillis).atZone(zone(zoneName, fallback)).format(DateTimeFormatter.ofPattern(pattern, Locale.US))
}
