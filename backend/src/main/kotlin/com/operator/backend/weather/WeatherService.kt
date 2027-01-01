package com.operator.backend.weather

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.io.Closeable
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import org.slf4j.LoggerFactory

/** A forecast ready to be put in front of the model. [place] is empty when there was no town to ask about. */
data class WeatherReport(val place: String, val text: String)

/**
 * The official US forecast, asked for directly (ADR-058).
 *
 * Web search answered weather questions with pages, and the model then guessed which day a page
 * was about: at 11pm it called Friday's forecast "today". Here each period arrives with its own
 * start time and is named relative to now, in the zone of the place, before a model sees it.
 *
 * All that leaves is the coordinates of a town (see [Places]). Shapes taken from the National
 * Weather Service OpenAPI document (3.12.2). UNKNOWN TO VERIFY: it has not been called from here.
 * Any failure returns null, and the question is searched for as before.
 */
class WeatherService(
    /** Used when no place is named, and to choose between towns of one name. */
    val home: Town? = null,
    engine: HttpClientEngine? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val forecastUrl: String = "https://api.weather.gov",
    private val timeoutMillis: Long = 4_000,
    /** How much longer than the forecast the extras may take. */
    private val graceMillis: Long = 800,
) : Closeable {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val client = engine?.let { HttpClient(it) } ?: HttpClient(CIO)

    private data class Spot(val grid: String, val zone: ZoneId)

    /** What the service said, not what was made of it: "tomorrow" is a different day after midnight. */
    private class Kept(val spot: Spot, val days: List<Period>, val hours: List<Period>, val atMillis: Long)

    private val spots = ConcurrentHashMap<Town, Spot>()
    private val kept = ConcurrentHashMap<Town, Kept>()

    suspend fun forecast(town: Town): WeatherReport? = try {
        withTimeoutOrNull(timeoutMillis) { report(town) }
            ?: null.also { log.info("No official forecast available, searching instead") }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("Official forecast failed, searching instead: {}", e::class.simpleName)
        null
    }

    private suspend fun report(town: Town): WeatherReport? = coroutineScope {
        // Asked for every time: a tornado warning does not wait ten minutes.
        val alerts = async { orNull { alerts(town) } }
        val recent = kept[town]?.takeIf { clock() - it.atMillis in 0 until KEEP_MILLIS } ?: fetch(town)
        val warnings = withTimeoutOrNull(graceMillis) { alerts.await() }
        alerts.cancel()
        if (recent == null) return@coroutineScope null
        val now = Instant.ofEpochMilli(clock()).atZone(recent.spot.zone)
        val days = recent.days.filter { it.ends(now.zone).isAfter(now) }
        if (days.isEmpty()) return@coroutineScope null
        WeatherReport(town.label, describe(town, now, days, recent.hours.filter { it.ends(now.zone).isAfter(now) }, warnings))
    }

    private suspend fun fetch(town: Town): Kept? = coroutineScope {
        val spot = spots[town] ?: find(town)?.also { makeRoom(spots); spots[town] = it } ?: return@coroutineScope null
        // Worth having, not worth failing for, or waiting long for.
        val hourly = async { orNull { periods("$forecastUrl/gridpoints/${spot.grid}/forecast/hourly") } }
        val days = periods("$forecastUrl/gridpoints/${spot.grid}/forecast")
        val hours = withTimeoutOrNull(graceMillis) { hourly.await() }
        hourly.cancel()
        Kept(spot, days, hours.orEmpty(), clock()).takeIf { days.isNotEmpty() }?.also { makeRoom(kept); kept[town] = it }
    }

    private fun makeRoom(cache: MutableMap<Town, *>) { if (cache.size >= MAX_KEPT) cache.clear() }

    private suspend fun <T> orNull(call: suspend () -> T): T? =
        try { call() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

    private suspend fun find(town: Town): Spot? {
        val point = get("$forecastUrl/points/${at(town)}")?.let { json.decodeFromString<Feature<Point>>(it) }?.properties ?: return null
        return Spot("${point.gridId}/${point.gridX},${point.gridY}", ZoneId.of(point.timeZone))
    }

    /** The service redirects coordinates that end in a zero. */
    private fun at(town: Town): String = listOf(town.latitude, town.longitude).joinToString(",") { "%.4f".format(Locale.US, it).trimEnd('0').trimEnd('.') }

    private suspend fun periods(url: String): List<Period> =
        get(url)?.let { json.decodeFromString<Feature<Forecast>>(it) }?.properties?.periods.orEmpty()

    /** Null when they could not be had, which is not the same as none. */
    private suspend fun alerts(town: Town): List<Alert>? =
        get("$forecastUrl/alerts/active", "point" to at(town))?.let { json.decodeFromString<Alerts>(it) }?.features?.map { it.properties }

    private fun describe(town: Town, now: ZonedDateTime, days: List<Period>, hours: List<Period>, alerts: List<Alert>?): String = buildString {
        appendLine("National Weather Service forecast for ${town.label}. It is ${now.format(CLOCK)} there; late in the evening, today's weather is tonight's.")
        if (home != null && town.state != home.state) appendLine("Say the state as well as the town: others share its name, and this may not be the one meant.")
        appendLine(
            when {
                alerts == null -> "Warnings could not be checked just now. If asked about them, say so."
                alerts.isEmpty() -> "No weather warnings or watches are in force there."
                else -> "In force there now, and worth saying first: " + alerts.take(MAX_ALERTS).joinToString("; ") { a ->
                    val until = (a.ends ?: a.expires)?.let { OffsetDateTime.parse(it).atZoneSameInstant(now.zone) }
                    a.event + until?.let { " until ${day(it, now)}${it.format(CLOCK_TIME)}" }.orEmpty()
                } + "."
            },
        )
        hours.firstOrNull()?.let { h -> appendLine("This hour: ${h.brief()}" + h.humidity()?.let { ", humidity $it percent" }.orEmpty()) }
        days.take(MAX_PERIODS).forEachIndexed { i, p ->
            val label = label(p, now, first = i == 0)
            // The full wording for what people ask about; a line each for the rest of the week.
            appendLine("$label: ${if (i < DETAILED_PERIODS) p.detailedForecast?.takeIf { it.isNotBlank() } ?: p.brief() else p.brief()}")
        }
        if (hours.size > 1) {
            appendLine("Hour by hour: " + hours.drop(1).take(MAX_HOURS).joinToString("; ") {
                val at = it.starts(now.zone)
                "${day(at, now)}${at.format(HOUR)} ${it.brief()}"
            })
        }
    }.trim()

    private fun day(at: ZonedDateTime, now: ZonedDateTime): String = when (at.toLocalDate().toEpochDay() - now.toLocalDate().toEpochDay()) {
        0L -> ""
        1L -> "tomorrow "
        else -> at.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US) + " "
    }

    private fun label(p: Period, now: ZonedDateTime, first: Boolean): String {
        val starts = p.starts(now.zone)
        val away = starts.toLocalDate().toEpochDay() - now.toLocalDate().toEpochDay()
        val weekday = starts.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)
        return when {
            // Past midnight the night in progress still belongs to the small hours of today.
            first && !p.isDaytime && now.hour < MORNING -> "Until morning"
            away <= 0L -> if (p.isDaytime) "Today ($weekday)" else "Tonight ($weekday night)"
            away == 1L -> if (p.isDaytime) "Tomorrow ($weekday)" else "Tomorrow night ($weekday night)"
            else -> if (p.isDaytime) weekday else "$weekday night"
        }
    }

    private suspend fun get(url: String, vararg query: Pair<String, String>): String? {
        val response = client.get(url) {
            // Required by the weather service. It asks for a contact address too; the user's is not ours to give.
            header("User-Agent", "operator-voice-assistant")
            header("Accept", "application/geo+json")
            query.forEach { (k, v) -> parameter(k, v) }
        }
        if (!response.status.isSuccess()) {
            log.info("Weather lookup answered {}", response.status.value)
            return null
        }
        return response.bodyAsText()
    }

    override fun close() = client.close()

    @Serializable private data class Alerts(val features: List<Feature<Alert>> = emptyList())

    @Serializable private data class Alert(val event: String = "A weather alert", val ends: String? = null, val expires: String? = null)

    @Serializable private data class Feature<T>(val properties: T)

    @Serializable private data class Point(val gridId: String, val gridX: Int, val gridY: Int, val timeZone: String)

    @Serializable private data class Forecast(val periods: List<Period> = emptyList())

    @Serializable private data class Period(
        val startTime: String,
        val endTime: String,
        val isDaytime: Boolean = true,
        /** A number today; the service says it will become `{ "unitCode", "value" }`. */
        val temperature: JsonElement? = null,
        val temperatureUnit: String? = null,
        val probabilityOfPrecipitation: JsonElement? = null,
        val windSpeed: JsonElement? = null,
        val relativeHumidity: JsonElement? = null,
        val shortForecast: String? = null,
        val detailedForecast: String? = null,
    ) {
        fun starts(zone: ZoneId): ZonedDateTime = OffsetDateTime.parse(startTime).atZoneSameInstant(zone)
        fun ends(zone: ZoneId): ZonedDateTime = OffsetDateTime.parse(endTime).atZoneSameInstant(zone)

        fun brief(): String = listOfNotNull(
            fahrenheit()?.let { "$it degrees" },
            shortForecast?.takeIf { it.isNotBlank() }?.lowercase(),
            number(probabilityOfPrecipitation)?.takeIf { it > 0 }?.let { "${it.toInt()} percent chance of rain or snow" },
            (windSpeed as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { "wind $it" },
        ).joinToString(", ")

        fun humidity(): Int? = number(relativeHumidity)?.toInt()

        private fun fahrenheit(): Int? {
            val value = number(temperature) ?: return null
            val unit = ((temperature as? JsonObject)?.get("unitCode") as? JsonPrimitive)?.contentOrNull ?: temperatureUnit
            return Math.round(if (unit?.endsWith("C") == true) value * 9 / 5 + 32 else value).toInt()
        }

        private fun number(e: JsonElement?): Double? =
            ((e as? JsonObject)?.get("value") as? JsonPrimitive ?: e as? JsonPrimitive)?.doubleOrNull
    }

    companion object {
        private val log = LoggerFactory.getLogger(WeatherService::class.java)
        private const val KEEP_MILLIS = 10 * 60_000L
        private const val MAX_KEPT = 50
        private const val MAX_PERIODS = 14
        private const val DETAILED_PERIODS = 4
        private const val MAX_HOURS = 24
        private const val MAX_ALERTS = 4
        private const val MORNING = 6
        private val CLOCK = DateTimeFormatter.ofPattern("EEEE, MMMM d, h:mm a", Locale.US)
        private val CLOCK_TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
        private val HOUR = DateTimeFormatter.ofPattern("h a", Locale.US)
    }
}
