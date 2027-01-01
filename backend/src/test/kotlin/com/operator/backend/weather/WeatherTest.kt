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
import kotlinx.coroutines.runBlocking

class WeatherTest {

    @Test
    fun `knows a forecast question from one that only mentions weather`() {
        listOf(
            "what's the weather in Salina today", "is it going to rain tomorrow", "will it snow this weekend", "how hot is it outside",
            "do I need a jacket", "what's the temperature outside", "chance of storms tonight", "do I need an umbrella",
        ).forEach { assertTrue(WeatherQuestion.judge(it), it) }
        listOf(
            "who sang Purple Rain", "how hot is the sun", "what was the weather yesterday", "what temperature does water boil",
            "what's the sales forecast", "what's the best weather app", "who won the storm game",
        ).forEach { assertFalse(WeatherQuestion.judge(it), it) }
    }

    @Test
    fun `finds the place, and only a place`() {
        mapOf(
            "what's the weather in Salina today" to "Salina", "is it going to rain in Kansas City tomorrow" to "Kansas City",
            "what's the weather like in Salina, Kansas?" to "Salina, Kansas", "forecast for St. Louis" to "St. Louis",
            "what's the weather today" to null, "will it rain in the morning" to null, "what's the forecast for tomorrow" to null,
            "weather for the weekend" to null, "will it rain in an hour" to null,
        ).forEach { (question, place) -> assertEquals(place, WeatherQuestion.place(question), question) }
        assertEquals("Kansas City", WeatherQuestion.placeInFollowUp("and Kansas City?"))
        assertNull(WeatherQuestion.placeInFollowUp("what about tomorrow"))
        assertEquals("Salina" to "Kansas", WeatherService.splitState("Salina Kansas"))
        assertEquals("Charleston" to "West Virginia", WeatherService.splitState("Charleston West Virginia"))
        assertEquals("Kansas City" to null, WeatherService.splitState("Kansas City"))
    }

    private val asked = mutableListOf<String>()
    private val agents = mutableSetOf<String?>()

    private fun period(start: String, end: String, day: Boolean, temperature: String, words: String) =
        """{"startTime":"$start","endTime":"$end","isDaytime":$day,"temperature":$temperature,"temperatureUnit":"F","probabilityOfPrecipitation":{"unitCode":"wmoUnit:percent","value":20},"windSpeed":"10 mph","shortForecast":"$words","detailedForecast":""}"""

    private val days = listOf(
        period("2026-09-24T18:00:00-05:00", "2026-09-25T06:00:00-05:00", false, "66", "Cloudy"),
        period("2026-09-25T06:00:00-05:00", "2026-09-25T18:00:00-05:00", true, """{"unitCode":"wmoUnit:degC","value":26}""", "Showers"),
        period("2026-09-25T18:00:00-05:00", "2026-09-26T06:00:00-05:00", false, "60", "Clear"),
        period("2026-09-26T06:00:00-05:00", "2026-09-26T18:00:00-05:00", true, "75", "Sunny"),
    ).joinToString()

    private fun service(at: String, home: String? = null, hourly: HttpStatusCode = HttpStatusCode.OK, places: String? = null) = WeatherService(
        home = home,
        clock = { OffsetDateTime.parse(at).toInstant().toEpochMilli() },
        engine = MockEngine { request ->
            val url = request.url.toString()
            asked += url
            agents += request.headers[HttpHeaders.UserAgent]
            val json = headersOf(HttpHeaders.ContentType, "application/json")
            when {
                "geocoding" in url -> respond(
                    places ?: """{"results":[{"name":"Salina","latitude":38.95,"longitude":-111.86,"admin1":"Utah","population":2500},{"name":"Salinas","latitude":36.67,"longitude":-121.65,"admin1":"California","population":157000},{"name":"Salina","latitude":38.84028,"longitude":-97.61142,"admin1":"Kansas","population":47000}]}""",
                    HttpStatusCode.OK, json,
                )
                "/points/" in url -> respond("""{"properties":{"gridId":"ICT","gridX":60,"gridY":95,"timeZone":"America/Chicago"}}""", HttpStatusCode.OK, json)
                url.endsWith("hourly") -> respond(
                    """{"properties":{"periods":[${period("2026-09-24T23:00:00-05:00", "2026-09-25T00:00:00-05:00", false, "68", "Cloudy")},${period("2026-09-25T00:00:00-05:00", "2026-09-25T01:00:00-05:00", false, "67", "Cloudy")}]}}""", hourly, json,
                )
                else -> respond("""{"properties":{"periods":[$days]}}""", HttpStatusCode.OK, json)
            }
        },
    )

    @Test
    fun `late at night tomorrow is called tomorrow`(): Unit = runBlocking {
        // Live, at 11pm on a Thursday, Friday's forecast came back as "today".
        val report = assertNotNull(service("2026-09-24T23:10:00-05:00").forecast("Salina"))
        assertEquals("Salina, Kansas", report.place)
        assertTrue("It is Thursday, September 24, 11:10 PM there" in report.text, report.text)
        assertTrue("Tonight (Thursday night): 66 degrees" in report.text, report.text)
        assertTrue("Tomorrow (Friday): 79 degrees, showers, 20 percent" in report.text, report.text)
        assertTrue("\nSaturday: 75 degrees" in report.text, report.text)
        assertTrue("This hour: 68 degrees" in report.text && "tomorrow 12 AM 67 degrees" in report.text, report.text)
        assertTrue(asked.any { "/points/38.8403,-97.6114" in it }, asked.toString())
        assertEquals(setOf<String?>("operator-voice-assistant"), agents)
    }

    @Test
    fun `after midnight the night still under way is not tomorrow's`(): Unit = runBlocking {
        val text = assertNotNull(service("2026-09-25T01:00:00-05:00").forecast("Salina")).text
        assertTrue("Until morning: 66" in text && "Today (Friday): 79" in text && "Tonight (Friday night): 60" in text, text)
    }

    @Test
    fun `home is used when no place is named, and asking again costs nothing`(): Unit = runBlocking {
        val service = service("2026-09-24T12:00:00-05:00", home = "Salina, Kansas")
        assertNotNull(service.forecast(null))
        val calls = asked.size
        assertNotNull(service.forecast(null))
        assertEquals(calls, asked.size)
        assertNull(service("2026-09-24T12:00:00-05:00").forecast(null))
    }

    @Test
    fun `without the hourly part there is still a forecast, and without a place there is none`(): Unit = runBlocking {
        assertNotNull(service("2026-09-24T12:00:00-05:00", hourly = HttpStatusCode.InternalServerError).forecast("Salina"))
        assertNull(service("2026-09-24T12:00:00-05:00", places = "{}").forecast("Paris"))
        assertNull(service("2026-09-24T12:00:00-05:00", places = "not json").forecast("Salina"))
    }
}
