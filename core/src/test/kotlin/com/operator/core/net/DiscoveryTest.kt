package com.operator.core.net

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DiscoveryTest {
    private val nonce = "0123456789abcdef0123456789abcdef"
    private val answer = Discovery.answer("token", nonce, "192.168.1.20", 8080)

    @Test
    fun `an answer from the paired computer gives its address`() {
        assertEquals(nonce, Discovery.nonceOf(Discovery.question(nonce)))
        assertEquals("http://192.168.1.20:8080", Discovery.addressIn(answer, "token", nonce, from = "192.168.1.20"))
    }

    @Test
    fun `any other answer is refused`() {
        assertNull(Discovery.addressIn(answer, "another token", nonce, "192.168.1.20"))
        assertNull(Discovery.addressIn(answer, "token", nonce.reversed(), "192.168.1.20"), "an old answer replayed")
        assertNull(Discovery.addressIn(answer, "token", nonce, "192.168.1.66"), "passed on by something else")
        assertNull(Discovery.addressIn(answer.replace(".20", ".66"), "token", nonce, "192.168.1.66"))
        assertNull(Discovery.addressIn("OPERATOR! 1 x", "token", nonce, "x"))
        assertNull(Discovery.nonceOf("OPERATOR? 1 short"))
    }
}
