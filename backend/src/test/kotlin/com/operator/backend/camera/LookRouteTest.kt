package com.operator.backend.camera

import io.ktor.http.HttpStatusCode
import io.ktor.client.request.get
import com.operator.core.config.OperatorConfig
import com.operator.backend.usage.SpendMeter
import com.operator.backend.usage.Paid
import com.operator.backend.providers.pictureRouting
import com.operator.backend.usage.UsageTracker
import com.operator.core.camera.SceneDescription
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LookRouteTest {
    private val asked = mutableListOf<String>()

    private val eyes = object : VisionProvider {
        override val configured = true
        override suspend fun describe(question: String, image: ByteArray, mimeType: String): SceneDescription {
            asked += question
            return SceneDescription("A **bakery**. An older woman is at the till.")
        }
    }

    private fun look(question: String, check: (String) -> Unit) = testApplication {
        application {
            install(ContentNegotiation) { json() }
            routing { visionRoutes(eyes, UsageTracker()) }
        }
        check(client.post("/look") { headers.append("X-Operator-Question", java.net.URLEncoder.encode(question, Charsets.UTF_8)); contentType(ContentType.Image.JPEG); setBody(byteArrayOf(1, 2)) }.bodyAsText())
    }

    @Test
    fun `without a question nothing is looked at`() = testApplication {
        application {
            install(ContentNegotiation) { json() }
            routing { visionRoutes(eyes, UsageTracker()) }
        }
        for (header in listOf(null, "", "%zz")) {
            val reply = client.post("/look?question=who") { header?.let { headers.append("X-Operator-Question", it) }; contentType(ContentType.Image.JPEG); setBody(byteArrayOf(1, 2)) }
            assertEquals(HttpStatusCode.BadRequest, reply.status, "$header")
        }
        assertEquals(emptyList(), asked)
    }

    @Test
    fun `the question arrives whole, whatever is in it`() = look("What's on the menu at “Café Zoë” & how much?") {
        assertEquals(listOf("What's on the menu at “Café Zoë” & how much?"), asked)
    }

    @Test
    fun `a picture of somebody is never sent to be identified`() = look("Who is this?") {
        assertTrue("I don't identify people." in it, it)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun `what the model said about a person does not reach the phone`() = look("what is this place") {
        assertTrue("A bakery." in it, it)
        assertFalse("woman" in it, it)
        assertEquals(listOf("what is this place"), asked)
    }

    @Test
    fun `no question about a person reaches the model, whoever sent it`() {
        listOf("is that Dave", "tell me about the man in front of me", "which actor is this").forEach { q -> look(q) { assertTrue("I don't identify people." in it, it) } }
        assertEquals(emptyList(), asked)
    }

    @Test
    fun `the phone can find out first whether anything would look`() {
        fun status(provider: VisionProvider, spend: SpendMeter = SpendMeter()): HttpStatusCode {
            lateinit var status: HttpStatusCode
            testApplication {
                application {
                    install(ContentNegotiation) { json() }
                    routing { visionRoutes(provider, UsageTracker(), spend = spend) }
                }
                status = client.get("/look").status
            }
            return status
        }
        assertEquals(HttpStatusCode.OK, status(eyes))
        assertEquals(HttpStatusCode.NotFound, status(NoVisionProvider))
        assertEquals(HttpStatusCode.TooManyRequests, status(eyes, SpendMeter(1.0).apply { add(Paid.VISION, 0.9, 0.0) }), "questions are still answered")
        assertEquals(HttpStatusCode.PaymentRequired, status(eyes, SpendMeter(1.0).apply { add(Paid.VISION, 1.0, 0.0) }))
    }

    @Test
    fun `a photograph never goes where it may be kept for training`() {
        assertEquals("deny", pictureRouting(OperatorConfig(zeroDataRetention = false)).dataCollection)
        assertEquals(true, pictureRouting(OperatorConfig(zeroDataRetention = true)).zdr)
    }
}
