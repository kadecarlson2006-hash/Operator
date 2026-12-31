package com.operator.app.audio

import com.operator.app.backend.SpeechAudioStream
import com.operator.core.audio.AudioException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads 16-bit speech in whole samples.
 *
 * A network read returns whatever has arrived, which can be an odd number of bytes. An audio track
 * cannot take half a sample: it refuses it, which ended the answer, and every sample after a
 * misplaced byte would be noise. The odd byte waits here for its other half.
 */
internal class WholeSamples(
    private val stream: SpeechAudioStream,
    private val stallMillis: Long = STALL_MILLIS,
) {
    private var held: Byte? = null

    /** An even number of bytes put in [buffer], or -1 at the end. Half a sample left over then is dropped. */
    suspend fun read(buffer: ByteArray): Int {
        require(buffer.size >= 2) { "no room for a sample" }
        // One byte short, so the one held back always fits in front.
        val arriving = ByteArray(buffer.size - 1)
        while (true) {
            currentCoroutineContext().ensureActive()
            // The microphone is closed while Operator speaks, so a voice that has stopped arriving
            // must not be waited for as long as an ordinary request.
            val read = withTimeoutOrNull(stallMillis) { stream.read(arriving) }
                ?: throw AudioException("The voice stopped arriving")
            if (read == -1) return -1
            var size = 0
            held?.let { buffer[size++] = it }
            arriving.copyInto(buffer, size, 0, read)
            size += read
            held = if (size % 2 == 1) buffer[--size] else null
            if (size > 0) return size
        }
    }

    private companion object { const val STALL_MILLIS = 8_000L }
}
