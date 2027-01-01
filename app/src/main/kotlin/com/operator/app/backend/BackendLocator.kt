package com.operator.app.backend

import com.operator.core.net.Discovery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URI
import java.security.SecureRandom

enum class Reach { UNKNOWN, LOOKING, CONNECTED, NOT_PAIRED, NOT_FOUND }

data class Connection(val address: String?, val reach: Reach = Reach.UNKNOWN, /** What the user typed, which need not be the one in use. */ val typed: String? = null, /** The typed address needs Tailscale, and it is off on this phone. */ val tunnelOff: Boolean = false)

/**
 * Knows where the Operator computer is, and finds it again when it has moved (ADR-057).
 *
 * A home router hands the computer a new address every so often. The address used to be built into
 * the app, so each move meant a rebuild, and looked like a broken assistant until then.
 */
class BackendLocator(
    private val builtIn: String?,
    private val load: () -> String?,
    private val save: (String?) -> Unit,
    private val probe: suspend (String) -> Reach,
    /** Calls out on the home network. Given a port worth trying as well as the usual one. */
    private val discover: suspend (Int?) -> String?,
    /** What the user typed is kept apart and tried first: away from home it is the only one that can work, and one missed answer must not lose it. */
    private val loadTyped: () -> String? = { null },
    private val saveTyped: (String?) -> Unit = {},
    /** Whether this phone is on a private tunnel now (ADR-070). */
    private val tunnelUp: () -> Boolean = { true },
) {
    private val _state = MutableStateFlow(Connection(loadTyped() ?: load() ?: builtIn?.takeIf { it.isNotBlank() }, typed = loadTyped()))
    val state: StateFlow<Connection> = _state.asStateFlow()
    val address: String? get() = _state.value.address

    private val looking = Mutex()

    /**
     * Checks the known addresses, then asks the network. While already looking it returns at once,
     * unless [afterChange]: what is being looked for has just been changed.
     */
    suspend fun locate(afterChange: Boolean = false) {
        if (afterChange) looking.lock() else if (!looking.tryLock()) return
        try {
            _state.update { it.copy(reach = Reach.LOOKING, tunnelOff = false) }
            var unpaired: String? = null
            for (candidate in listOfNotNull(loadTyped(), address, load(), builtIn?.takeIf { it.isNotBlank() }).distinct()) {
                when (probe(candidate)) {
                    Reach.CONNECTED -> return found(candidate)
                    Reach.NOT_PAIRED -> unpaired = unpaired ?: candidate
                    else -> Unit
                }
            }
            val port = address?.let { runCatching { URI(it).port }.getOrNull() }?.takeIf { it > 0 }
            discover(port)?.let { if (probe(it) == Reach.CONNECTED) return found(it) }
            _state.update { if (unpaired != null) Connection(unpaired, Reach.NOT_PAIRED, loadTyped()) else it.copy(reach = Reach.NOT_FOUND, tunnelOff = tunnelMissing()) }
        } finally {
            // Cancelled part way through: nothing was learned.
            _state.update { if (it.reach == Reach.LOOKING) it.copy(reach = Reach.UNKNOWN) else it }
            looking.unlock()
        }
    }

    /** The typed address needs a tunnel, and this phone is on none. */
    fun tunnelMissing(): Boolean = loadTyped()?.let(::isTunnel) == true && !tunnelUp()

    /** A question was answered. One missed try does not mean it is gone. */
    fun reached() = _state.update { if (it.reach == Reach.NOT_FOUND) it.copy(reach = Reach.CONNECTED, tunnelOff = false) else it }

    private fun found(at: String) {
        if (at != load() && at != loadTyped()) save(at)
        _state.value = Connection(at, Reach.CONNECTED, loadTyped())
    }

    /** What the user typed. An empty box goes back to the address the app was built with. */
    fun use(typed: String): Boolean {
        val said = if (typed.isBlank()) null else normalize(typed) ?: return false
        saveTyped(said)
        if (said == null) save(null)
        val next = said ?: builtIn?.takeIf { it.isNotBlank() }
        _state.value = Connection(next, typed = said)
        return true
    }

    companion object {
        private const val USUAL_PORT = 8080

        /** "192.168.1.20" is how people write it. Null when it is not an address at all. */
        fun normalize(typed: String): String? {
            val text = typed.trim()
            val uri = runCatching { URI(if ("://" in text) text else "http://$text") }.getOrNull() ?: return null
            // Tailscale's own names answer over HTTPS only, and nobody types that.
            val host = uri.host?.lowercase()?.trimEnd('.')
            if (host?.endsWith(TAILSCALE) == true) return "https://$host"
            // "https//desk": a colon was missed.
            if (host == "http" || host == "https") return null
            if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) return null
            val port = if (uri.port > 0) uri.port else if (uri.scheme == "http") USUAL_PORT else return "https://${uri.host}"
            return "${uri.scheme}://${uri.host}:$port"
        }

        /** A Tailscale name, or one of its addresses (100.64.0.0/10), which only work while it is on. */
        fun isTunnel(address: String): Boolean {
            val host = runCatching { URI(address).host }.getOrNull()?.lowercase() ?: return false
            val parts = host.split('.').map { it.toIntOrNull() }
            return host.endsWith(TAILSCALE) || parts.size == 4 && parts[0] == 100 && parts[1] in 64..127
        }

        private const val TAILSCALE = ".ts.net"

        /** Asks every home network this phone is on, and believes only a signed answer. */
        suspend fun askNetwork(token: String, extraPort: Int?): String? = withContext(Dispatchers.IO) {
            if (token.isBlank()) return@withContext null
            val nonce = ByteArray(16).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
            val question = Discovery.question(nonce).toByteArray(Charsets.US_ASCII)
            try {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    socket.soTimeout = WAIT_MILLIS
                    repeat(TRIES) {
                        for (to in broadcastAddresses()) for (port in setOf(USUAL_PORT, extraPort ?: USUAL_PORT)) {
                            // One network refusing must not stop the others being asked.
                            runCatching { socket.send(DatagramPacket(question, question.size, to, port)) }
                        }
                        val deadline = System.nanoTime() + WAIT_MILLIS * 1_000_000L
                        while (System.nanoTime() < deadline) {
                            val packet = DatagramPacket(ByteArray(Discovery.MAX_BYTES), Discovery.MAX_BYTES)
                            try {
                                socket.receive(packet)
                            } catch (_: SocketTimeoutException) {
                                break
                            }
                            val said = String(packet.data, 0, packet.length, Charsets.US_ASCII)
                            Discovery.addressIn(said, token, nonce, packet.address.hostAddress.orEmpty())?.let { return@withContext it }
                        }
                    }
                }
                null
            } catch (_: IOException) {
                null
            }
        }

        private fun broadcastAddresses(): List<InetAddress> =
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
                .flatMap { it.interfaceAddresses }
                .mapNotNull { it.broadcast }

        private const val TRIES = 3
        private const val WAIT_MILLIS = 500
    }
}
