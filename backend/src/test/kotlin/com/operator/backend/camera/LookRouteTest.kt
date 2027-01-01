package com.operator.backend.camera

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
        check(client.post("/look") { url.parameters.append("question", question); contentType(ContentType.Image.JPEG); setBody(byteArrayOf(1, 2)) }.bodyAsText())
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
}
