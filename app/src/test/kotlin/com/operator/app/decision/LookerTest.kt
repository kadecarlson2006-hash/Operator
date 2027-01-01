package com.operator.app.decision

import com.operator.app.backend.AskResponse
import com.operator.app.backend.DecideResponse
import com.operator.app.backend.LookResponse
import com.operator.app.backend.OperatorBackend
import com.operator.app.backend.TranscribeResponse
import com.operator.core.camera.CameraContextPolicy
import com.operator.core.camera.CameraRefusal
import com.operator.core.glasses.GlassesProvider
import com.operator.core.glasses.NoGlassesProvider
import com.operator.core.glasses.PhotoResult
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel
import com.operator.core.transcription.RollingTranscript
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LookerTest {
    private var photos = 0
    private var looks = 0
    private var lookFails: com.operator.app.backend.BackendException? = null
    private var decisions = 0
    private var visionReady = true
    private var seen = "A red barn."

    private fun glasses(result: PhotoResult = PhotoResult.Taken(byteArrayOf(1))) = object : GlassesProvider by NoGlassesProvider() {
        override suspend fun takePhoto(): PhotoResult { photos++; return result }
    }

    private val backend = object : OperatorBackend {
        override val configured = true
        override suspend fun ask(prompt: String, tier: String?, sessionId: String?, mode: String?, wit: String?, transcript: List<String>): AskResponse = error("not asked")
        override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?, overheard: Boolean): TranscribeResponse = error("not asked")
        override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?, conversation: List<String>, replyTo: String?, named: Boolean, turn: Long?): DecideResponse {
            decisions++
            return DecideResponse(shouldSpeak = true, response = "From the model.")
        }
        override suspend fun canLook() = visionReady
        override suspend fun look(question: String, image: ByteArray, mimeType: String): LookResponse { looks++; lookFails?.let { throw it }; kotlinx.coroutines.delay(100); return LookResponse(seen) }
    }

    private fun TestScope.looker(glasses: GlassesProvider = glasses(), policy: CameraContextPolicy = CameraContextPolicy(minIntervalSeconds = 0)) = Looker(glasses, backend, this, policy)

    @Test
    fun `looking answers from the camera, and anything else does not touch it`() = runTest {
        val said = mutableListOf<String>()
        val looker = looker()
        val c = DecisionController(
            backend, RollingTranscript(), this, speak = { said += it; true },
            stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) }, look = looker::answer,
        )
        c.ask("what am I looking at", mayLook = true); advanceUntilIdle()
        assertEquals("glasses camera", c.state.value.liveSource)
        c.ask("what's the capital of France", mayLook = true); advanceUntilIdle()
        assertEquals(listOf("A red barn.", "From the model."), said)
        assertEquals(listOf(1, 1, 1), listOf(photos, looks, decisions))
    }

    @Test
    fun `only a question that used the name reaches the camera`() = runTest {
        val c = DecisionController(backend, RollingTranscript(), this, speak = { true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, look = looker()::answer)
        c.ask("what's that?"); advanceUntilIdle()
        listOf("AMBIENT", "DIRECT_ADDRESS", "COMMENT_NOW").forEach { c.request(it); advanceUntilIdle() }
        assertEquals(listOf(0, 4), listOf(photos, decisions))
    }

    @Test
    fun `what the camera saw is not kept, and is checked again here`() = runTest {
        seen = "A red barn. A tall man is waving."
        val transcript = RollingTranscript()
        val said = mutableListOf<String>()
        val c = DecisionController(backend, transcript, this, speak = { said += it; true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, look = looker()::answer)
        c.ask("what is this", mayLook = true); advanceUntilIdle()
        assertTrue(said.single().startsWith("A red barn.") && "man" !in said.single())
        assertEquals(listOf(Looker.PLACEHOLDER), transcript.entries().map { it.text })
    }

    @Test
    fun `nothing is photographed that nothing can look at, and a failed photo does not use up the next`() = runTest {
        visionReady = false
        assertEquals("NO_VISION_MODEL", looker().answer("what is this", OperatorMode.ACTIVE, false)!!.reasonCode)
        assertEquals(0, photos)
        visionReady = true
        val once = looker(glasses(PhotoResult.Refused(CameraRefusal.CAPTURE_FAILED)), CameraContextPolicy(minIntervalSeconds = 60))
        repeat(2) { assertEquals(CameraRefusal.CAPTURE_FAILED, once.answer("what is this", OperatorMode.ACTIVE, false)!!.reasonCode) }
    }

    @Test
    fun `a camera that hangs is given up on aloud`() = runTest {
        val stuck = object : GlassesProvider by NoGlassesProvider() { override suspend fun takePhoto(): PhotoResult = kotlinx.coroutines.awaitCancellation() }
        assertEquals("TOOK_TOO_LONG", looker(stuck).answer("what is this", OperatorMode.ACTIVE, false)!!.reasonCode)
    }

    @Test
    fun `no picture is taken to find out who somebody is, or while muted`() = runTest {
        assertEquals("I don't identify people.", looker().answer("who am I looking at", OperatorMode.ACTIVE, false)?.response)
        assertFalse(looker().answer("what is this", OperatorMode.ACTIVE, true)!!.shouldSpeak)
        assertFalse(looker().answer("what is this", OperatorMode.OFF, false)!!.shouldSpeak)
        assertNull(looker().answer("what time is it", OperatorMode.ACTIVE, false))
        assertEquals(0, photos)
    }

    @Test
    fun `a refusal is said aloud, and a second look waits`() = runTest {
        val denied = looker(glasses(PhotoResult.Refused(CameraRefusal.NO_PERMISSION))).answer("what is this", OperatorMode.ACTIVE, false)
        assertTrue(denied!!.response!!.contains("not allowed"))
        assertEquals(0, looks)
        val slow = looker(policy = CameraContextPolicy(minIntervalSeconds = 60))
        slow.answer("what is this", OperatorMode.ACTIVE, false)
        assertEquals(CameraRefusal.TOO_SOON, slow.answer("what is this", OperatorMode.ACTIVE, false)!!.reasonCode)
        assertEquals(1, looks)
    }

    private fun TestScope.asking(looker: Looker, transcript: RollingTranscript = RollingTranscript(), said: MutableList<String> = mutableListOf()) = DecisionController(
        backend, transcript, this, speak = { said += it; true }, stateSupplier = { Triple(OperatorMode.ACTIVE, WitLevel.NORMAL, false) }, look = looker::answer, onDropped = looker::stop,
    )

    private fun slow() = object : GlassesProvider by NoGlassesProvider() {
        override suspend fun takePhoto(): PhotoResult { kotlinx.coroutines.delay(1_000); photos++; return PhotoResult.Taken(byteArrayOf(1)) }
    }

    @Test
    fun `finishing the question uses the photograph already being taken`() = runTest {
        // Before the photograph exists, and after it.
        for (wait in listOf(300L, 1_050L)) {
            photos = 0
            val said = mutableListOf<String>()
            val c = asking(looker(slow(), CameraContextPolicy(minIntervalSeconds = 60)), said = said)
            c.ask("what is this", mayLook = true); advanceTimeBy(wait)
            c.ask("what is this on the table", replaces = true, mayLook = true); advanceUntilIdle()
            assertEquals(1, photos)
            assertEquals(listOf("A red barn."), said)
        }
    }

    @Test
    fun `never mind stops the camera, and a later question takes a new photograph`() = runTest {
        val c = asking(looker(slow()))
        c.ask("what is this", mayLook = true); advanceTimeBy(300)
        c.cancelQuestion(); advanceUntilIdle()
        assertEquals(0, photos)
        repeat(2) { c.ask("what is this", mayLook = true); advanceUntilIdle() }
        assertEquals(2, photos)
    }

    @Test
    fun `a picture that could not be looked at is admitted in words`() = runTest {
        lookFails = com.operator.app.backend.BackendException("Looking failed (502)")
        assertEquals("LOOK_FAILED", looker().answer("what is this", OperatorMode.ACTIVE, false)!!.reasonCode)
    }

    @Test
    fun `only the spoken turn decides whether the camera may be used`() = runTest {
        val said = mutableListOf<String>()
        val c = asking(looker(), said = said)
        c.ask(com.operator.core.conversation.Turn.Question("what is this", unnamed = true)); advanceUntilIdle()
        assertEquals(0, photos)
        c.ask(com.operator.core.conversation.Turn.Question("what is this")); advanceUntilIdle()
        assertEquals(1, photos)
        c.ask(com.operator.core.conversation.Turn.Question("and what's that next to it", unnamed = true)); advanceUntilIdle()
        assertEquals(1, photos)
        assertTrue("Say my name" in said.last())
    }

    @Test
    fun `after a look that failed the next need not wait`() = runTest {
        val l = looker(policy = CameraContextPolicy(minIntervalSeconds = 60))
        lookFails = com.operator.app.backend.BackendException("Looking failed (502)")
        l.answer("what is this", OperatorMode.ACTIVE, false)
        lookFails = null
        assertEquals("A red barn.", l.answer("what is this", OperatorMode.ACTIVE, false)!!.response)
        assertEquals(CameraRefusal.TOO_SOON, l.answer("what is this", OperatorMode.ACTIVE, false)!!.reasonCode)
    }

    @Test
    fun `a picture answers only the question it was taken for`() = runTest {
        val l = looker()
        val first = l.answer("what is this", OperatorMode.ACTIVE, false)
        assertEquals(first, l.answer("what is this on the table", OperatorMode.ACTIVE, false, continues = true))
        assertEquals(1, looks)
        l.answer("what does this sign say", OperatorMode.ACTIVE, false, continues = true)
        assertEquals(listOf(2, 2), listOf(photos, looks))
    }
}
