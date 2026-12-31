package com.operator.backend.security

import com.operator.backend.BackendDependencies
import com.operator.backend.config.BackendConfig
import com.operator.backend.db.DatabaseGateway
import com.operator.backend.db.DatabaseHealth
import com.operator.backend.memory.InMemoryMemoryStore
import com.operator.backend.operatorModule
import com.operator.backend.providers.ProviderRegistry
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccessGateTest {
    private val policy = AccessPolicy("s3cret")

    private fun allows(remote: String = "192.168.1.218", host: String? = "192.168.1.215:8080", origin: String? = null, auth: String? = null) =
        policy.allows(remote, host, origin, auth)

    @Test
    fun `the phone needs the right token`() {
        assertTrue(allows(auth = "Bearer s3cret"))
        assertFalse(allows())
        assertFalse(allows(auth = "Bearer wrong"))
        assertFalse(allows(auth = "s3cret"))
        assertFalse(AccessPolicy(null).allows("192.168.1.218", null, null, "Bearer null"))
    }

    @Test
    fun `a program on this machine needs none, a web page open on it does`() {
        assertTrue(allows("127.0.0.1", "localhost:8080"))
        assertTrue(allows("::1", "[::1]:8080"))
        assertFalse(allows("127.0.0.1", "localhost:8080", origin = "https://evil.example"), "a page posting blind")
        assertFalse(allows("127.0.0.1", "evil.example:8080"), "a name pointed at this machine")
        assertFalse(allows("127.0.0.1", "localhost:8080", auth = "Bearer wrong"), "a wrong token is wrong anywhere")
    }

    @Test
    fun `strangers are refused, and told only that it is up`() = testApplication {
        val config = BackendConfig(accessToken = "s3cret", openRouterApiKey = "sk-or-abc")
        val db = object : DatabaseGateway { override suspend fun health() = DatabaseHealth(configured = true, reachable = true) }
        application { operatorModule(BackendDependencies(config, db, ProviderRegistry(config), InMemoryMemoryStore())) }

        assertEquals(HttpStatusCode.Unauthorized, client.get("/memory").status)
        val stranger = client.get("/health").bodyAsText()
        assertTrue(stranger.contains("operator-backend"))
        assertFalse(stranger.contains("config") || stranger.contains("database"), stranger)

        assertTrue(client.get("/health") { header("Authorization", "Bearer s3cret") }.bodyAsText().contains("config"))
    }

    @Test
    fun `a token is made once and then kept`() {
        val dir = Files.createTempDirectory("token").toFile()
        val made = AccessToken.resolve(BackendConfig(), dir)
        assertEquals(48, made.length)
        assertEquals(made, AccessToken.resolve(BackendConfig(), dir))
        assertEquals("mine", AccessToken.resolve(BackendConfig(accessToken = "mine"), dir))
        dir.deleteRecursively()
    }
}
