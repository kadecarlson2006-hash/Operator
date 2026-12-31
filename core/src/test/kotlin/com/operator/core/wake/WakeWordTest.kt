package com.operator.core.wake

import com.operator.core.decision.DecisionTrigger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WakeWordTest {

    @Test
    fun `plainly addressed`() {
        assertTrue(WakeWord.isAddressed("Operator, what are all the colors in the rainbow"))
        assertTrue(WakeWord.isAddressed("operator what time is it"))
        assertTrue(WakeWord.isAddressed("Hey Operator, remind me later"))
        assertTrue(WakeWord.isAddressed("OK operator - who plays John Dutton"))
    }

    @Test
    fun `works on a transcript line with its speaker prefix`() {
        // The rolling window stores "Someone: ...", so the prefix must not hide the name.
        assertTrue(WakeWord.isAddressed("Someone: operator, what time is it"))
        assertTrue(WakeWord.isAddressed("Kade: Operator what is the capital of France"))
    }

    @Test
    fun `the name late in a sentence is being talked about, not talked to`() {
        assertFalse(WakeWord.isAddressed("the switchboard operator called this morning"))
        assertFalse(WakeWord.isAddressed("I used to work as a crane operator for years"))
    }

    @Test
    fun `transcription near-misses still count`() {
        // Whisper mangles a four-syllable word regularly. Being ignored when you used its name is
        // a worse failure than answering once when you did not.
        assertTrue(WakeWord.isAddressed("operater what time is it"))
        assertTrue(WakeWord.isAddressed("opperator, what time is it"))
        assertTrue(WakeWord.isAddressed("operatr what time is it"))
    }

    @Test
    fun `ordinary words about machinery are not the name`() {
        assertFalse(WakeWord.isAddressed("operate the lever slowly"))
        assertFalse(WakeWord.isAddressed("operation went fine thanks"))
        assertFalse(WakeWord.isAddressed("opera tonight was wonderful"))
    }

    @Test
    fun `nothing and nonsense are not an address`() {
        assertFalse(WakeWord.isAddressed(""))
        assertFalse(WakeWord.isAddressed("   "))
        assertFalse(WakeWord.isAddressed("Someone: "))
    }

    @Test
    fun `the address is stripped so the request stands alone`() {
        assertEquals("what time is it", WakeWord.stripAddress("Operator, what time is it"))
        assertEquals("what time is it", WakeWord.stripAddress("Someone: operator what time is it"))
        assertEquals("remind me later", WakeWord.stripAddress("operator - remind me later"))
    }

    @Test
    fun `stripping leaves a line that was never addressed alone`() {
        val line = "the switchboard operator called"
        assertEquals(line, WakeWord.stripAddress(line))
    }

    @Test
    fun `stripping a bare name leaves the name rather than nothing`() {
        // "Operator." on its own is someone getting its attention. Returning an empty string
        // would give the decision stage nothing to judge.
        assertEquals("Operator.", WakeWord.stripAddress("Operator."))
    }

    @Test
    fun `an addressed line becomes a direct address`() {
        assertEquals(DecisionTrigger.DIRECT_ADDRESS, WakeWord.triggerFor("Operator, what time is it"))
        assertEquals(DecisionTrigger.AMBIENT, WakeWord.triggerFor("the deadline is Thursday"))
    }

    @Test
    fun `the fallback trigger is preserved when not addressed`() {
        assertEquals(
            DecisionTrigger.COMMENT_NOW,
            WakeWord.triggerFor("the deadline is Thursday", fallback = DecisionTrigger.COMMENT_NOW),
        )
    }

    @Test
    fun `a different name can be configured`() {
        assertTrue(WakeWord.isAddressed("Jarvis, what time is it", name = "jarvis"))
        assertFalse(WakeWord.isAddressed("Operator, what time is it", name = "jarvis"))
    }

    @Test
    fun `a greeting before the name is stripped with it`() {
        // "Hey Operator, what's the weather" used to reach web search whole, greeting included.
        assertEquals("what's the weather in Salina", WakeWord.stripAddress("Hey Operator, what's the weather in Salina"))
        assertEquals("what time is it", WakeWord.stripAddress("Someone: OK so, operator, what time is it"))
        assertEquals("who won", WakeWord.stripAddress("Um, hey Operator. Who won").replaceFirstChar { it.lowercase() })
    }

    @Test
    fun `an operator is not Operator`() {
        assertFalse(WakeWord.isAddressed("the operator called back"))
        assertFalse(WakeWord.isAddressed("an operator told me that"))
        assertFalse(WakeWord.isAddressed("operators are standing by"))
        assertFalse(WakeWord.isAddressed("are you the operator?"))
    }

    @Test
    fun `the name can open a later sentence in the same breath`() {
        val line = "That's wild. Hey Operator, what time is it?"
        assertTrue(WakeWord.isAddressed(line))
        assertEquals("what time is it?", WakeWord.stripAddress(line))
    }

    @Test
    fun `the name can close the question`() {
        assertTrue(WakeWord.isAddressed("What time is it, Operator?"))
        assertEquals("What time is it?", WakeWord.stripAddress("What time is it, Operator?"))
    }

    @Test
    fun `a colon inside the request does not hide the address`() {
        assertEquals("remind me: call the vet", WakeWord.stripAddress("Operator, remind me: call the vet"))
        assertEquals("what time is it", WakeWord.stripAddress("Operator: what time is it"))
    }

    @Test
    fun `a bare name is recognised as getting attention`() {
        assertTrue(WakeWord.isBareAddress("Hey Operator."))
        assertTrue(WakeWord.isBareAddress("Operator?"))
        assertFalse(WakeWord.isBareAddress("Operator, what time is it"))
        assertFalse(WakeWord.isBareAddress("hey there"))
    }

    @Test
    fun `every greeting in the review counts, and thanks or talk about operators does not`() {
        listOf("Hey there Operator, what time is it", "Excuse me Operator, what time is it", "So, hey Operator, what time is it",
            "Hey, hey Operator, what time is it", "What's the weather, Operator?").forEach { assertTrue(WakeWord.isAddressed(it), it) }
        listOf("The operator said hello", "An operator will call you back", "Operators are standing by",
            "Phone operator jobs are disappearing", "Thanks Operator", "Thanks, Operator.").forEach { assertFalse(WakeWord.isAddressed(it), it) }
    }

    @Test
    fun `remarks about an operator, repeated names, and a name with nothing after it`() {
        assertFalse(WakeWord.isAddressed("Operator error caused the crash"))
        assertFalse(WakeWord.isAddressed("I called them. Operator said to hold."))
        assertEquals("what time is it", WakeWord.stripAddress("Hey Operator Operator, what time is it"))
        assertEquals("what's the weather?", WakeWord.stripAddress("Hey Operator, what's the weather? Hey Operator."))
        assertTrue(WakeWord.isBareAddress("That's wild. Hey Operator."))
    }

    @Test
    fun `thanks then a question is a question, and talk about Operator is not`() {
        assertEquals("what about tomorrow?", WakeWord.stripAddress("Thanks Operator, what about tomorrow?"))
        assertTrue(WakeWord.isAddressed("Thanks Operator, what about tomorrow?"))
        assertFalse(WakeWord.isAddressed("Thanks, Operator."))
        assertFalse(WakeWord.isAddressed("There operator goes again"))
        assertTrue(WakeWord.isAddressed("Hey there Operator, what time is it"))
    }
}
