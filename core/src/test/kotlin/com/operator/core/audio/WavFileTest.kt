package com.operator.core.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WavFileTest {
    private fun wav(dataLength: Int = 4, format: Short = 1): ByteArray = ByteBuffer.allocate(58).order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray()).putInt(50).put("WAVE".toByteArray())
        .put("LIST".toByteArray()).putInt(2).putShort(0)
        .put("fmt ".toByteArray()).putInt(16).putShort(format).putShort(1).putInt(24_000).putInt(48_000).putShort(2).putShort(16)
        .put("data".toByteArray()).putInt(dataLength).putShort(7).putShort(-7).array()

    @Test
    fun `reads the sound and skips what it does not know`() {
        val clip = WavFile.parse(wav())!!
        assertEquals(24_000, clip.sampleRateHz)
        assertContentEquals(shortArrayOf(7, -7), clip.samples)
        assertContentEquals(shortArrayOf(7, -7), WavFile.parse(wav(dataLength = -1))!!.samples)
    }

    @Test
    fun `refuses anything else`() {
        assertNull(WavFile.parse(wav(format = 3)))
        assertNull(WavFile.parse(ByteArray(5)))
        assertNull(WavFile.parse(wav().copyOf(40)))
    }
}
