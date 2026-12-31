package com.operator.backend.net

import com.operator.core.net.Discovery
import org.slf4j.LoggerFactory
import java.io.Closeable
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.concurrent.thread

/**
 * Answers a phone on the home network that has lost this computer's address (ADR-057). Listens on
 * the same port number as the server, but over UDP, and says nothing to anyone else.
 */
class DiscoveryResponder(private val token: String, private val servicePort: Int, listenPort: Int = servicePort) : Closeable {
    private val socket = DatagramSocket(listenPort)
    val port: Int get() = socket.localPort

    init {
        thread(name = "operator-discovery", isDaemon = true) { serve() }
    }

    private fun serve() {
        val buffer = ByteArray(Discovery.MAX_BYTES)
        while (!socket.isClosed) {
            try {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                if (!packet.address.isLocal()) continue
                val nonce = Discovery.nonceOf(String(packet.data, 0, packet.length, Charsets.US_ASCII)) ?: continue
                val reply = Discovery.answer(token, nonce, addressFacing(packet.address), servicePort).toByteArray(Charsets.US_ASCII)
                socket.send(DatagramPacket(reply, reply.size, packet.socketAddress))
            } catch (e: IOException) {
                if (!socket.isClosed) log.debug("Discovery: {}", e::class.simpleName)
            }
        }
    }

    private fun InetAddress.isLocal() = isSiteLocalAddress || isLoopbackAddress || isLinkLocalAddress

    /** Which of this computer's addresses that phone can reach. Connecting UDP sends nothing. */
    private fun addressFacing(peer: InetAddress): String =
        DatagramSocket().use { it.connect(peer, 9); it.localAddress.hostAddress }

    override fun close() = socket.close()

    companion object {
        private val log = LoggerFactory.getLogger("operator-backend")

        /** Null when the port is taken: the phone can still be given the address by hand. */
        fun start(token: String, port: Int): DiscoveryResponder? =
            runCatching { DiscoveryResponder(token, port) }
                .onFailure { log.warn("The phone will not be able to find this computer by itself: {}", it::class.simpleName) }
                .getOrNull()
    }
}
