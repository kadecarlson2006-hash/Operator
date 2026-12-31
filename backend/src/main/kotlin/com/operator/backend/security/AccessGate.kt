package com.operator.backend.security

import com.operator.backend.config.BackendConfig
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.plugins.origin
import io.ktor.server.request.header
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.util.AttributeKey
import org.slf4j.LoggerFactory
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Who may use the backend (ADR-055).
 *
 * It listens on the home network, where any device could otherwise read every stored memory, plant
 * one that is then pasted into Operator's instructions, and spend the model and voice credit. A
 * caller must present the shared token.
 *
 * The one exception is a program on this same machine, so the test scripts need no setup. A web
 * page open in this machine's browser is also "this machine", so a request carrying an Origin, or
 * addressed to any name but localhost, does not qualify.
 */
open class AccessPolicy(private val token: String?) {

    open fun allows(remoteAddress: String, hostHeader: String?, origin: String?, authorization: String?): Boolean {
        val presented = authorization?.takeIf { it.startsWith(SCHEME, ignoreCase = true) }?.substring(SCHEME.length)?.trim()
        if (presented != null) return token != null && sameSecret(presented, token)
        return remoteAddress in LOOPBACK && origin == null && hostName(hostHeader) in LOOPBACK
    }

    private fun sameSecret(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    private fun hostName(header: String?): String? = when {
        header == null -> null
        header.startsWith("[") -> header.substringBefore(']').drop(1)
        else -> header.substringBefore(':')
    }

    private companion object {
        const val SCHEME = "Bearer "
        val LOOPBACK = setOf("127.0.0.1", "::1", "0:0:0:0:0:0:0:1", "localhost")
    }
}

private val AUTHORIZED = AttributeKey<Boolean>("operator-authorized")

/** Whether this caller passed the gate; the open paths use it to say less to strangers. */
val ApplicationCall.authorized: Boolean get() = attributes.getOrNull(AUTHORIZED) == true

/** Reachable without the token, and careful about what they tell a stranger. */
private val OPEN_PATHS = setOf("/", "/health")

fun accessGate(policy: AccessPolicy) = createApplicationPlugin("OperatorAccessGate") {
    onCall { call ->
        val allowed = policy.allows(
            remoteAddress = call.request.origin.remoteAddress,
            hostHeader = call.request.header(HttpHeaders.Host),
            origin = call.request.header(HttpHeaders.Origin),
            authorization = call.request.header(HttpHeaders.Authorization),
        )
        call.attributes.put(AUTHORIZED, allowed)
        if (!allowed && call.request.path() !in OPEN_PATHS) {
            call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "This phone is not paired with Operator. Install the app again from this computer."))
        }
    }
}

/**
 * The shared token: configured, or made once and kept beside `.env`.
 *
 * Made automatically because a secret someone has to invent and copy to two places is one that
 * gets left unset. The app build reads the same file, so installing from this computer pairs the
 * phone.
 */
object AccessToken {
    const val FILE_NAME = ".operator-token"
    private const val BYTES = 24
    private val log = LoggerFactory.getLogger("operator-backend")

    fun resolve(config: BackendConfig, directory: File = defaultDirectory()): String {
        config.accessToken?.let { return it }
        val file = File(directory, FILE_NAME)
        file.takeIf { it.isFile }?.readText()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }

        val made = ByteArray(BYTES).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
        runCatching {
            file.writeText(made + "\n")
            file.setReadable(false, false)
            file.setReadable(true, true)
        }.onSuccess { log.info("Made an access token for the phone in {}", file.absolutePath) }
            .onFailure { log.warn("Could not save an access token to {}; it will change on restart", file.absolutePath) }
        return made
    }

    /** Where `.env` was found, or else the project root, or else here. */
    private fun defaultDirectory(): File =
        BackendConfig.loadedEnvFile?.let { File(it).parentFile }
            ?: generateSequence(File(".").absoluteFile.normalize()) { it.parentFile }
                .firstOrNull { File(it, "settings.gradle.kts").isFile }
            ?: File(".").absoluteFile.normalize()
}
