package com.operator.backend.memory

import com.operator.core.conversation.Turns
import com.operator.core.model.OperatorMode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MemoryVoiceTest {
    private var now = System.currentTimeMillis()
    private val store = InMemoryMemoryStore()
    private val voice = MemoryVoice(MemoryWriteEngine(store, FakeEmbeddings())) { now }

    /** The time it was saved is the clock's, so it is left out of what is compared. */
    private fun untimed(text: String?) = text?.replace(Regex(" at \\d+:\\d\\d [AP]M"), "")

    private suspend fun say(text: String, named: Boolean = true) = untimed(voice.answer(text, OperatorMode.STANDBY, named = named)?.text)
    private suspend fun kept() = store.search(DEFAULT_USER_ID, MemorySearch()).map { it.content }.sorted()
    private val code = "The garage code is 4417"
    private val lapsed = "Nothing was forgotten. If you still want it gone, ask me again."
    private val ask = "Forget the one about the garage code, saved today? Say: Operator, yes."

    @Test
    fun `the other half completes a memory, if the user says it and soon, and is said back`() = runTest {
        val whole = "Tell me the whole thing, like: remember the gate sticks when it rains."
        assertEquals(whole, say("remember my wife's birthday"))
        assertNull(say("it's May third", named = false))
        assertEquals("Stored: Your wife's birthday is May third.", say("it's May third"))
        assertEquals(whole, say("remember that my pin is")); assertEquals("Stored: Your pin is 4417.", say("4417"))
        val both = listOf("My pin is 4417", "My wife's birthday is May third")
        assertEquals(both, kept())
        // Something else was wanted, and the user hears that the other is dropped.
        for (other in listOf("text Sarah I'm running late", "what time is it in Paris", "good morning")) {
            say("remember my dentist's number"); assertNull(say(other), other)
            assertTrue(voice.takeDropped(), other); assertTrue(!voice.takeDropped(), "once")
            assertNull(say("it's 5551234"), "and it is gone")
        }
        say("remember my dentist's number"); assertEquals("Okay, I've dropped that.", say("no"))
        say("remember my dentist's number"); now += 41_000; assertNull(say("it's 5551234")); assertTrue(!voice.takeDropped())
        assertEquals(both, kept())
    }

    @Test
    fun `what was said about memory is left out, in one breath or two`() {
        fun left(vararg lines: String) = voice.withoutMemory(lines.toList())
        assertEquals(listOf("Someone: nice day"), left("Someone: Operator, remember that my pin is", "Someone: 123", "Operator: Stored.", "Someone: nice day"))
        assertEquals(listOf("Someone: nice day"), left("Someone: Operator, remember that the garage code is 4417", "Operator: Stored.", "Someone: nice day"))
        assertEquals(listOf("Someone: nice day"), left("Someone: Operator, forget the garage code", "Operator: Forget the one about the garage code?", "Someone: nice day"))
        assertEquals(listOf("Someone: nice day"), left("Someone: Operator, remember that", "Someone: my pin", "Someone: is 123", "Operator: Stored.", "Someone: nice day"), "three")
        assertEquals(listOf("Someone: nice day"), left("Someone: Operator, remember my wife's birthday", "Operator: Tell me the whole thing, like: remember the gate sticks when it rains.", "Someone: Operator, it's May third", "Operator: Stored.", "Someone: nice day"))
        val talk = listOf("Someone: forget about it, we are late", "Operator: It is ten past two.", "Someone: who wrote Moby Dick?", "Operator: Herman Melville.")
        assertEquals(talk, left(*talk.toTypedArray()), "and nothing else is")
    }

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
        assertEquals("Forget what I just stored? Say: Operator, yes.", say("Forget that."))
        assertEquals(listOf(code), kept(), "never without asking")
        val done = voice.answer("yes", OperatorMode.STANDBY)!!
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
        listOf("right now what's the temperature", "sure thing, but first what's the weather", "yeah, I think so too", "okay", "yes?", "what's the weather").forEach {
            assertEquals(ask, say("forget the garage code"))
            assertNull(say(it), it)
            assertNull(say("yes"), "after: $it")
        }
        say("forget the garage code")
        assertEquals("To do that, say: Operator, yes.", say("sure"))
        assertEquals("Okay, I'll keep it.", say("no"))
        say("forget the garage code"); now += 31_000
        assertEquals(lapsed, say("yes"))
        say("forget the garage code")
        assertEquals("Okay, I'll keep it.", say("no"))
        assertEquals(2, kept().size)
        listOf("Yes.", "yes please", "Yeah, do it.", "yeah go ahead", "okay, go ahead", "yes please do", "please do", "go for it").forEach {
            say("remember that the gate code is 9911")
            assertTrue("about the gate code, saved today?" in say("can you forget what I said about the gate code, okay?")!!)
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
        listOf("remember that the gate code is", "remember that the gate code is the", "will you remember that for me", "note that down", "remember it", "remember that the vet", "remember my wife's birthday", "make a note", "keep that in mind").forEach { assertTrue("whole thing" in say(it)!!, it) }
        listOf("remember that guy from the bar", "remember the time we got lost", "remember to call Dana", "don't let me forget to call Dana").forEach { assertNull(say(it), it) }
        assertEquals(emptyList(), kept())
        say("don't forget that Dana likes tulips"); say("forget that"); say("yes")
        say("Remember, the garage code is 4417."); say("Okay remember that my PIN is 1234")
        assertEquals(listOf("My PIN is 1234", code), kept())
    }

    @Test
    fun `it can say what it knows`() = runTest {
        assertEquals("You haven't asked me to remember anything.", say("what do you know about me?"))
        say("remember that my dentist is Dr Lee")
        assertEquals("I remember one thing, saved today. Ask me about something to hear it, or see the list in the app.", say("what do you know about me?"))
        val told = listOf("the truck is red", "Chris likes tea", "my SSN is 123 45 6789", "the password for the bank is hunter2", "my HIV test on March 3 was negative", "my credit card ends in 4242")
        told.forEach { now += 1; say("remember that $it") }
        val all = say("what do you remember")!!
        assertEquals("I remember 7 things, saved today. Ask me about something to hear it, or see the list in the app.", all)
        listOf("6789", "hunter2", "negative", "4242", "is red", "tea", "Lee").forEach { assertTrue(it !in all, all) }
    }

    @Test
    fun `forget that is about the last thing said, wherever it was answered`() = runTest {
        suspend fun at(turn: Long, text: String) = untimed(voice.answer(text, OperatorMode.STANDBY, turn = turn)?.text)
        at(1, "remember that the garage code is 4417")
        assertEquals("I've dropped this conversation. Nothing saved has changed.", at(1_002, "forget that"), "a timer was set in between")
        assertEquals(ask, at(1_003, "forget the garage code"))
        assertEquals(lapsed, at(1_005, "yes"), "never mind, and something else, in between")
        assertEquals(ask, at(1_006, "forget the garage code"))
        assertEquals("Forgotten.", at(1_007, "yes"))
        at(1_008, "remember that the garage code is 4417")
        assertEquals("Forget what I just stored? Say: Operator, yes.", at(1_010, "forget that"), "a tone is not something else to forget")
        assertEquals("Forgotten.", at(1_011, "yes"))
    }

    @Test
    fun `what came between ends only what it should`() = runTest {
        suspend fun at(turn: Long, text: String) = voice.answer(text, OperatorMode.STANDBY, turn = turn)?.text
        suspend fun completes(gap: Long): Boolean {
            val from = now * 10_000_000; at(from, "remember that my pin is"); voice.saidElse()
            return (at(from + 1 + gap, "it's ${now}").orEmpty()).startsWith("Stored: ").also { now += 300_000 }
        }
        now = 300_000
        assertTrue(completes(0)); assertTrue(completes(Turns.TONE), "a tone"); assertTrue(completes(Turns.SPOKE), "the time")
        assertTrue(!completes(Turns.NEVER_MIND), "never mind")
        say("remember that the gate sticks"); assertEquals("It's stored. To remove it, say: Operator, forget that.", say("undo"))
        assertEquals("Forget what I just stored? Say: Operator, yes.", say("forget that"))
    }

    @Test
    fun `only whole words find what to forget, and it is named in the words used`() = runTest {
        say("remember that my carpenter is Bob"); say("remember that the catalog is in the drawer"); say("remember that Dana prefers email")
        listOf("the car", "the cat").forEach { assertEquals("I don't have anything about $it.", say("forget $it")) }
        assertEquals("Forget the one about bob, saved today? Say: Operator, yes.", say("forget about Bob"))
        now += 86_400_000L
        assertEquals("Forget the one about dana's email, saved yesterday? Say: Operator, yes.", say("forget what you know about Dana's email"))
        assertEquals(3, kept().size)
    }

    @Test
    fun `a deletion that was not confirmed is said to be left`() = runTest {
        say("remember that the garage code is 4417"); say("forget the garage code")
        assertNull(say("what's the weather"))
        assertTrue(voice.takeLeft())
        assertTrue(!voice.takeLeft(), "once")
    }

    @Test
    fun `a yes to something else Operator said deletes nothing, and the user hears that it was kept`() = runTest {
        say("remember that the garage code is 4417"); say("forget the garage code")
        voice.saidElse()
        assertNull(say("yes"), "it answers what was said last")
        assertTrue(voice.takeLeft())
        assertNull(say("yes")); assertTrue(!voice.takeLeft())
        say("remember that Dana prefers email"); voice.saidElse()
        assertEquals("I've dropped this conversation. Nothing saved has changed.", say("forget that"))
        assertEquals(listOf("Dana prefers email", code), kept())
    }

    @Test
    fun `nothing stored is spoken that was not just said`() = runTest {
        say("remember that swordfish is the wifi password"); say("remember that my herpes medication is in the drawer"); say("remember that Dana is having an affair")
        listOf("forget my password", "no", "forget the drawer", "no", "forget Dana", "no", "what do you know about me").forEach { said ->
            val heard = say(said)!!.lowercase()
            listOf("swordfish", "herpes", "affair").forEach { assertTrue(it !in heard, "$said: $heard") }
        }
    }

    @Test
    fun `a plural is only what English makes one`() = runTest {
        say("remember that Dana cares about being on time"); say("remember that the spare glasses are upstairs"); say("remember that the boss hates email")
        assertEquals("I don't have anything about the car.", say("forget the car"))
        listOf("the spare glasses", "the boss").forEach { assertEquals("Forget the one about $it, saved today? Say: Operator, yes.", say("forget $it")) }
    }
}
