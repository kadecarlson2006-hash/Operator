package com.operator.app.voice

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Locks and unlocks what is kept. Null from [open] when it is not ours or was altered. */
interface Seal {
    fun close(plain: ByteArray): ByteArray
    fun open(sealed: ByteArray): ByteArray?
}

/**
 * Where the taught voices are kept (R-60): one file in the app's no-backup directory, which is
 * neither backed up nor carried to a new phone, locked with a key that cannot leave this one.
 * So a copy of the file is of no use anywhere else, and the voices end with the app or the phone.
 */
class VoiceStore(private val file: File, private val seal: Seal) {
    /** What was kept, or null when there is nothing, or nothing that can be read. */
    fun read(): String? = runCatching { if (file.isFile) seal.open(file.readBytes())?.toString(Charsets.UTF_8) else null }.getOrNull()

    /** Keeps [text] in place of what was there. Blank removes it. False when it could not be kept. */
    fun write(text: String?): Boolean = runCatching {
        if (text.isNullOrBlank()) return@runCatching erase()
        val next = File(file.path + ".new")
        next.writeBytes(seal.close(text.toByteArray(Charsets.UTF_8)))
        if (!next.renameTo(file)) { file.delete(); check(next.renameTo(file)) }
        true
    }.getOrDefault(false)

    /** Written over before it is removed, in the same step as the forgetting. */
    private fun erase(): Boolean {
        for (f in listOf(file, File(file.path + ".new"))) {
            if (f.isFile) runCatching { f.writeBytes(ByteArray(f.length().toInt())) }
            f.delete()
        }
        return !file.exists()
    }
}

/** AES-GCM under a key made in, and never readable outside, the phone's own keystore. */
class KeystoreSeal(private val alias: String = "operator-voices") : Seal {
    private fun key(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply {
            init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    override fun close(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val iv = cipher.iv
        return byteArrayOf(iv.size.toByte()) + iv + cipher.doFinal(plain)
    }

    override fun open(sealed: ByteArray): ByteArray? = runCatching {
        val n = sealed[0].toInt()
        val cipher = Cipher.getInstance(AES_GCM).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 1, n)) }
        cipher.doFinal(sealed, 1 + n, sealed.size - 1 - n)
    }.getOrNull()

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val AES_GCM = "AES/GCM/NoPadding"
    }
}
