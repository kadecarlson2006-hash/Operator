package com.operator.backend.memory

import com.operator.core.model.OperatorMode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MemoryVoiceTest {
    private var now = 0L
    private val store = InMemoryMemoryStore()
    private val voice = MemoryVoice(MemoryWriteEngine(store, FakeEmbeddings())) { now }

    private suspend fun say(text: String) = voice.answer(text, OperatorMode.STANDBY)
    private suspend fun kept() = store.search(DEFAULT_USER_ID, MemorySearch()).map { it.content }.sorted()

    @Test
    fun `forget that forgets what was just stored, and really`() = runTest {
        say("remember that the garage code is 4417")
        val done = say("Forget that.")!!
        assertEquals("Forgotten: the garage code is 4417.", done.text)
        assertTrue(done.forgot)
        assertEquals(emptyList(), kept())
        assertTrue("Tell me what" in say("forget that")!!.text, "nothing more to forget is said, not pretended")
    }

    @Test
    fun `something found by its words is checked first`() = runTest {
        say("remember that the garage code is 4417"); say("remember that Dana prefers email")
        assertEquals("Forget that the garage code is 4417?", say("forget the garage code")!!.text)
        assertEquals(2, kept().size)
        assertEquals("Okay, I'll keep it.", say("no")!!.text)
        say("can you forget what I said about the garage code")
        assertEquals("Forgotten.", say("Yes.")!!.text)
        assertEquals(listOf("Dana prefers email"), kept())
        assertNull(say("yes"), "a yes with nothing to agree to is not about memory")
    }

    @Test
    fun `a yes that comes late or after something else deletes nothing`() = runTest {
        say("remember that the garage code is 4417")
        say("forget the garage code"); now += 31_000
        assertNull(say("yes"))
        say("forget the garage code"); say("what's the weather")
        assertNull(say("yes"))
        assertEquals(1, kept().size)
    }

    @Test
    fun `nothing is guessed at`() = runTest {
        say("remember that the garage code is 4417")
        assertEquals("I don't have anything about your gym code.", say("forget my gym code")!!.text)
        assertTrue("one thing at a time" in say("forget everything")!!.text)
        listOf("don't forget to call", "forget to call", "what did I forget", "forget it", "what do you know about Dana").forEach { assertNull(say(it), it) }
        assertEquals(1, kept().size)
    }

    @Test
    fun `a newer value takes the place of the old, and different facts about somebody do not`() = runTest {
        say("remember that the garage code is 4417")
        assertEquals("Updated. It was 4417.", say("remember the garage code is 5521")!!.text)
        say("remember that Dana is my sister"); say("remember that Dana is allergic to nuts")
        assertEquals(listOf("Dana is allergic to nuts", "Dana is my sister", "The garage code is 5521"), kept())
    }

    @Test
    fun `it can say what it knows`() = runTest {
        assertEquals("You haven't asked me to remember anything.", say("what do you know about me?")!!.text)
        say("remember that my dentist is Dr Lee")
        assertEquals("Your dentist is Dr Lee.", say("what do you know about me?")!!.text)
        listOf("the truck is red", "Chris likes tea", "the vet is on Tuesday").forEach { say("remember that $it") }
        assertTrue(say("what do you remember")!!.text.startsWith("I remember 4 things. The latest: "))
    }
}
