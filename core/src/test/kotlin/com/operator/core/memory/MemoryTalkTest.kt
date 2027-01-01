package com.operator.core.memory

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MemoryTalkTest {
    private val birthday = "remember my wife's birthday"

    @Test
    fun `the missing half completes a memory`() = listOf(
        Triple(birthday, "it's May third", "$birthday is May third"),
        Triple(birthday, "May third.", "$birthday is May third"),
        Triple(birthday, "my wife's birthday is May third", "remember that my wife's birthday is May third"),
        Triple("remember that my pin is.", "4417", "remember that my pin is 4417"),
        Triple("remember that my pin is", "it's 4417", "remember that my pin is 4417"),
        Triple("remember that my pin", "is 4417", "remember that my pin is 4417"),
        Triple("remember that my keys", "are in the truck", "remember that my keys are in the truck"),
    ).forEach { (begun, rest, whole) -> assertEquals(whole, MemoryTalk.completed(begun, rest), rest) }

    @Test
    fun `anything else the user says is not taken for it`() {
        for (rest in listOf(
            "text Sarah I'm running late", "I'll tell you later", "hold on", "I changed my mind", "not now", "good morning", "the Chiefs won last night",
            "what time is it", "never mind", "yes", "no", "is it raining?", "set a timer for ten minutes", "call Dana", "make a note",
        )) for (begun in listOf(birthday, "remember that my pin is")) assertNull(MemoryTalk.completed(begun, rest), "$begun / $rest")
        for (rest in listOf("the gate sticks", "4417")) assertNull(MemoryTalk.completed("remember this for me", rest), rest)
        assertNull(MemoryTalk.completed("remember that the vet", "4417"))
    }
}
