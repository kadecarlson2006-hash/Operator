package com.operator.backend.weather

import io.ktor.client.engine.ProxyBuilder
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.http
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable

/** The real service. It costs nothing, but it is somebody else's, so it runs only when asked: OPERATOR_LIVE_WEATHER=1. */
@EnabledIfEnvironmentVariable(named = "OPERATOR_LIVE_WEATHER", matches = "1")
class LiveWeatherTest {
    @Test
    fun `the real service still answers in the shape that is read`() = runBlocking {
        val proxy = System.getenv("HTTPS_PROXY")?.takeIf { it.isNotBlank() }
        val engine = CIO.create { if (proxy != null) this.proxy = ProxyBuilder.http(proxy) }
        WeatherService(home = Places.town("Salina, Kansas"), engine = engine).use { weather ->
            listOf("Salina, Kansas", "Denver, Colorado", "Honolulu, Hawaii", "Anchorage, Alaska", "Miami, Florida").forEach { name ->
                val town = assertNotNull(Places.town(name), name)
                var report: WeatherReport? = null
                val cold = measureTimeMillis { report = weather.forecast(town) }
                val warm = measureTimeMillis { weather.forecast(town) }
                val text = assertNotNull(report, name).text
                println("LIVE $name: $cold ms, then $warm ms\n$text\n")
                listOf("degrees", "This hour: ", "Hour by hour: ").forEach { assertTrue(it in text, "$name has no \"$it\":\n$text") }
                assertTrue("could not be checked" !in text, text)
            }
        }
    }
}
