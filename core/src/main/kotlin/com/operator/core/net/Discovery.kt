package com.operator.core.net

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * How the phone finds the computer after its address changes (ADR-057).
 *
 * The phone calls out on the home network with a random number, and the computer answers with its
 * address, signed with the pairing token. The signature is the point: the phone sends its token, and
 * everything said to it, to wherever it is told, so an answer from anything else must be worthless.
 * It covers the address as well, so a genuine answer cannot be passed on under another one.
 */
object Discovery {
    private const val ASK = "OPERATOR? 1"
    private const val ANSWER = "OPERATOR! 1"
    private val NONCE = Regex("[0-9a-f]{32}")
    const val MAX_BYTES = 256

    fun question(nonce: String): String = "$ASK $nonce"

    /** The number in a question, or null when it is not one. */
    fun nonceOf(message: String): String? =
        message.takeIf { it.startsWith("$ASK ") }?.removePrefix("$ASK ")?.takeIf(NONCE::matches)

    fun answer(token: String, nonce: String, host: String, port: Int): String =
        "$ANSWER $host $port ${sign(token, nonce, host, port)}"

    /** The address in an answer to [nonce], or null unless it came from [from] and holds the token. */
    fun addressIn(message: String, token: String, nonce: String, from: String): String? {
        val parts = message.takeIf { it.startsWith("$ANSWER ") }?.removePrefix("$ANSWER ")?.split(' ')
        if (parts?.size != 3) return null
        val (host, port, signature) = parts
        val number = port.toIntOrNull()?.takeIf { it in 1..65_535 } ?: return null
        val genuine = MessageDigest.isEqual(signature.toByteArray(), sign(token, nonce, host, number).toByteArray())
        return if (genuine && host == from) "http://$host:$number" else null
    }

    private fun sign(token: String, nonce: String, host: String, port: Int): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(token.toByteArray(), "HmacSHA256")) }
        return mac.doFinal("operator-discovery-1|$nonce|$host|$port".toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
