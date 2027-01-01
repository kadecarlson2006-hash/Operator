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
    private var decisions = 0

    private fun glasses(result: PhotoResult = PhotoResult.Taken(byteArrayOf(1))) = object : GlassesProvider by NoGlassesProvider() {
        override suspend fun takePhoto(): PhotoResult { photos++; return result }
    }

    private val backend = object : OperatorBackend {
        override val configured = true
        override suspend fun ask(prompt: String, tier: String?, sessionId: String?, mode: String?, wit: String?, transcript: List<String>): AskResponse = error("not asked")
        override suspend fun transcribe(pcm: ByteArray, sampleRateHz: Int, channels: Int, sessionId: String?): TranscribeResponse = error("not asked")
        override suspend fun decide(trigger: String, transcript: List<String>, mode: String?, wit: String?, recentComments: List<String>, muted: Boolean, sessionId: String?, question: String?): DecideResponse {
            decisions++
            return DecideResponse(shouldSpeak = true, response = "From the model.")
        }
        override suspend fun look(question: String, image: ByteArray, mimeType: String): LookResponse { looks++; return LookResponse("A red barn.") }
    }

    private fun looker(glasses: GlassesProvider = glasses(), policy: CameraContextPolicy = CameraContextPolicy(minIntervalSeconds = 0)) = Looker(glasses, backend, policy)

    @Test
    fun `looking answers from the camera, and anything else does not touch it`() = runTest {
        val said = mutableListOf<String>()
        val looker = looker()
        val c = DecisionController(
            backend, RollingTranscript(), this, speak = { said += it; true },
            stateSupplier = { Triple(OperatorMode.STANDBY, WitLevel.NORMAL, false) }, look = looker::answer,
        )
        c.ask("what am I looking at"); advanceUntilIdle()
        assertEquals("glasses camera", c.state.value.liveSource)
        c.ask("what's the capital of France"); advanceUntilIdle()
        assertEquals(listOf("A red barn.", "From the model."), said)
        assertEquals(listOf(1, 1, 1), listOf(photos, looks, decisions))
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
}
