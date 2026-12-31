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
import io.ktor.client.request.request
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.HttpMethodRouteSelector
import io.ktor.server.routing.getAllRoutes
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccessGateTest {
    private val policy = AccessPolicy("s3cret")

    @Test
    fun `only the right token gets in`() {
        assertTrue(policy.allows("Bearer s3cret"))
        listOf(null, "", "Bearer", "Bearer ", "Bearer wrong", "s3cret", "Basic s3cret").forEach { assertFalse(policy.allows(it), "$it") }
        assertFalse(AccessPolicy(null).allows("Bearer null"))
    }

    /** Every route, through the real module. The test client connects from this machine, as a tunnel would. */
    @Test
    fun `nothing but the front door opens without the token`() = testApplication {
        lateinit var paths: List<Pair<HttpMethod, String>>
        application {
            operatorModule(deps(), policy)
            paths = routing {}.getAllRoutes().mapNotNull { route ->
                val method = (route.selector as? HttpMethodRouteSelector)?.method ?: return@mapNotNull null
                method to (route.parent.toString().replace(Regex("\\{\\w+}"), "00000000-0000-0000-0000-000000000000"))
            }
        }
        startApplication()
        assertTrue(paths.size > 20, "found only $paths")
        assertTrue(paths.any { it.second.endsWith("/decide") } && paths.any { it.second.endsWith("/transcribe") }, "$paths")
        for ((method, path) in paths.filterNot { it.second in setOf("/", "/health", "") }) {
            suspend fun status(auth: String?) = client.request(path) {
                this.method = method
                header("Host", "localhost:8080")
                auth?.let { header("Authorization", it) }
            }.status
            assertEquals(HttpStatusCode.Unauthorized, status(null), "$method $path")
            assertEquals(HttpStatusCode.Unauthorized, status("Bearer wrong"), "$method $path")
        }
        assertEquals(HttpStatusCode.OK, client.get("/paired") { header("Authorization", "Bearer s3cret") }.status)
    }

    private fun deps(): BackendDependencies {
        val config = BackendConfig(accessToken = "s3cret", openRouterApiKey = "sk-or-abc")
        val db = object : DatabaseGateway { override suspend fun health() = DatabaseHealth(configured = true, reachable = true) }
        return BackendDependencies(config, db, ProviderRegistry(config), InMemoryMemoryStore())
    }

    @Test
    fun `strangers are refused, and told only that it is up`() = testApplication {
        application { operatorModule(deps(), policy) }

        assertEquals(HttpStatusCode.Unauthorized, client.get("/memory").status)
        val stranger = client.get("/health").bodyAsText()
        assertTrue(stranger.contains("operator-backend"))
        assertFalse(stranger.contains("config") || stranger.contains("database"), stranger)

        assertTrue(client.get("/health") { header("Authorization", "Bearer s3cret") }.bodyAsText().contains("config"))
    }

    @Test
    fun `a token is made once and then kept`() {
        val dir = Files.createTempDirectory("token").toFile()
        val made = AccessToken.resolve(BackendConfig(), dir, dir)
        assertEquals(48, made.length)
        assertEquals(made, AccessToken.resolve(BackendConfig(), dir, dir))
        assertEquals("mine", AccessToken.resolve(BackendConfig(accessToken = "mine"), dir, dir))
        dir.deleteRecursively()
    }

    @Test
    fun `the token in use is always where the app build looks for it`() {
        val home = Files.createTempDirectory("home").toFile()
        val build = Files.createTempDirectory("build").toFile()
        AccessToken.resolve(BackendConfig(accessToken = "from-env"), home, build)
        assertEquals("from-env", build.resolve(".operator-token").readText().trim())
        build.resolve(".operator-token").writeText("stale")
        AccessToken.resolve(BackendConfig(accessToken = "from-env"), home, build)
        assertEquals("from-env", build.resolve(".operator-token").readText().trim())
    }
}
