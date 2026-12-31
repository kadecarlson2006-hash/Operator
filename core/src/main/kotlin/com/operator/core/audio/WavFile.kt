package com.operator.core.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads the plain 16-bit WAV files a phone's own voice writes. */
object WavFile {
    /** Null for anything else. */
    fun parse(bytes: ByteArray): PcmClip? {
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun tag(at: Int) = String(bytes, at, 4, Charsets.US_ASCII)
        if (bytes.size < 12 || tag(0) != "RIFF" || tag(8) != "WAVE") return null
        var rate = 0
        var channels = 0
        var at = 12
        while (at + 8 <= bytes.size) {
            val length = data.getInt(at + 4)
            val body = at + 8
            when (tag(at)) {
                "fmt " -> {
                    if (length < 16 || body + 16 > bytes.size) return null
                    if (data.getShort(body).toInt() != 1 || data.getShort(body + 14).toInt() != 16) return null
                    channels = data.getShort(body + 2).toInt()
                    rate = data.getInt(body + 4)
                }
                "data" -> {
                    if (rate <= 0 || channels <= 0) return null
                    // Some writers leave the length unset until they finish, so trust the file's size.
                    val end = if (length <= 0 || length > bytes.size - body) bytes.size else body + length
                    return PcmClip(ShortArray((end - body) / 2) { data.getShort(body + it * 2) }, rate, channels)
                }
            }
            if (length < 0 || length > bytes.size - body) return null
            at = body + length + (length and 1)
        }
        return null
    }
}
