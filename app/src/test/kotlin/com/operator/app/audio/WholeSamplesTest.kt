package com.operator.app.audio

import com.operator.app.backend.SpeechAudioStream
import com.operator.core.audio.AudioException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WholeSamplesTest {
    /** Hands over the audio in exactly these sizes, as a network does. */
    private class Arriving(private val bytes: ByteArray, vararg sizes: Int) : SpeechAudioStream {
        override val sampleRateHz = 24_000
        override val channels = 1
        private val sizes = ArrayDeque(sizes.toList())
        private var at = 0
        override suspend fun read(buffer: ByteArray): Int {
            val size = sizes.removeFirstOrNull() ?: return -1
            bytes.copyInto(buffer, 0, at, at + size)
            at += size
            return size
        }
        override fun close() = Unit
    }

    @Test
    fun `odd reads come out as whole samples, in order, with nothing lost`() = runTest {
        val sent = ByteArray(4_101) { it.toByte() }
        val samples = WholeSamples(Arriving(sent, 4_097, 1, 0, 3))
        val buffer = ByteArray(8_192)
        var received = ByteArray(0)
        while (true) {
            val read = samples.read(buffer)
            if (read == -1) break
            assertEquals("half a sample was handed over", 0, read % 2)
            received += buffer.copyOf(read)
        }
        assertArrayEquals(sent.copyOf(4_100), received)
    }

    @Test
    fun `a voice that stops arriving is given up on`() = runTest {
        val stalled = object : SpeechAudioStream {
            override val sampleRateHz = 24_000
            override val channels = 1
            override suspend fun read(buffer: ByteArray): Int = awaitCancellation()
            override fun close() = Unit
        }
        assertTrue(runCatching { WholeSamples(stalled).read(ByteArray(64)) }.exceptionOrNull() is AudioException)
    }
}
