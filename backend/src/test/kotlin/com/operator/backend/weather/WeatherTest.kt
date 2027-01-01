package com.operator.backend.weather

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.time.OffsetDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

class WeatherTest {

    @Test
    fun `knows a forecast question from one that only mentions weather`() {
        listOf(
            "what's the weather in Salina today", "is it going to rain tomorrow", "will it snow this weekend", "how hot is it outside",
            "do I need a jacket", "what's the temperature outside", "chance of storms tonight", "do I need an umbrella",
            "what's the temperature", "is it cold outside", "is it sunny out", "what's it like outside", "will it be hot tomorrow",
            "should I bring a coat", "when will the rain stop", "is there a tornado warning", "what's the humidity",
            "is it going to rain on my daughter's game tonight",
            "what's the weather this weekend", "how's the weather this morning", "give me the weather report", "is it going to rain in my area", "will the sun come out tomorrow",
            "weather in Sun Valley", "what's the weather in Jupiter, Florida", "what's the high for tomorrow", "are we getting snow", "what's the wind like", "what's the temp",
            "what's tomorrow looking like", "is it going to be a nice day",
            "is there a tornado", "are there any warnings", "will it thunder", "what temperature is it", "what's today's high", "how's tomorrow looking",
            "how much snow will we get", "will there be frost", "is it going to be cold for the game",
        ).forEach { assertTrue(WeatherQuestion.judge(it), it) }
        listOf(
            "who sang Purple Rain", "how hot is the sun", "what was the weather yesterday", "what temperature does water boil",
            "what's the sales forecast", "what's the best weather app", "who won the storm game", "will the Storm win tonight",
            "is the storm playing tonight", "how did they weather the storm", "my wife is feeling under the weather",
            "what's an umbrella policy", "how hot is it on the sun", "is it cold in the freezer", "is it cold in here", "will it get hot in the car", "is it wet paint", "is it clear to you", "will the Thunder win tonight", "are there any warnings on this label", "is there a warning light on",
        ).forEach { assertFalse(WeatherQuestion.judge(it), it) }
    }

    private val asked: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    private val agents = mutableSetOf<String?>()

    private fun period(start: String, end: String, day: Boolean, temperature: String, words: String, detail: String = "") =
        """{"startTime":"$start","endTime":"$end","isDaytime":$day,"temperature":$temperature,"temperatureUnit":"F","probabilityOfPrecipitation":{"unitCode":"wmoUnit:percent","value":20},"relativeHumidity":{"value":55},"windSpeed":"10 mph","shortForecast":"$words","detailedForecast":"$detail"}"""

    private val days = listOf(
        period("2026-09-24T06:00:00-05:00", "2026-09-24T18:00:00-05:00", true, "91", "Hot", "Hot all day."),
        period("2026-09-24T18:00:00-05:00", "2026-09-25T06:00:00-05:00", false, "66", "Cloudy", "Cloudy, with a low around 66."),
        period("2026-09-25T06:00:00-05:00", "2026-09-25T18:00:00-05:00", true, """{"unitCode":"wmoUnit:degC","value":26}""", "Showers"),
        period("2026-09-25T18:00:00-05:00", "2026-09-26T06:00:00-05:00", false, "60", "Clear"),
        period("2026-09-26T06:00:00-05:00", "2026-09-26T18:00:00-05:00", true, "75", "Sunny"),
    ).joinToString()

    private val salina = assertNotNull(Places.town("Salina, Kansas"))
    private var now = "2026-09-24T12:00:00-05:00"

    private fun service(home: Town? = salina, hourly: HttpStatusCode = HttpStatusCode.OK, hourlyDelay: Long = 0, alerts: String? = """{"features":[]}""", days: String = this.days) = WeatherService(
        home = home,
        clock = { OffsetDateTime.parse(now).toInstant().toEpochMilli() },
        graceMillis = 200,
        engine = MockEngine { request ->
            val url = request.url.toString()
            asked += url
            agents += request.headers[HttpHeaders.UserAgent]
            val json = headersOf(HttpHeaders.ContentType, "application/json")
            when {
                "/alerts/" in url -> alerts?.let { respond(it, HttpStatusCode.OK, json) } ?: respond("", HttpStatusCode.BadGateway)
                "/points/" in url -> respond("""{"properties":{"gridId":"ICT","gridX":60,"gridY":95,"timeZone":"America/Chicago"}}""", HttpStatusCode.OK, json)
                url.endsWith("hourly") -> {
                    delay(hourlyDelay)
                    respond(
                        """{"properties":{"periods":[${period("2026-09-24T22:00:00-05:00", "2026-09-24T23:00:00-05:00", false, "70", "Cloudy")},${period("2026-09-24T23:00:00-05:00", "2026-09-25T00:00:00-05:00", false, "68", "Cloudy")},${period("2026-09-25T00:00:00-05:00", "2026-09-25T01:00:00-05:00", false, "67", "Cloudy")}]}}""", hourly, json,
                    )
                }
                else -> respond("""{"properties":{"periods":[$days]}}""", HttpStatusCode.OK, json)
            }
        },
    )

    private suspend fun WeatherService.text(town: Town = salina) = assertNotNull(forecast(town)).text

    @Test
    fun `late at night tomorrow is called tomorrow, and what is over is left out`(): Unit = runBlocking {
        // Live, at 11pm on a Thursday, Friday's forecast came back as "today".
        now = "2026-09-24T23:10:00-05:00"
        val text = service().text()
        assertTrue("forecast for Salina, Kansas" in text && "It is Thursday, September 24, 11:10 PM there" in text, text)
        assertTrue("Tonight (Thursday night): Cloudy, with a low around 66." in text, text)
        assertTrue("Tomorrow (Friday): 79 degrees, showers, 20 percent" in text && "\nSaturday: 75 degrees" in text, text)
        assertTrue("This hour: 68 degrees" in text && "humidity 55 percent" in text && "tomorrow 12 AM 67 degrees" in text, text)
        assertFalse("Hot" in text || "70 degrees" in text, text)
        assertEquals(setOf<String?>("operator-voice-assistant"), agents)
    }

    @Test
    fun `a forecast kept across midnight is named again`(): Unit = runBlocking {
        val service = service()
        now = "2026-09-24T23:55:00-05:00"
        assertTrue("Tomorrow (Friday): 79" in service.text())
        val calls = asked.size
        now = "2026-09-25T00:03:00-05:00"
        val text = service.text()
        assertTrue("Until morning: " in text && "Today (Friday): 79" in text && "Tonight (Friday night): 60" in text, text)
        // Only the warnings are asked for again; ten minutes on, everything is.
        assertEquals(listOf(true), asked.drop(calls).map { "/alerts/" in it })
        now = "2026-09-25T00:20:00-05:00"
        service.text()
        assertEquals(calls + 4, asked.size)
    }

    @Test
    fun `only the town's position is sent`(): Unit = runBlocking {
        service().text()
        assertTrue(asked.all { it.startsWith("https://api.weather.gov/") && "alina" !in it }, asked.toString())
        assertTrue(asked.any { "/points/${salina.latitude},${salina.longitude}" in it }, asked.toString())
    }

    @Test
    fun `slow or missing extras do not cost the forecast`(): Unit = runBlocking {
        assertTrue("Cloudy" in service(hourly = HttpStatusCode.InternalServerError).text())
        assertTrue("Cloudy" in service(hourlyDelay = 60_000).text())
        assertTrue("could not be checked" in service(alerts = null).text())
        assertNull(service(days = "").forecast(salina))
    }

    @Test
    fun `all of it together has one time limit, and a question about warnings waits for them`(): Unit = runBlocking {
        fun slow(alertDelay: Long) = WeatherService(
            home = salina, clock = { OffsetDateTime.parse(now).toInstant().toEpochMilli() }, graceMillis = 50, wholeMillis = 900,
            engine = MockEngine { request ->
                val url = request.url.toString()
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                when {
                    "/alerts/" in url -> { delay(alertDelay); respond("""{"features":[{"properties":{"event":"Tornado Warning"}}]}""", HttpStatusCode.OK, json) }
                    "/points/" in url -> respond("""{"properties":{"gridId":"ICT","gridX":60,"gridY":95,"timeZone":"America/Chicago"}}""", HttpStatusCode.OK, json)
                    url.endsWith("hourly") -> { delay(60_000); respond("", HttpStatusCode.OK, json) }
                    else -> respond("""{"properties":{"periods":[$days]}}""", HttpStatusCode.OK, json)
                }
            },
        )
        assertTrue("could not be checked" in assertNotNull(slow(500).forecast(salina)).text)
        assertTrue("said first: Tornado Warning" in assertNotNull(slow(500).forecast(salina, warningsAsked = true)).text)
        val startedAt = System.nanoTime()
        assertTrue("could not be checked" in assertNotNull(slow(60_000).forecast(salina, warningsAsked = true)).text)
        assertTrue((System.nanoTime() - startedAt) / 1_000_000 < 2_500)
    }

    @Test
    fun `a warning in force is said first, and a town in another state is named with it`(): Unit = runBlocking {
        val text = service(alerts = """{"features":[{"properties":{"event":"Tornado Warning","severity":"Extreme","ends":"2026-09-24T13:15:00-05:00","expires":"2026-09-24T13:00:00-05:00"}},{"properties":{"event":"Tornado Watch","ends":"soon"}},{"properties":[]}]}""").text()
        assertTrue("to be said first: Tornado Warning until 1:15 PM; Tornado Watch." in text && "Say the town" !in text, text)
        assertTrue("Say the town and the state, Denver, Colorado" in service().text(assertNotNull(Places.town("Denver, CO"))))
    }

    @Test
    fun `the worst comes first, once, and a test or a cancelled warning not at all`(): Unit = runBlocking {
        fun alert(event: String, severity: String, more: String = "") = """{"properties":{"event":"$event","severity":"$severity"$more}}"""
        val text = service(
            alerts = listOf(
                alert("Air Quality Alert", "Unknown"), alert("Heat Advisory", "Moderate"), alert("Flood Watch", "Severe"), alert("Wind Advisory", "Minor"),
                alert("Frost Advisory", "Minor"), alert("Red Flag Warning", "Severe"), alert("Tornado Warning", "Unknown"), alert("Tornado Warning", "Extreme"), alert("Winter Storm Warning", "Severe"), alert("tornado emergency", "Extreme"),
                alert("Blizzard Warning", "Severe", ""","messageType":"Cancel""""), alert("Tsunami Warning", "Extreme", ""","status":"Test""""),
            ).joinToString(",", """{"features":[""", "]}"),
        ).text()
        assertTrue("to be said first: tornado emergency; Tornado Warning; Winter Storm Warning.\n" in text, text)
        assertTrue("only if it bears on what was asked: Red Flag Warning; Flood Watch; Heat Advisory; Wind Advisory; and 2 more." in text, text)
        assertFalse("Blizzard" in text || "Tsunami" in text, text)
        // Four are named. One about the telephones is not among them, and a storm surge is.
        val many = service(
            alerts = listOf("911 Telephone Outage Emergency", "Child Abduction Emergency", "Winter Storm Warning", "Flood Warning", "High Wind Warning", "Storm Surge Warning", "Flash Flood Warning")
                .joinToString(",", """{"features":[""", "]}") { alert(it, "Extreme") },
        ).text()
        assertTrue("to be said first: Flash Flood Warning; Storm Surge Warning; " in many, many)
        assertTrue("only if it bears on what was asked: 911 Telephone Outage Emergency; Child Abduction Emergency." in many, many)
    }
}
