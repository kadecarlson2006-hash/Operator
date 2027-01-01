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

/** A forecast ready to be put in front of the model. */
data class WeatherReport(val place: String, val text: String)

/**
 * The official US forecast, asked for directly (ADR-058).
 *
 * Web search answered weather questions with pages, and the model then guessed which day a page
 * was about: at 11pm it called Friday's forecast "today". Here each period arrives with its own
 * start time and is named relative to now, in the zone of the place, before a model sees it.
 *
 * Shapes taken from the National Weather Service OpenAPI document (3.12.2) and Open-Meteo's
 * published geocoding specification. UNKNOWN TO VERIFY: neither has been called from here.
 * Any failure returns null, and the question is searched for as before.
 */
class WeatherService(
    /** Used when no place is named, such as "Salina, Kansas". */
    private val home: String? = null,
    engine: HttpClientEngine? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val forecastUrl: String = "https://api.weather.gov",
    private val placesUrl: String = "https://geocoding-api.open-meteo.com",
    private val timeoutMillis: Long = 4_000,
) : Closeable {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val client = engine?.let { HttpClient(it) } ?: HttpClient(CIO)

    private data class Spot(val name: String, val grid: String, val zone: ZoneId)
    private data class Kept(val report: WeatherReport, val atMillis: Long)

    private val spots = ConcurrentHashMap<String, Spot>()
    private val reports = ConcurrentHashMap<String, Kept>()

    /** The forecast for [place], or for home. Null when there is none to give. */
    suspend fun forecast(place: String?): WeatherReport? {
        val wanted = (place ?: home)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val key = wanted.lowercase()
        reports[key]?.takeIf { clock() - it.atMillis in 0 until KEEP_MILLIS }?.let { return it.report }
        return try {
            withTimeoutOrNull(timeoutMillis) {
                val spot = spots[key] ?: find(wanted)?.also { if (spots.size < MAX_KEPT) spots[key] = it }
                spot?.let { report(it) }
            }?.also { if (reports.size >= MAX_KEPT) reports.clear(); reports[key] = Kept(it, clock()) }
                ?: null.also { log.info("No official forecast available, searching instead") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.warn("Official forecast failed, searching instead: {}", e::class.simpleName)
            null
        }
    }

    private suspend fun find(wanted: String): Spot? {
        val (city, state) = splitState(wanted)
        val found = get("$placesUrl/v1/search", "name" to listOfNotNull(city, state).joinToString(", "), "countryCode" to "US", "count" to "10")
            ?.let { json.decodeFromString<Places>(it) }?.results.orEmpty()
        // Three letters or more match the start of a name, so "Salina" also brings back Salinas.
        val best = found.filter { it.name.equals(city, ignoreCase = true) }.ifEmpty { found }.maxByOrNull { it.population } ?: return null
        val at = "%.4f,%.4f".format(Locale.US, best.latitude, best.longitude)
            .split(',').joinToString(",") { it.trimEnd('0').trimEnd('.') }
        val point = get("$forecastUrl/points/$at")?.let { json.decodeFromString<Feature<Point>>(it) }?.properties ?: return null
        return Spot(
            name = listOfNotNull(best.name, best.admin1).joinToString(", "),
            grid = "${point.gridId}/${point.gridX},${point.gridY}",
            zone = ZoneId.of(point.timeZone),
        )
    }

    private suspend fun report(spot: Spot): WeatherReport? = coroutineScope {
        val days = async { periods("$forecastUrl/gridpoints/${spot.grid}/forecast") }
        // Worth having, not worth failing for.
        val hours = async { runCatching { periods("$forecastUrl/gridpoints/${spot.grid}/forecast/hourly") }.getOrDefault(emptyList()) }
        val now = Instant.ofEpochMilli(clock()).atZone(spot.zone)
        val ahead = days.await().filter { it.ends(spot.zone).isAfter(now) }
        if (ahead.isEmpty()) return@coroutineScope null
        WeatherReport(spot.name, describe(spot.name, now, ahead, hours.await().filter { it.ends(spot.zone).isAfter(now) }))
    }

    private suspend fun periods(url: String): List<Period> =
        get(url)?.let { json.decodeFromString<Feature<Forecast>>(it) }?.properties?.periods.orEmpty()

    private fun describe(place: String, now: ZonedDateTime, days: List<Period>, hours: List<Period>): String = buildString {
        appendLine("National Weather Service forecast for $place, fetched just now. It is ${now.format(CLOCK)} there.")
        hours.firstOrNull()?.let { appendLine("This hour: ${it.brief()}") }
        days.take(MAX_PERIODS).forEachIndexed { i, p ->
            val label = label(p, now, first = i == 0)
            // The full wording for what people ask about; a line each for the rest of the week.
            appendLine("$label: ${if (i < DETAILED_PERIODS) p.detailedForecast?.takeIf { it.isNotBlank() } ?: p.brief() else p.brief()}")
        }
        if (hours.size > 1) {
            appendLine("Hour by hour: " + hours.drop(1).take(MAX_HOURS).joinToString("; ") {
                val at = it.starts(now.zone)
                val day = if (at.toLocalDate() == now.toLocalDate()) "" else "tomorrow "
                "$day${at.format(HOUR)} ${it.brief()}"
            })
        }
    }.trim()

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
            header("Accept", if (url.startsWith(forecastUrl)) "application/geo+json" else "application/json")
            query.forEach { (k, v) -> parameter(k, v) }
        }
        if (!response.status.isSuccess()) {
            log.info("Weather lookup answered {}", response.status.value)
            return null
        }
        return response.bodyAsText()
    }

    override fun close() = client.close()

    @Serializable private data class Places(val results: List<Place> = emptyList())

    @Serializable private data class Place(
        val name: String = "", val latitude: Double = 0.0, val longitude: Double = 0.0,
        val admin1: String? = null, val population: Long = 0,
    )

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
        private const val MORNING = 6
        private val CLOCK = DateTimeFormatter.ofPattern("EEEE, MMMM d, h:mm a", Locale.US)
        private val HOUR = DateTimeFormatter.ofPattern("h a", Locale.US)

        /** The place service wants a comma before a state, and nobody says one. */
        internal fun splitState(place: String): Pair<String, String?> {
            place.split(',', limit = 2).takeIf { it.size == 2 }?.let { return it[0].trim() to it[1].trim() }
            val state = STATES.filter { place.endsWith(" $it", ignoreCase = true) }.maxByOrNull { it.length } ?: return place to null
            return place.dropLast(state.length).trim() to state
        }

        private val STATES = listOf(
            "Alabama", "Alaska", "Arizona", "Arkansas", "California", "Colorado", "Connecticut", "Delaware", "Florida", "Georgia",
            "Hawaii", "Idaho", "Illinois", "Indiana", "Iowa", "Kansas", "Kentucky", "Louisiana", "Maine", "Maryland", "Massachusetts",
            "Michigan", "Minnesota", "Mississippi", "Missouri", "Montana", "Nebraska", "Nevada", "New Hampshire", "New Jersey",
            "New Mexico", "New York", "North Carolina", "North Dakota", "Ohio", "Oklahoma", "Oregon", "Pennsylvania", "Rhode Island",
            "South Carolina", "South Dakota", "Tennessee", "Texas", "Utah", "Vermont", "Virginia", "Washington", "West Virginia",
            "Wisconsin", "Wyoming",
        )
    }
}
