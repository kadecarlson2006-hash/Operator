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

    private suspend fun say(text: String, named: Boolean = true) = voice.answer(text, OperatorMode.STANDBY, named = named)?.text
    private suspend fun kept() = store.search(DEFAULT_USER_ID, MemorySearch()).map { it.content }.sorted()
    private val code = "The garage code is 4417"
    private val ask = "Forget what I have about the garage code? Say: Operator, yes."

    @Test
    fun `without the name nothing is stored, forgotten or read out`() = runTest {
        say("remember that the garage code is 4417")
        listOf("remember that Dave owes me fifty bucks", "forget that", "forget the garage code", "what do you know about me", "forget everything").forEach {
            assertEquals(MemoryVoice.NAME_FIRST, say(it, named = false), it)
        }
        assertEquals(ask, say("forget the garage code"))
        listOf("yes", "yeah", "sure").forEach { assertNull(say(it, named = false), it) }
        assertEquals(listOf(code), kept())
        assertEquals("Forgotten.", say("yes"), "and the room saying so first does not spoil it for the user")
    }

    @Test
    fun `forget that forgets what was just stored, and only straight after`() = runTest {
        say("remember that the garage code is 4417")
        val done = voice.answer("Forget that.", OperatorMode.STANDBY)!!
        assertEquals(MemoryReply("Forgotten.", forgot = true), done)
        assertEquals(emptyList(), kept())

        val conversation = MemoryReply("I've dropped this conversation. Nothing saved has changed.", forgot = true)
        say("remember that the garage code is 4417"); say("what's the weather")
        assertEquals(conversation, voice.answer("forget that", OperatorMode.STANDBY), "something else was asked since")
        assertEquals("I had that already.", say("remember that the garage code is 4417"))
        assertEquals(conversation, voice.answer("forget that", OperatorMode.STANDBY), "repeating an old one does not put it at risk")
        say("remember that Dana prefers email"); now += 61_000
        assertEquals(conversation, voice.answer("forget that", OperatorMode.STANDBY))
        assertEquals(listOf("Dana prefers email", code), kept())
        assertTrue(voice.answer("forget everything", OperatorMode.STANDBY)!!.forgot)
        assertEquals(2, kept().size)
    }

    @Test
    fun `only a whole yes deletes`() = runTest {
        say("remember that the garage code is 4417"); say("remember that Dana prefers email")
        listOf("right now what's the temperature", "sure thing, but first what's the weather", "yeah, I think so too", "okay", "what's the weather").forEach {
            assertEquals(ask, say("forget the garage code"))
            assertNull(say(it), it)
            assertNull(say("yes"), "after: $it")
        }
        say("forget the garage code"); now += 31_000
        assertNull(say("yes"))
        say("forget the garage code")
        assertEquals("Okay, I'll keep it.", say("no"))
        assertEquals(2, kept().size)
        listOf("Yes.", "yes please", "Yeah, do it.").forEach {
            say("remember that the gate code is 9911")
            assertTrue("gate code?" in say("can you forget what I said about the gate code, okay?")!!)
            assertEquals("Forgotten.", say(it), it)
        }
        assertEquals(2, kept().size)
    }

    @Test
    fun `what a memory says is not read back`() = runTest {
        say("remember that my HIV test on March 3 was negative"); say("remember that my password is hunter2")
        listOf("forget my HIV test", "no", "remember that my password is swordfish9", "forget that", "what do you know about me").forEach { said ->
            val heard = say(said)!!
            listOf("hunter2", "swordfish9").forEach { assertTrue(it !in heard, "$said: $heard") }
            if ("know about me" !in said) assertTrue("negative" !in heard, heard)
        }
    }

    @Test
    fun `nothing is guessed at`() = runTest {
        say("remember that the garage code is 4417"); say("remember that the garage door sticks")
        assertEquals("I don't have anything about your gym code.", say("forget my gym code"))
        assertEquals("I have 2 things about the garage. Tell me more of the one to forget.", say("forget about the garage"))
        assertNull(say("yes"))
        listOf("don't forget to call", "forget to call", "what did I forget", "forget it", "what do you know about Dana").forEach { assertNull(say(it), it) }
        assertEquals(2, kept().size)
    }

    @Test
    fun `a newer value never destroys the old one by itself`() = runTest {
        say("remember that the garage code is 4417")
        assertTrue("older garage code" in say("remember the garage code is 5521")!!)
        assertEquals(listOf(code, "The garage code is 5521"), kept())
        assertEquals("Done. I'll go by the new one.", say("yes"))
        assertEquals(listOf("The garage code is 5521"), kept())
        assertEquals(2, store.search(DEFAULT_USER_ID, MemorySearch(includeInactive = true)).size, "set aside and not gone")

        listOf(
            "the wifi password is hunter2" to "the wifi password is hard to type", "Sam's birthday is May 5" to "Sam's birthday is on a Friday this year",
            "Dana is my sister" to "Dana is allergic to nuts",
        ).forEach { (first, second) ->
            say("remember that $first")
            assertTrue("older" !in say("remember that $second")!!, second)
            assertNull(say("yes"))
        }
        assertEquals(7, kept().size)
        assertTrue("older sam's birthday" in say("remember that Sam's birthday is June 6")!!)
        assertEquals("Okay, I'll keep it.", say("no"))
        assertEquals(8, kept().size)
    }

    @Test
    fun `a store that fails is never called stored, nor is one that is not allowed`() = runTest {
        val broken = MemoryVoice(MemoryWriteEngine(object : MemoryStore by store {
            override suspend fun create(userId: java.util.UUID, memory: NewMemory): Memory = error("down")
        }, FakeEmbeddings()))
        assertEquals("Sorry, I couldn't do that. My memory isn't answering.", broken.answer("remember that the gate sticks", OperatorMode.STANDBY)!!.text)
        assertEquals("I can't store that in this mode.", voice.answer("remember that the gate sticks", OperatorMode.OFF)!!.text)
        assertEquals(emptyList(), kept())
    }

    @Test
    fun `work stays at work`() = runTest {
        voice.answer("remember that the press line runs Tuesdays", OperatorMode.WORK)
        assertEquals("You haven't asked me to remember anything.", say("what do you know about me"))
        assertEquals("I don't have anything about the press line.", say("forget the press line"))
    }

    @Test
    fun `half a command stores nothing and says so`() = runTest {
        listOf("will you remember that for me", "note that down", "remember it", "remember that the vet").forEach { assertTrue("whole thing" in say(it)!!, it) }
        listOf("remember that guy from the bar", "remember the time we got lost", "remember to call Dana", "don't let me forget to call Dana").forEach { assertNull(say(it), it) }
        assertEquals(emptyList(), kept())
        say("Remember, the garage code is 4417."); say("Okay remember that my PIN is 1234")
        assertEquals(listOf("My PIN is 1234", code), kept())
    }

    @Test
    fun `it can say what it knows`() = runTest {
        assertEquals("You haven't asked me to remember anything.", say("what do you know about me?"))
        say("remember that my dentist is Dr Lee")
        assertEquals("Your dentist is Dr Lee.", say("what do you know about me?"))
        listOf("the truck is red", "Chris likes tea", "my door code is 88").forEach { now += 1; say("remember that $it") }
        val all = say("what do you remember")!!
        assertTrue(all.startsWith("I remember 4 things. The latest: ") && "88" !in all, all)
    }
}
