package com.operator.backend.security

import com.operator.backend.config.BackendConfig
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.request.contentLength
import io.ktor.server.request.contentType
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
 * There is no exception for this same machine. Behind a tunnel or a forwarded port every caller in
 * the world arrives from 127.0.0.1, and the Host header that would tell them apart is theirs to
 * choose. The test scripts read the token from the file instead.
 */
open class AccessPolicy(private val token: String?) {

    open fun allows(authorization: String?): Boolean {
        val presented = authorization?.takeIf { it.startsWith(SCHEME, ignoreCase = true) }?.substring(SCHEME.length)?.trim()
        return presented != null && token != null && sameSecret(presented, token)
    }

    private fun sameSecret(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    private companion object {
        const val SCHEME = "Bearer "
    }
}

private val AUTHORIZED = AttributeKey<Boolean>("operator-authorized")

/** Whether this caller passed the gate; the open paths use it to say less to strangers. */
val ApplicationCall.authorized: Boolean get() = attributes.getOrNull(AUTHORIZED) == true

/** Reachable without the token, and careful about what they tell a stranger. */
private val OPEN_PATHS = setOf("/", "/health")

fun accessGate(policy: AccessPolicy) = createApplicationPlugin("OperatorAccessGate") {
    onCall { call ->
        val allowed = policy.allows(call.request.header(HttpHeaders.Authorization))
        call.attributes.put(AUTHORIZED, allowed)
        if (!allowed && call.request.path() !in OPEN_PATHS) {
            call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "This phone is not paired with Operator. Install the app again from this computer."))
        }
    }
}

/** Words, not recordings or pictures, which have limits of their own. Nobody says a quarter of a megabyte. */
private const val MAX_JSON_BYTES = 256 * 1024L

val jsonLimit = createApplicationPlugin("OperatorJsonLimit") {
    onCall { call ->
        if (call.request.contentType().match(ContentType.Application.Json) && (call.request.contentLength() ?: 0) > MAX_JSON_BYTES) {
            call.respond(HttpStatusCode.PayloadTooLarge, mapOf("error" to "That is too long."))
        } else if (call.request.contentLength() == null && call.request.header(HttpHeaders.TransferEncoding) != null && !call.request.contentType().match(ContentType.Audio.Any) && !call.request.contentType().match(ContentType.Image.Any)) {
            // Of no stated length it could be any length, and the phone always states it.
            call.respond(HttpStatusCode.LengthRequired, mapOf("error" to "Say how long it is."))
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

    /**
     * @param buildDirectory where the app build looks. The token in use is always written there,
     *   wherever it came from: one set in `.env` used to stay there, and the app it was meant to
     *   pair was built with none.
     */
    fun resolve(
        config: BackendConfig,
        directory: File = BackendConfig.homeDirectory(),
        buildDirectory: File = BackendConfig.projectRoot() ?: directory,
    ): String {
        val home = File(directory, FILE_NAME)
        val token = config.accessToken ?: read(home)
            ?: ByteArray(BYTES).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
        setOf(home, File(buildDirectory, FILE_NAME)).filter { read(it) != token }.forEach { save(token, it) }
        return token
    }

    private fun read(file: File): String? = file.takeIf { it.isFile }?.readText()?.trim()?.takeIf { it.isNotEmpty() }

    private fun save(token: String, file: File) {
        runCatching {
            file.writeText(token + "\n")
            file.setReadable(false, false)
            file.setReadable(true, true)
        }.onSuccess { log.info("Wrote the phone's access token to {}. Build and install the app again to pair it.", file.absolutePath) }
            .onFailure { log.warn("Could not write the access token to {}; the app cannot be paired from there", file.absolutePath) }
    }
}
