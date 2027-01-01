package com.operator.backend

import com.operator.backend.config.BackendConfig
import com.operator.backend.net.DiscoveryResponder
import com.operator.backend.security.AccessPolicy
import com.operator.backend.security.AccessToken
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import org.slf4j.LoggerFactory
import kotlin.system.exitProcess

fun main() {
    val log = LoggerFactory.getLogger("operator-backend")
    val config = BackendConfig.fromEnvironment()
    log.info("OPERATOR backend {} starting on {}:{} (prompt {})", BACKEND_VERSION, config.host, config.port, config.promptVersion)
    // Say where configuration came from. Silence here is what made a missing .env look like a
    // missing key: every provider reported "not configured" and nothing explained why.
    BackendConfig.loadedEnvFile
        ?.let { log.info("Loaded .env from {}", it) }
        ?: log.warn("No .env found (searched the working directory and its parents); using real environment variables only")
    log.info("Config: {}", config.redacted())
    if (config.operator.zeroDataRetention && config.transcriptionConfigured) {
        log.warn("Zero data retention covers text, embeddings and images. It is NOT confirmed for the audio sent for transcription: check that provider's own account setting.")
    }
    val accessToken = AccessToken.resolve(config)
    val deps = BackendDependencies.fromConfig(config)
    // Refuse rather than run: every answer would sound wrong, and nothing would say why.
    deps.missingPrompts().takeIf { it.isNotEmpty() }?.let { missing ->
        log.error("Instructions not found: {}. Check OPERATOR_PROMPT_VERSION in .env.", missing.joinToString())
        deps.close()
        exitProcess(1)
    }
    val discovery = DiscoveryResponder.start(accessToken, config.port)
    Runtime.getRuntime().addShutdownHook(Thread { discovery?.close(); deps.close() })
    embeddedServer(Netty, port = config.port, host = config.host) { operatorModule(deps, AccessPolicy(accessToken)) }.start(wait = true)
}
