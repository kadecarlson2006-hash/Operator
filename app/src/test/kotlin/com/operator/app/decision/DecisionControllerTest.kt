package com.operator.app.decision

import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.delay
import com.operator.app.tools.LocalTools
import com.operator.app.audio.SilentCues
import com.operator.app.audio.Cues
import com.operator.app.backend.AskResponse
import com.operator.app.backend.BackendException
import com.operator.app.backend.DecideResponse
import com.operator.app.backend.OperatorBackend
import com.operator.app.backend.TranscribeResponse
import com.operator.app.tools.PhoneAnswer
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel
import com.operator.core.transcription.RollingTranscript
import com.operator.core.transcription.Speaker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DecisionControllerTest {

    private class FakeBackend(
        private val decision: DecideResponse = silent,
        private val failure: Exception? = null,
        override val configured: Boolean = true,
    ) : OperatorBackend {
        var calls = 0
        var lastTranscript: List<String> = emptyList()
        var lastRecentComments: List<String> = emptyList()
        var lastMuted: Boolean? = null
        var lastTrigger: String? = null

        override suspend fun ask(prompt: String, tier: String?, sessionId: String?, mode: String?, wit: String?, transcript: List<String>): AskResponse =
            throw UnsupportedOperationException("this fake only decides")

        override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse =
            throw UnsupportedOperationException("this fake only decides")

        override suspend fun decide(
            trigger: String,
            transcript: List<String>,
            mode: String?,
            wit: String?,
            recentComments: List<String>,
            muted: Boolean,
            sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?
        ): DecideResponse {
            calls++
            lastTrigger = trigger
            lastTranscript = transcript
            lastRecentComments = recentComments
            lastMuted = muted
            failure?.let { throw it }
            return decision
        }
    }

    private fun controller(
        backend: FakeBackend,
        transcript: RollingTranscript = RollingTranscript(),
        scope: kotlinx.coroutines.CoroutineScope,
        speak: (String) -> Boolean = { true },
        muted: Boolean = false,
    ) = DecisionController(
        backend = backend,
        transcript = transcript,
        scope = scope,
        speak = speak,
        stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, muted) },
    )

    @Test
    fun `a decision to speak is spoken and joins the transcript`() = runTest {
        val backend = FakeBackend(speaks)
        val window = RollingTranscript()
        val spoken = mutableListOf<String>()
        val c = controller(backend, window, this, speak = { spoken += it; true })

        c.request("COMMENT_NOW")
        advanceUntilIdle()

        assertEquals(listOf("The deadline moved to Thursday."), spoken)
        assertEquals(listOf("The deadline moved to Thursday."), window.entries().map { it.text })
        assertEquals(Speaker.OPERATOR, window.entries().single().speaker)
        assertEquals(1, c.state.value.spokenCount)
        assertTrue(c.state.value.shouldSpeak)
    }

    @Test
    fun `silence is displayed, not treated as a failure`() = runTest {
        val backend = FakeBackend(silent)
        val spoken = mutableListOf<String>()
        val window = RollingTranscript()
        val c = controller(backend, window, this, speak = { spoken += it; true })

        c.request("AMBIENT")
        advanceUntilIdle()

        assertTrue(spoken.isEmpty())
        assertTrue("silence is not a turn in the conversation", window.entries().isEmpty())
        assertFalse(c.state.value.shouldSpeak)
        assertEquals("NOTHING_WORTH_SAYING", c.state.value.reasonCode)
        assertEquals(0, c.state.value.spokenCount)
        assertEquals(1, c.state.value.decisions)
        assertNull(c.state.value.error)
    }

    @Test
    fun `a decision to speak that speech refuses is not recorded as spoken`() = runTest {
        val window = RollingTranscript()
        val c = controller(FakeBackend(speaks), window, this, speak = { false })

        c.request("COMMENT_NOW")
        advanceUntilIdle()

        assertEquals(0, c.state.value.spokenCount)
        assertNull(c.state.value.spoken)
        assertTrue("nothing was said, so nothing is remembered as said", window.entries().isEmpty())
        assertTrue(c.state.value.error!!.contains("speech was refused"))
    }

    @Test
    fun `a line in a voice the phone knows is sent as Someone's`() = runTest {
        val window = RollingTranscript()
        window.add("are we still on for Thursday", Speaker.UNKNOWN, voice = "You")
        assertFalse("a voice does not make a line named", window.entries().single().named)
        val backend = FakeBackend(silent)

        controller(backend, window, this).request("AMBIENT")
        advanceUntilIdle()

        assertEquals(listOf("Someone: are we still on for Thursday"), backend.lastTranscript)
    }

    @Test
    fun `the window and Operator's own lines are both sent`() = runTest {
        val window = RollingTranscript()
        window.add("are we still on for Thursday", Speaker.UNKNOWN)
        window.add("The deadline moved to Thursday.", Speaker.OPERATOR)
        val backend = FakeBackend(silent)

        controller(backend, window, this).request("AMBIENT")
        advanceUntilIdle()

        assertEquals(2, backend.lastTranscript.size)
        assertTrue(backend.lastTranscript.first().startsWith("Someone: "))
        assertEquals(
            "only Operator's own lines are what it must not repeat",
            listOf("The deadline moved to Thursday."),
            backend.lastRecentComments,
        )
    }

    @Test
    fun `mute is reported to the backend rather than assumed`() = runTest {
        val backend = FakeBackend(silent)
        controller(backend, RollingTranscript(), this, muted = true).request("COMMENT_NOW")
        advanceUntilIdle()
        assertEquals(true, backend.lastMuted)
    }

    @Test
    fun `the trigger is passed through`() = runTest {
        val backend = FakeBackend(silent)
        val c = controller(backend, RollingTranscript(), this)
        c.request("AMBIENT")
        advanceUntilIdle()
        assertEquals("AMBIENT", backend.lastTrigger)
    }

    @Test
    fun `only one decision runs at a time`() = runTest {
        val backend = FakeBackend(silent)
        val c = controller(backend, RollingTranscript(), this)
        assertTrue(c.request("COMMENT_NOW"))
        assertFalse("a second request while one is in flight is refused", c.request("COMMENT_NOW"))
        advanceUntilIdle()
        assertEquals(1, backend.calls)
    }

    @Test
    fun `an unconfigured backend fails fast without calling anything`() = runTest {
        val backend = FakeBackend(silent, configured = false)
        val c = controller(backend, RollingTranscript(), this)
        assertFalse(c.request("COMMENT_NOW"))
        advanceUntilIdle()
        assertEquals(0, backend.calls)
        assertTrue(c.state.value.error!!.contains("OPERATOR_BACKEND_URL"))
    }

    @Test
    fun `a backend failure is reported and nothing is spoken`() = runTest {
        val spoken = mutableListOf<String>()
        val c = controller(FakeBackend(speaks, failure = BackendException("no route to host")), RollingTranscript(), this, speak = { spoken += it; true })

        c.request("COMMENT_NOW")
        advanceUntilIdle()

        assertEquals("no route to host", c.state.value.error)
        assertTrue(spoken.isEmpty())
        assertFalse(c.state.value.inFlight)
    }

    @Test
    fun `clear resets everything`() = runTest {
        val c = controller(FakeBackend(speaks), RollingTranscript(), this)
        c.request("COMMENT_NOW")
        advanceUntilIdle()
        assertEquals(1, c.state.value.decisions)

        c.clear()
        assertEquals(0, c.state.value.decisions)
        assertNull(c.state.value.reasonCode)
    }

    @Test
    fun `carries whether the answer was searched, and where the time went`() = runTest {
        val searched = speaks.copy(searched = true, retrievalMillis = 0, modelMillis = 5_100, latencyMillis = 5_120)
        val c = controller(FakeBackend(searched), RollingTranscript(), this)
        c.request("DIRECT_ADDRESS")
        advanceUntilIdle()

        // Without these the panel cannot tell a current answer from a remembered one, which is the
        // whole difference between a right answer and a confident wrong one.
        assertTrue("search should be reported", c.state.value.searched)
        assertEquals("retrieval is skipped when searching", 0L, c.state.value.retrievalMillis)
        assertEquals("model time should be reported", 5_100L, c.state.value.modelMillis)
    }

    @Test
    fun `an unsearched answer is not reported as searched`() = runTest {
        val c = controller(FakeBackend(speaks), RollingTranscript(), this)
        c.request("DIRECT_ADDRESS")
        advanceUntilIdle()

        assertFalse("nothing searched here", c.state.value.searched)
    }

    private companion object {
        val speaks = DecideResponse(
            shouldSpeak = true, category = "USEFUL_CONTEXT", reasonCode = "USEFUL_CONTEXT",
            response = "The deadline moved to Thursday.", confidence = 0.9f, relevance = 0.9f,
            modelCalled = true, model = "v/decide", latencyMillis = 40,
        )
        val silent = DecideResponse(
            shouldSpeak = false, category = "NO_RESPONSE", reasonCode = "NOTHING_WORTH_SAYING",
            modelCalled = true, model = "v/decide", latencyMillis = 30,
        )
    }

    // --- Direct questions ---

    /** Answers each question by name after a delay, so overlaps can be arranged. */
    private class SlowBackend(private val delayMillis: Long = 1_000, private val reply: (String?) -> DecideResponse) : OperatorBackend {
        override val configured = true
        val asked = mutableListOf<String?>()
        val finished = mutableListOf<String?>()
        override suspend fun ask(prompt: String, tier: String?, sessionId: String?, mode: String?, wit: String?, transcript: List<String>): AskResponse =
            throw UnsupportedOperationException()
        override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse =
            throw UnsupportedOperationException()
        override suspend fun decide(
            trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>,
            muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?
        ): DecideResponse {
            asked += question
            delay(delayMillis)
            finished += question
            return reply(question)
        }
    }

    private fun answering(text: (String?) -> String = { "answer to $it" }) = SlowBackend { speaks.copy(response = text(it)) }

    private fun asker(
        backend: OperatorBackend,
        scope: kotlinx.coroutines.CoroutineScope,
        spoken: MutableList<String>,
        cues: Cues = SilentCues,
        awaitSpeechFree: suspend () -> Unit = {},
    ) = DecisionController(
        backend, RollingTranscript(), scope, speak = { spoken += it; true },
        stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
        awaitSpeechFree = awaitSpeechFree, cues = cues,
    )

    @Test
    fun `a second question waits its turn instead of vanishing`() = runTest {
        val spoken = mutableListOf<String>()
        val c = asker(answering(), this, spoken)
        assertTrue(c.ask("first"))
        advanceTimeBy(200)
        assertTrue(c.ask("second"))
        advanceUntilIdle()
        assertEquals(listOf("answer to first", "answer to second"), spoken)
        assertFalse(c.state.value.inFlight)
    }

    @Test
    fun `a question takes over from a comment nobody asked for`() = runTest {
        val spoken = mutableListOf<String>()
        val backend = answering()
        val c = asker(backend, this, spoken)
        c.request("AMBIENT")
        advanceTimeBy(200)
        assertTrue(c.ask("what time is it"))
        runCurrent()
        assertTrue("the replaced decision must not clear the new one's progress", c.state.value.inFlight)
        advanceUntilIdle()
        assertEquals(listOf("answer to what time is it"), spoken)
        assertEquals("the comment was abandoned", listOf<String?>("what time is it"), backend.finished)
    }

    @Test
    fun `finishing a question replaces the half already sent`() = runTest {
        val spoken = mutableListOf<String>()
        val c = asker(answering(), this, spoken)
        c.ask("what's the weather")
        advanceTimeBy(500)
        c.ask("what's the weather in Kansas City", replaces = true)
        advanceUntilIdle()
        assertEquals(listOf("answer to what's the weather in Kansas City"), spoken)
    }

    @Test
    fun `never mind drops the answer and what was queued`() = runTest {
        val spoken = mutableListOf<String>()
        val c = asker(answering(), this, spoken)
        c.ask("first")
        advanceTimeBy(100)
        c.ask("second")
        c.cancelQuestion()
        advanceUntilIdle()
        assertTrue(spoken.isEmpty())
        assertFalse(c.state.value.inFlight)
        c.ask("third")
        advanceUntilIdle()
        assertEquals(listOf("answer to third"), spoken)
    }

    @Test
    fun `a direct question is never met with silence`() = runTest {
        val spoken = mutableListOf<String>()
        val c = asker(SlowBackend { silent }, this, spoken)
        c.ask("who was the third man on the moon's cousin")
        advanceUntilIdle()
        assertEquals(1, spoken.size)

        // Muting is the exception: an apology is exactly what was silenced.
        val quiet = mutableListOf<String>()
        asker(SlowBackend { silent.copy(reasonCode = "MUTED") }, this, quiet).ask("anything")
        advanceUntilIdle()
        assertTrue(quiet.isEmpty())
    }

    @Test
    fun `ambient silence stays silent`() = runTest {
        val spoken = mutableListOf<String>()
        asker(SlowBackend { silent }, this, spoken).request("AMBIENT")
        advanceUntilIdle()
        assertTrue(spoken.isEmpty())
    }

    @Test
    fun `an unreachable backend is heard as well as shown`() = runTest {
        var failures = 0
        val cues = object : Cues { override fun attention() = Unit; override fun working() = Unit; override fun failed() { failures++ } }
        val c = asker(FakeBackend(failure = BackendException("no route to host")), this, mutableListOf(), cues)
        c.ask("what time is it")
        advanceUntilIdle()
        assertEquals(1, failures)
        c.request("AMBIENT")
        advanceUntilIdle()
        assertEquals("nobody asked, so nobody is told", 1, failures)
    }

    @Test
    fun `running out of money sounds different from running out of luck`() = runTest {
        val heard = mutableListOf<String>()
        val cues = object : Cues {
            override fun attention() = Unit
            override fun working() = Unit
            override fun failed() { heard += "failed" }
            override fun unreachable() { heard += "unreachable" }
            override fun spent() { heard += "spent" }
        }
        listOf(BackendException("x"), BackendException("x", unreachable = true), BackendException("x", spent = true)).forEach {
            asker(FakeBackend(failure = it), this, mutableListOf(), cues).ask("what time is it")
            advanceUntilIdle()
        }
        assertEquals(listOf("failed", "unreachable", "spent"), heard)
    }

    @Test
    fun `an answer waits for Operator to finish speaking`() = runTest {
        val spoken = mutableListOf<String>()
        val free = kotlinx.coroutines.CompletableDeferred<Unit>()
        val c = asker(answering(), this, spoken, awaitSpeechFree = { free.await() })
        c.ask("what time is it")
        advanceTimeBy(5_000)
        assertTrue(spoken.isEmpty())
        free.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, spoken.size)
    }

    @Test
    fun `finishing a queued question leaves the one being answered alone`() = runTest {
        val spoken = mutableListOf<String>()
        val c = asker(answering(), this, spoken)
        c.ask("first")
        advanceTimeBy(100)
        c.ask("second")
        c.ask("second with its ending", replaces = true)
        advanceUntilIdle()
        assertEquals(listOf("answer to first", "answer to second with its ending"), spoken)
    }

    @Test
    fun `the spending notice is spoken and reported, and is no part of what was said`() = runTest {
        var reported = 0
        val backend = object : OperatorBackend by SlowBackend(reply = { speaks.copy(response = "Yes.", notice = "Nearly out.") }) {
            override suspend fun noticeHeard() { reported++ }
        }
        val spoken = mutableListOf<String>()
        val transcript = RollingTranscript()
        var allowed = false
        val c = DecisionController(backend, transcript, this, speak = { spoken += it; allowed }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) })
        c.ask("is it on"); advanceUntilIdle()
        assertEquals(0, reported)
        allowed = true
        c.ask("is it on"); advanceUntilIdle()
        assertEquals("Yes. Nearly out.", spoken.last())
        assertEquals(1, reported)
        assertEquals(listOf("Yes."), transcript.entries().map { it.text })
    }

    @Test
    fun `a button that could not be answered is heard to fail`() = runTest {
        var failures = 0
        val cues = object : Cues { override fun attention() = Unit; override fun working() = Unit; override fun failed() { failures++ } }
        val c = DecisionController(SlowBackend(reply = { throw BackendException("x") }), RollingTranscript(), this, speak = { true },
            stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, cues = cues)
        listOf("DIRECT_ADDRESS", "COMMENT_NOW", "AMBIENT").forEach { c.request(it); advanceUntilIdle() }
        assertEquals(2, failures)
    }

    @Test
    fun `an exchange outlives the room, and mute and forgetting end it`() = runTest {
        var now = 0L
        var reason = "ANSWERED"
        val sent = mutableListOf<List<String>>()
        val backend = object : OperatorBackend by SlowBackend(reply = { speaks }) {
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse {
                sent += conversation
                return speaks.copy(response = "Yes.", reasonCode = reason)
            }
        }
        val transcript = RollingTranscript(clock = { now })
        val c = DecisionController(backend, transcript, this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
            onPhone = { q, _, _ -> PhoneAnswer("It's noon.").takeIf { q == "what time is it" } })
        suspend fun ask(q: String): List<String> { c.ask(q); advanceUntilIdle(); return sent.last() }
        ask("is it on")
        now += 300_000
        assertEquals(listOf("Someone: is it on", "Operator: Yes."), ask("and the other one"))
        c.request("AMBIENT"); advanceUntilIdle()
        assertEquals(emptyList<String>(), sent.last())
        val calls = sent.size
        c.ask("what time is it"); advanceUntilIdle()
        assertEquals(calls, sent.size)
        assertEquals("ON_PHONE", c.state.value.reasonCode)
        now += 600_001
        assertEquals(emptyList<String>(), ask("still there"))
        reason = "MEMORY_FORGOTTEN"; ask("yes"); reason = "ANSWERED"
        assertEquals(emptyList<String>(), ask("hello"))
        transcript.clear()
        assertEquals(emptyList<String>(), transcript.conversation())
    }

    @Test
    fun `an answer nobody heard is not remembered as said, nor its notice acknowledged`() = runTest {
        listOf(true, false).forEach { heard ->
            var acknowledged = 0
            val backend = object : OperatorBackend by SlowBackend(reply = { speaks.copy(response = "Yes.", notice = "Nearly used.") }) {
                override suspend fun noticeHeard() { acknowledged++ }
            }
            val transcript = RollingTranscript()
            val c = DecisionController(backend, transcript, this, speak = { true }, audible = { heard }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) })
            c.ask("is it on"); advanceUntilIdle()
            assertEquals(if (heard) 1 else 0, acknowledged)
            assertEquals(heard, transcript.entries().any { it.text == "Yes." })
            assertEquals(heard, transcript.conversation().isNotEmpty())
            assertEquals(if (heard) "Yes." else null, c.state.value.spoken)
        }
    }

    @Test
    fun `what Operator asked goes back with the answer, and a stray remark is met with silence`() = runTest {
        val replies = mutableListOf<String?>()
        var asked = 0
        val said = mutableListOf<String>()
        val backend = object : OperatorBackend by SlowBackend(reply = { speaks }) {
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse {
                replies += replyTo
                return speaks.copy(response = "Which town do you mean?", reasonCode = "WHICH_TOWN", expectsReply = true)
            }
        }
        val c = DecisionController(backend, RollingTranscript(), this, speak = { said += it; true }, onAsked = { asked++ }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
            onPhone = { q, _, _ -> PhoneAnswer("When should I remind you?").takeIf { q.startsWith("remind") } })
        fun turn(text: String) = com.operator.core.conversation.Turn.Question(text, unnamed = true, reply = true)
        c.ask("will it rain"); advanceUntilIdle()
        c.ask(turn("Salina")); advanceUntilIdle()
        assertEquals(listOf(null, "WHICH_TOWN"), replies)
        c.ask("remind me to eat"); advanceUntilIdle()
        assertEquals(3, asked)
        c.ask(turn("Lovely day.")); advanceUntilIdle()
        assertEquals(2, replies.size)
        assertEquals(3, said.size)
    }

    @Test
    fun `what the phone did is said by the phone, and the name travels with the question`() = runTest {
        val names = mutableListOf<Boolean>()
        val paid = mutableListOf<String>(); val own = mutableListOf<String>()
        var works = true
        val c = DecisionController(answering(), RollingTranscript(), this, speak = { paid += it; true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
            onPhone = { _, _, named -> names += named; PhoneAnswer("It's noon.") }, sayOnPhone = { if (works) own += it; works }, audible = { false })
        c.ask(com.operator.core.conversation.Turn.Question("what time is it", unnamed = true)); advanceUntilIdle()
        c.ask(com.operator.core.conversation.Turn.Question("what time is it")); advanceUntilIdle()
        assertEquals(listOf(false, true), names)
        assertEquals(2 to 0, own.size to paid.size)
        assertEquals("It's noon.", c.state.value.spoken)
        works = false
        c.ask("what time is it"); advanceUntilIdle()
        assertEquals(1, paid.size)
    }

    @Test
    fun `say my name first is said once, by the phone`() = runTest {
        var now = 0L
        val paid = mutableListOf<String>(); val own = mutableListOf<String>()
        val c = DecisionController(answering(), RollingTranscript(), this, speak = { paid += it; true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
            onPhone = { _, _, _ -> PhoneAnswer(com.operator.app.tools.LocalTools.NAME_FIRST) }, sayOnPhone = { own += it; true }, audible = { false }, clock = { now })
        suspend fun heard() { c.ask(com.operator.core.conversation.Turn.Question("set a timer", unnamed = true)); advanceUntilIdle() }
        heard(); heard(); heard()
        assertEquals(1 to 0, own.size to paid.size)
        now = 61_000; heard()
        assertEquals(2, own.size)
        // They may have said it. Then it is said every time, with the way round it.
        repeat(2) { c.ask(com.operator.core.conversation.Turn.Question("set a timer", byEar = true)); advanceUntilIdle() }
        assertEquals(List(2) { com.operator.app.tools.LocalTools.TOGETHER }, own.drop(2))
    }

    @Test
    fun `what was refused for want of the name is not handed on either, asked or unasked`() = runTest {
        val sent = mutableListOf<List<String>>()
        val backend = object : OperatorBackend by answering() {
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse {
                sent += transcript + conversation
                return if (question?.startsWith("remember") == true) DecideResponse(shouldSpeak = true, response = com.operator.app.tools.LocalTools.NAME_FIRST, reasonCode = "NAME_FIRST") else DecideResponse(shouldSpeak = false)
            }
        }
        val room = RollingTranscript()
        val c = DecisionController(backend, room, this, speak = { true }, sayOnPhone = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) })
        room.add("remember that the gate code is 4412")
        c.ask(com.operator.core.conversation.Turn.Question("remember that the gate code is 4412", byEar = true)); advanceUntilIdle()
        sent.clear()
        c.ask(com.operator.core.conversation.Turn.Question("what is the gate code", byEar = true)); advanceUntilIdle()
        c.request("AMBIENT"); advanceUntilIdle()
        assertEquals(2, sent.size)
        assertTrue(sent.toString(), sent.flatten().none { "4412" in it })
    }

    @Test
    fun `a memory is not handed to whoever speaks next without the name`() = runTest {
        val transcript = RollingTranscript()
        var reason = "MEMORY_STORED"
        val sent = mutableListOf<List<String>>()
        val backend = object : OperatorBackend by SlowBackend(reply = { speaks.copy(response = "Saved: the gate code is 4412.", reasonCode = reason) }) {
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse {
                sent += transcript + conversation + recentComments
                return speaks.copy(response = if (reason == "ANSWERED") "Yes." else "Saved: the gate code is 4412.", reasonCode = reason)
            }
        }
        val c = DecisionController(backend, transcript, this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) })
        transcript.add("Operator, remember that the gate code is 4412")
        c.ask("remember that the gate code is 4412"); advanceUntilIdle()
        reason = "ANSWERED"
        c.ask(com.operator.core.conversation.Turn.Question("what was that", unnamed = true)); advanceUntilIdle()
        assertTrue(sent.last().toString(), sent.last().none { "4412" in it })
        c.ask("what was that"); advanceUntilIdle()
        assertTrue("the user still has it", sent.last().any { "4412" in it })
    }

    @Test
    fun `what the phone misheard and the computer has nothing to say to ends in a tone`() = runTest {
        var tones = 0; val said = mutableListOf<String>()
        val cues = object : Cues { override fun attention() = Unit; override fun working() = Unit; override fun failed() = Unit; override fun dismissed() { tones++ } }
        val c = DecisionController(SlowBackend(reply = { DecideResponse(reasonCode = "NOT_ADDRESSED") }), RollingTranscript(), this, speak = { said += it; true },
            stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, cues = cues)
        c.ask(com.operator.core.conversation.Turn.Question("and then she passed me the salt", byEar = true)); advanceUntilIdle()
        assertEquals(1 to 0, tones to said.size)
        c.ask("pass the salt"); advanceUntilIdle()
        assertEquals("somebody who used the name is told", 1 to 1, tones to said.size)
    }

    @Test
    fun `a remark after what only sounded like the name is sent nowhere`() = runTest {
        var tones = 0; var asked = 0; val said = mutableListOf<String>()
        val cues = object : Cues { override fun attention() = Unit; override fun working() = Unit; override fun failed() = Unit; override fun dismissed() { tones++ } }
        val c = DecisionController(SlowBackend(reply = { asked++; DecideResponse(shouldSpeak = true, response = "Here is the salt.") }), RollingTranscript(), this, speak = { said += it; true },
            stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, cues = cues)
        c.ask(com.operator.core.conversation.Turn.Question("and then she passed me the salt", byEar = true)); advanceUntilIdle()
        assertEquals(Triple(1, 0, 0), Triple(tones, asked, said.size))
        c.ask(com.operator.core.conversation.Turn.Question("what's the weather", byEar = true)); advanceUntilIdle()
        assertEquals("a question is still answered", Triple(1, 1, 1), Triple(tones, asked, said.size))
        c.ask(com.operator.core.conversation.Turn.Question("weather tomorrow", byEar = true)); advanceUntilIdle()
        assertEquals("short enough to have been meant, so it is told what was wrong", Triple(1, 1, com.operator.app.tools.LocalTools.TOGETHER), Triple(tones, asked, said.last()))
    }

    @Test
    fun `the phone outwaits the computer`() = assertTrue(DecisionController.ANSWER_MILLIS >= com.operator.core.config.OperatorConfig().answerDeadlineMillis + 1_000)

    @Test
    fun `nothing is set while the glasses are gone for a moment, nor ever if they stay gone`() = runTest {
        val done = mutableListOf<String>(); val back = kotlinx.coroutines.CompletableDeferred<Unit>()
        val c = DecisionController(answering(), RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
            onPhone = { q, _, _ -> done += q; PhoneAnswer("Done.") }, changes = { true }, awaitSpeechFree = { back.await() })
        c.ask("remind me at five"); advanceTimeBy(600)
        c.abandon(); back.complete(Unit); advanceUntilIdle()
        assertEquals(emptyList<String>(), done)
        c.ask("remind me at five"); advanceUntilIdle()
        assertEquals(listOf("remind me at five"), done)
    }

    @Test
    fun `half of a request that changes something is not acted on while the rest is being said`() = runTest {
        val done = mutableListOf<String>()
        val c = DecisionController(answering(), RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
            onPhone = { q, _, _ -> done += q; PhoneAnswer("Done.") }, changes = { q -> q.startsWith("remind") }, awaitQuiet = { delay(1_000) })
        c.ask("remind me in ten minutes"); advanceTimeBy(500)
        c.ask("remind me in ten minutes to call Dana", replaces = true); advanceUntilIdle()
        assertEquals(listOf("remind me in ten minutes to call Dana"), done)
    }

    @Test
    fun `finishing a sentence replaces only what its own first half set`() = runTest {
        var now = 0L
        val reminders = com.operator.app.tools.Reminders(this, clock = { now }, load = { null }, save = {}, wake = {}, release = {}, announce = { true })
        val tools = com.operator.app.tools.LocalTools(reminders, clock = { now })
        // The first half waits for a second while somebody is still talking, and is then overtaken by the whole.
        var talking = false
        val c = DecisionController(answering(), RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
            onPhone = tools::respond, changes = tools::changes, awaitQuiet = { if (talking) delay(1_000) })
        fun lines() = reminders.all().map { it.line }
        c.ask("remind me in twenty minutes to call Dana"); advanceTimeBy(100)
        now += 4_000; talking = true
        c.ask("set a timer for ten"); advanceTimeBy(500)
        talking = false
        c.ask("set a timer for ten minutes", replaces = true); advanceTimeBy(100)
        assertEquals(listOf("Your timer for 10 minutes is done.", "Reminder: call Dana."), lines())
        // One whose first half was acted on is still one.
        c.ask("remind me in thirty minutes"); advanceTimeBy(100)
        c.ask("remind me in thirty minutes to feed the dog", replaces = true); advanceTimeBy(100)
        assertEquals(listOf("Your timer for 10 minutes is done.", "Reminder: call Dana.", "Reminder: feed the dog."), lines())
        assertTrue("there is something to undo", c.cancelQuestion())
        talking = true
        c.ask("set a timer for an hour"); advanceTimeBy(500)
        assertFalse("and not what was set before it", c.cancelQuestion())
        reminders.all().forEach { reminders.remove(it) }
    }

    @Test
    fun `an answer that takes too long is given up on in words`() = runTest {
        val spoken = mutableListOf<String>()
        val c = asker(SlowBackend(60_000) { speaks }, this, spoken)
        c.ask("who won"); advanceTimeBy(17_000)
        assertEquals(listOf("That took too long. Try me again."), spoken)
        advanceUntilIdle()
        assertEquals(1, spoken.size)
        c.ask("remember the gate code"); advanceUntilIdle()
        assertTrue("it may have gone through", "not sure it went through" in spoken.last())
    }

    @Test
    fun `a long wait is explained once, and a short one is not`() = runTest {
        suspend fun saidWhile(takes: Long): List<String> {
            val onPhone = mutableListOf<String>()
            DecisionController(SlowBackend(takes) { speaks }, RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, sayOnPhone = { onPhone += it; true }).ask("who won")
            advanceUntilIdle()
            return onPhone
        }
        assertEquals(listOf("Still looking."), saidWhile(12_000))
        assertEquals(emptyList<String>(), saidWhile(5_000))
    }

    @Test
    fun `what was said can be judged after Operator has chosen to stay silent`() = runTest {
        var reply = speaks
        val c = asker(SlowBackend(10) { reply }, this, mutableListOf())
        c.ask("who won"); advanceUntilIdle()
        val said = c.state.value.spoken
        reply = com.operator.app.backend.DecideResponse(reasonCode = "NOTHING_TO_ADD")
        c.request("AMBIENT"); advanceUntilIdle()
        assertEquals(null to said, c.state.value.spoken to c.state.value.said?.spoken)
        c.sendFeedback("HELPFUL")
        assertEquals("HELPFUL", c.state.value.said?.feedbackSent)
        c.abandon()
        assertEquals(null, c.state.value.said)
    }

    @Test
    fun `what is on the calendar is said by the phone or not at all`() = runTest {
        suspend fun read(works: Boolean): Triple<List<String>, List<String>, DecisionController> {
            val transcript = RollingTranscript()
            val paid = mutableListOf<String>()
            val c = DecisionController(answering(), transcript, this, speak = { paid += it; true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) },
                onPhone = { _, _, _ -> PhoneAnswer("Next is Dentist, or lunch?", private = true) }, sayOnPhone = { works })
            c.ask("what's next on my calendar"); advanceUntilIdle()
            assertTrue(transcript.conversation().none { "Dentist" in it })
            return Triple(transcript.entries().map { it.text }, paid, c)
        }
        val (kept, paid, c) = read(works = true)
        assertEquals(listOf("(Read from the calendar.)"), kept)
        assertEquals(emptyList<String>(), paid)
        assertFalse("its words would be stored with the verdict", c.state.value.judgeable)
        c.sendFeedback("HELPFUL")
        assertEquals(null, c.state.value.feedbackSent)
        val (_, instead, d) = read(works = false)
        assertEquals(listOf(DecisionController.NOT_ALOUD), instead)
        assertEquals(DecisionController.NOT_ALOUD, d.state.value.spoken)
    }

    @Test
    fun `the computer can tell that something was said in between`() = runTest {
        val turns = mutableListOf<Long?>()
        val backend = object : OperatorBackend by FakeBackend() {
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse {
                turns += turn
                return speaks
            }
        }
        val c = DecisionController(backend, RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) },
            onPhone = { q, _, _ -> PhoneAnswer("It's noon.").takeIf { q == "what time is it" } })
        suspend fun ask(q: String, named: Boolean = true) { c.ask(q, named = named); advanceUntilIdle() }
        ask("one"); ask("two"); ask("what time is it"); ask("three"); ask("what time is it", named = false); ask("four"); c.cancelQuestion(); ask("five")
        assertEquals(listOf<Long?>(1, 2, 1_004, 2_005, 1_002_006), turns)
    }

    @Test
    fun `a sentence or a tone to somebody else counts as something said in between`() = runTest {
        val turns = mutableListOf<Long?>()
        val said = mutableListOf<String>()
        var reply = speaks
        val backend = object : OperatorBackend by FakeBackend() {
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse { turns += turn; return reply }
        }
        val c = DecisionController(backend, RollingTranscript(), this, speak = { said += it; true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) }, sayOnPhone = { said += it; true }, clock = { 1_000_000L })
        c.ask("one"); advanceUntilIdle()
        c.ask("pass the salt", named = false, byEar = true); advanceUntilIdle()
        assertEquals(LocalTools.TOGETHER, said.last())
        c.ask("two"); advanceUntilIdle()
        c.ask("it was a lovely day down at the beach", named = false, byEar = true); advanceUntilIdle()
        c.ask("three"); advanceUntilIdle()
        c.ask("who won", named = false); advanceUntilIdle()
        c.ask("four"); advanceUntilIdle()
        reply = DecideResponse(shouldSpeak = true, response = LocalTools.NAME_FIRST, reasonCode = "NAME_FIRST")
        c.ask("forget that", named = false); advanceUntilIdle()
        reply = speaks
        c.ask("five"); advanceUntilIdle()
        c.somethingSounded(); c.ask("six"); advanceUntilIdle()
        assertEquals(listOf<Long?>(1, 1_002, 1_004, 1_004, 2_005, 2_005, 3_006, 3_008), turns)
    }

    @Test
    fun `cancel it, while something is being worked out, is about that`() = runTest {
        var asked = 0
        val backend = object : OperatorBackend by FakeBackend() {
            override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse { asked++; kotlinx.coroutines.delay(2_000); return speaks }
        }
        val said = mutableListOf<String>()
        val c = DecisionController(backend, RollingTranscript(), this, speak = { said += it; true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) })
        for (it in listOf("cancel it", "Undo.", "scratch that", "forget that", "no")) { c.ask("who won"); runCurrent(); c.ask(it); advanceUntilIdle() }
        assertEquals(5 to 0, asked to said.size)
        c.ask("remember that the gate sticks"); runCurrent(); c.ask("forget that"); advanceUntilIdle()
        assertEquals("that may be stored by now", 7, asked)
    }

    @Test
    fun `a line ignored in silence does not come between`() = runTest {
        val c = DecisionController(FakeBackend(DecideResponse(reasonCode = "NOT_A_REPLY")), RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) },
            onPhone = { q, _, _ -> PhoneAnswer("Set.").takeIf { "timer" in q } }, sayOnPhone = { true })
        c.ask("set a timer"); advanceUntilIdle()
        c.ask("can you pass the salt", named = false); advanceUntilIdle()
        c.ask("will you pass the salt", named = false); advanceUntilIdle()
        assertTrue(c.cancelQuestion())
    }

    /** Everything a request carries. */
    private class Seen(var reply: DecideResponse) : OperatorBackend by FakeBackend() {
        var all = emptyList<String>()
        override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse { all = transcript + conversation + recentComments + listOfNotNull(question); return reply }
    }
    private val whole = DecideResponse(shouldSpeak = true, response = "Tell me the whole thing, like: remember the gate sticks when it rains.", reasonCode = "MEMORY_COMMAND")
    private val model = DecideResponse(shouldSpeak = true, response = "In 1899.", reasonCode = "MODEL")

    @Test
    fun `without the name a question carries what it follows and nothing of the room`() = runTest {
        var now = 0L
        val backend = Seen(model)
        val lines = RollingTranscript(clock = { now })
        val c = DecisionController(backend, lines, this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, clock = { now })
        lines.add("the safe is behind the painting"); now += 20_000
        lines.add("Operator, who wrote Emma?"); c.ask("who wrote Emma?"); advanceUntilIdle()
        assertTrue("its user may bring the room", backend.all.any { "safe" in it }); now += 2_000
        lines.add("Operator, who wrote Moby Dick?"); c.ask("who wrote Moby Dick?"); advanceUntilIdle(); now += 2_000
        lines.add("pass the salt"); lines.add("when was he born?"); c.ask("when was he born?", named = false); advanceUntilIdle()
        assertEquals(listOf("Someone: when was he born?", "Someone: who wrote Moby Dick?", "Operator: In 1899.", "when was he born?"), backend.all)
    }

    @Test
    fun `a remark nobody asked for gets the room, without what was said to Operator and back`() = runTest {
        var now = 0L
        val backend = Seen(DecideResponse(shouldSpeak = true, response = "Stored.", reasonCode = "MEMORY_KEPT"))
        val lines = RollingTranscript(clock = { now })
        val c = DecisionController(backend, lines, this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, clock = { now })
        fun room(): List<String> { c.request("AMBIENT"); advanceUntilIdle(); return backend.all }
        lines.add("the deadline is Thursday"); now += 10_000
        lines.add("4417"); now += 3_000
        lines.add("Operator, remember that my pin is"); c.ask("remember that my pin is"); runCurrent()
        lines.add("that"); c.ask("remember that my pin is that", replaces = true); lines.add("so 4417"); advanceUntilIdle()
        now += 1_000; lines.add("lovely day")
        backend.reply = silent
        assertEquals(listOf("Someone: the deadline is Thursday", "Someone: lovely day"), room())
        // While the rest is waited for, and however slow the computer is.
        backend.reply = whole
        now += 2_000; lines.add("Operator, remember that my tag"); c.ask("remember that my tag"); advanceUntilIdle()
        now += 29_000; lines.add("is 77"); backend.reply = silent
        assertFalse(room().any { "77" in it || "tag" in it })
        now += 2_000; lines.add("nice hat")
        assertTrue("Someone: nice hat" in room())
    }

    @Test
    fun `the rest of a memory goes nowhere without the name`() = runTest {
        var now = 100_000L
        val said = mutableListOf<String>()
        val backend = Seen(whole)
        val lines = RollingTranscript(clock = { now })
        val c = DecisionController(backend, lines, this, speak = { said += it; true }, sayOnPhone = { said += it; true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) }, clock = { now })
        c.ask("remember that my pin"); advanceUntilIdle()
        backend.all = emptyList(); now += 3_000
        c.ask("is 123", named = false); advanceUntilIdle()
        assertEquals(emptyList<String>() to LocalTools.NAME_FIRST, backend.all to said.last())
        c.ask("should be 123", named = false); advanceUntilIdle()
        assertEquals("said once", emptyList<String>() to 2, backend.all to said.size)
        // By name it goes, and is nobody else's afterwards.
        backend.reply = model
        lines.add("Operator, it's 123"); c.ask("it's 123"); advanceUntilIdle()
        assertTrue("it's 123" in backend.all); now += 3_000
        c.ask("when was he born?", named = false); advanceUntilIdle()
        assertFalse(backend.all.any { "123" in it || "pin" in it }); assertTrue("when was he born?" in backend.all)
        // Nobody finished it, and it lapses.
        backend.reply = whole; c.ask("remember that my pin"); advanceUntilIdle(); now += 31_000
        c.ask("who won?", named = false); advanceUntilIdle()
        assertTrue("who won?" in backend.all)
    }

    @Test
    fun `what was read from memory or set as a reminder is the user's alone`() = runTest {
        val backend = Seen(model.copy(response = "Your pin is 123.", forUser = true))
        val c = DecisionController(backend, RollingTranscript(), this, speak = { true }, sayOnPhone = { true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) },
            onPhone = { q, _, _ -> if ("loan" in q) PhoneAnswer("Okay. I'll remind you at 5: call about the loan.", personal = true) else null })
        fun others(): List<String> { c.ask("what was that again?", named = false); advanceUntilIdle(); return backend.all }
        c.ask("what's my pin?"); advanceUntilIdle()
        assertFalse(others().any { "pin" in it || "123" in it })
        c.ask("remind me at five to call about the loan"); advanceUntilIdle()
        assertFalse(others().any { "loan" in it })
        backend.reply = model
        c.ask("remember that my pin is 123?"); advanceUntilIdle()
        assertFalse("the question mark is the transcriber's", others().any { "123" in it })
        c.ask("who wrote Emma?"); advanceUntilIdle()
        c.request("COMMENT_NOW"); advanceUntilIdle()
        assertEquals("the button asks about the room", emptyList<String>(), backend.all.filter { "Emma" in it })
    }

    @Test
    fun `however much is said to Operator, none of it comes back into the room`() = runTest {
        var now = 1_000L
        val backend = Seen(model)
        val lines = RollingTranscript(clock = { now })
        val c = DecisionController(backend, lines, this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, clock = { now })
        lines.add("so it's 4417"); c.ask("remember that my tag is"); advanceUntilIdle()
        repeat(30) { now += 1_000; lines.add("number $it"); c.ask("number $it"); advanceUntilIdle() }
        lines.add("Operator, never mind")
        now += 1_000; lines.add("lovely day")
        backend.reply = silent; c.request("AMBIENT"); advanceUntilIdle()
        assertEquals(listOf("Someone: lovely day"), backend.all)
    }

    @Test
    fun `a memory put together from two lines is said back`() = runTest {
        val said = mutableListOf<String>()
        val backend = Seen(DecideResponse(shouldSpeak = true, response = "Understood.", reasonCode = "MEMORY_KEPT", readBack = "Stored: Your wife's birthday she said yes."))
        val lines = RollingTranscript()
        val c = DecisionController(backend, lines, this, speak = { said += it; true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) })
        lines.add("Operator, remember my wife's birthday"); c.ask("remember my wife's birthday")
        lines.add("she said yes"); c.ask("remember my wife's birthday she said yes", replaces = true); advanceUntilIdle()
        lines.add("Operator, remember that the gate sticks"); c.ask("remember that the gate sticks"); advanceUntilIdle()
        assertEquals(listOf("Stored: Your wife's birthday she said yes.", "Understood."), said)
    }

    @Test
    fun `asking the time does not end the wait for the rest of a memory`() = runTest {
        val backend = Seen(whole)
        val c = DecisionController(backend, RollingTranscript(), this, speak = { true }, sayOnPhone = { true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) },
            onPhone = { q, _, _ -> PhoneAnswer("It's noon.").takeIf { q == "what time is it" } }, clock = { 100_000L })
        c.ask("remember that my pin"); advanceUntilIdle()
        c.ask("what time is it"); advanceUntilIdle(); backend.all = emptyList()
        c.ask("is 123", named = false); advanceUntilIdle()
        assertEquals(emptyList<String>(), backend.all)
    }

    @Test
    fun `remembering the Alamo is for anybody to go on with`() = runTest {
        val backend = Seen(model)
        val c = DecisionController(backend, RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) })
        c.ask("remember the Alamo?"); advanceUntilIdle()
        c.ask("what year was that?", named = false); advanceUntilIdle()
        assertTrue("Someone: remember the Alamo?" in backend.all)
    }
}
