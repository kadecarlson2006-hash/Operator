package com.operator.app

import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** The computer, as far as the phone can tell, on the phone itself. It gives one answer to everything and says it for [seconds]. */
class FakeComputer(private val answer: String, private val seconds: Int) : AutoCloseable {
    private val socket = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))

    /** Each request's path and body, in order. */
    val asked: MutableList<Pair<String, String>> = Collections.synchronizedList(mutableListOf())
    /** While set, no question is answered until it is counted down. */
    @Volatile var thinking: CountDownLatch? = null
    val address = "127.0.0.1:${socket.localPort}"

    init {
        thread(isDaemon = true) {
            while (!socket.isClosed) {
                val caller = try { socket.accept() } catch (e: java.io.IOException) { break }
                // The phone hangs up when it is told to stop, in the middle of a sentence.
                thread(isDaemon = true) { runCatching { caller.use(::serve) } }
            }
        }
    }

    private fun serve(caller: Socket) {
        val input = BufferedInputStream(caller.getInputStream())
        fun line(): String = buildString { while (true) { val c = input.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) append(c.toChar()) } }
        val path = line().split(' ').getOrNull(1)?.substringBefore('?') ?: return
        val headers = generateSequence { line().takeIf { it.isNotEmpty() } }.toList()
        val length = headers.firstOrNull { it.startsWith("content-length:", ignoreCase = true) }?.substringAfter(':')?.trim()?.toInt() ?: 0
        val body = ByteArray(length)
        var read = 0
        while (read < length) { val n = input.read(body, read, length - read); if (n < 0) return; read += n }
        asked += path to body.decodeToString()
        if (path == "/decide") thinking?.await(20, TimeUnit.SECONDS)
        val (type, reply) = when (path) {
            "/decide" -> "application/json" to """{"shouldSpeak":true,"category":"DIRECT_REQUEST","confidence":1.0,"relevance":1.0,"response":"$answer"}""".toByteArray()
            "/tts/synthesize" -> "audio/pcm" to ByteArray(RATE * 2 * seconds)
            "/memory/search" -> "application/json" to "[]".toByteArray()
            else -> "application/json" to "{}".toByteArray()
        }
        caller.getOutputStream().apply {
            write("HTTP/1.1 200 OK\r\nContent-Type: $type\r\nContent-Length: ${reply.size}\r\nX-Operator-Sample-Rate: $RATE\r\nX-Operator-Channels: 1\r\nConnection: close\r\n\r\n".toByteArray())
            write(reply)
            flush()
        }
    }

    override fun close() = socket.close()

    private companion object { const val RATE = 16_000 }
}
