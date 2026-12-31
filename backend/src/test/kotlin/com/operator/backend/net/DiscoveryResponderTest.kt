package com.operator.backend.net

import com.operator.core.net.Discovery
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DiscoveryResponderTest {
    private val nonce = "0123456789abcdef0123456789abcdef"

    private fun exchange(port: Int, message: String): String = DatagramSocket().use { socket ->
        socket.soTimeout = 1_000
        val bytes = message.toByteArray()
        socket.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName("127.0.0.1"), port))
        val reply = DatagramPacket(ByteArray(Discovery.MAX_BYTES), Discovery.MAX_BYTES)
        socket.receive(reply)
        String(reply.data, 0, reply.length)
    }

    @Test
    fun `answers a question and keeps quiet otherwise`() {
        DiscoveryResponder("token", servicePort = 8080, listenPort = 0).use { responder ->
            assertFailsWith<SocketTimeoutException> { exchange(responder.port, "hello") }
            val answer = exchange(responder.port, Discovery.question(nonce))
            assertEquals("http://127.0.0.1:8080", Discovery.addressIn(answer, "token", nonce, "127.0.0.1"))
        }
    }
}
