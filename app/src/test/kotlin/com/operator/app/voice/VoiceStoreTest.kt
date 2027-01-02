package com.operator.app.voice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VoiceStoreTest {
    @get:Rule val folder = TemporaryFolder()

    /** Stands for the phone's keystore, which a test on a PC has not got. Not a cipher. */
    private class Flip(private val works: Boolean = true) : Seal {
        override fun close(plain: ByteArray) = if (works) byteArrayOf(7) + plain.map { (it.toInt() xor 0x5A).toByte() } else error("no keystore")
        override fun open(sealed: ByteArray) = sealed.takeIf { works && it.firstOrNull() == 7.toByte() }?.drop(1)?.map { (it.toInt() xor 0x5A).toByte() }?.toByteArray()
    }

    private val file by lazy { File(folder.root, "voices") }
    private val text = "voices 1\tmodel\nRGFuYQ==\tAAAAAA=="

    @Test
    fun `what is kept comes back, and is not on the disk as it was given`() {
        val store = VoiceStore(file, Flip())
        assertNull(store.read())
        assertTrue(store.write(text))
        assertEquals(text, store.read())
        assertFalse("the file is what the seal made of it", String(file.readBytes(), Charsets.ISO_8859_1).contains("RGFuYQ"))
        assertFalse(File(file.path + ".new").exists())
    }

    @Test
    fun `forgetting everything writes over the file and removes it`() {
        val store = VoiceStore(file, Flip())
        store.write(text)
        val shadow = File(folder.root, "copy").apply { writeBytes(file.readBytes()) }
        assertTrue(store.write(""))
        assertFalse(file.exists())
        assertNull(store.read())
        assertTrue(shadow.length() > 0)
    }

    @Test
    fun `a file that is not ours, or a phone with no keystore, gives nothing and does not fail`() {
        file.writeBytes(byteArrayOf(1, 2, 3))
        assertNull(VoiceStore(file, Flip()).read())
        val broken = VoiceStore(file, Flip(works = false))
        assertNull(broken.read())
        assertFalse(broken.write(text))
        assertArrayEquals("what was there is left as it was", byteArrayOf(1, 2, 3), file.readBytes())
    }
}
