package com.operator.backend.usage

import com.operator.backend.ai.OpenRouterCall
import com.operator.backend.ai.OpenRouterEmbeddingProvider
import com.operator.backend.ai.OpenRouterProvider
import com.operator.backend.ai.WebSearchOptions
import com.operator.backend.camera.OpenRouterVisionProvider
import com.operator.backend.transcription.OpenAiCompatibleTranscriptionProvider
import com.operator.backend.tts.ElevenLabsTTSProvider
import com.operator.backend.tts.TTSProviderException
import com.operator.core.ai.AIRequest
import com.operator.core.audio.PcmClip
import com.operator.core.tts.TTSRequest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import io.ktor.http.headersOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpendMeterTest {
    private var now = Instant.parse("2026-09-06T03:30:00Z") // 10:30 pm on the 5th in Kansas
    private val kansas = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("America/Chicago")
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }

    private fun near(expected: Double, actual: Double) = assertEquals(expected, actual, 1e-9)

    private val question = AIRequest("v/m", "s", "hello")

    private fun answering(body: String, status: HttpStatusCode = HttpStatusCode.OK) = MockEngine { respond(body, status) }

    @Test
    fun `the day ends at midnight where the user is, and the month goes on`() {
        val spend = SpendMeter(1.0, kansas)
        spend.add(Paid.MODEL, 1.0, 0.0)
        now = Instant.parse("2026-09-06T04:59:00Z")
        assertFalse(spend.affords(Paid.MODEL, 0.01))
        now = Instant.parse("2026-09-06T05:01:00Z")
        assertTrue(spend.affords(Paid.MODEL, 0.01))
        spend.add(Paid.MODEL, 0.5, 0.0)
        near(1.5, spend.report().monthUsd)
        now = Instant.parse("2026-10-01T12:00:00Z")
        near(0.0, spend.report().monthUsd)
    }

    @Test
    fun `a restart does not hand the day's money back, and a damaged file does not stop it starting`() {
        val file = File(Files.createTempDirectory("spend").toFile(), SpendMeter.FILE_NAME)
        SpendMeter(1.0, kansas, file).apply { add(Paid.SPEECH, 0.9, 0.0); heard() }
        val again = SpendMeter(1.0, kansas, file)
        near(0.9, again.report().todayUsd)
        assertNull(again.warning(), "already said today")
        file.writeText("{ not json")
        near(0.0, SpendMeter(1.0, kansas, file).report().todayUsd)
    }

    @Test
    fun `every kind of paid call is counted, priced or not`(): Unit = runBlocking {
        val spend = SpendMeter()
        val chat = """{"choices":[{"message":{"role":"assistant","content":"Hi."}}],"usage":{"cost":0.004}}"""
        val model = OpenRouterProvider("k", answering(chat), spend = spend)
        model.generate(question)
        model.generate(question, OpenRouterCall(webSearch = WebSearchOptions(maxResults = 3)))
        OpenRouterProvider("k", answering(chat.replace(",\"usage\":{\"cost\":0.004}", "")), spend = spend).generate(question)
        OpenRouterEmbeddingProvider("k", "v/e", answering("""{"data":[{"embedding":[1.0],"index":0}],"usage":{"cost":0.002}}"""), spend = spend).embed(listOf("a"))
        OpenRouterVisionProvider("k", "v/v", answering(chat), spend = spend).describe("what is this", byteArrayOf(1), "image/jpeg")
        OpenAiCompatibleTranscriptionProvider("k", "w", engine = answering("""{"text":"hi"}"""), spend = spend).transcribe(PcmClip(ShortArray(160_000), 16_000, 1))
        ElevenLabsTTSProvider("k", answering("abcd"), spend = spend).open(TTSRequest("0123456789", "voice", "model")).close()

        val report = spend.report()
        near(0.004 + SpendMeter.MODEL_USD, report.byKind.getValue("MODEL"))
        near(0.004, report.byKind.getValue("SEARCH"))
        near(0.002, report.byKind.getValue("MEMORY"))
        near(0.004, report.byKind.getValue("VISION"))
        near(10 * SpendMeter.HEARING_USD_PER_SECOND, report.byKind.getValue("HEARING"))
        near(10 * SpendMeter.SPEECH_USD_PER_CHARACTER, report.byKind.getValue("SPEECH"))
        near(SpendMeter.MODEL_USD + 10 * SpendMeter.HEARING_USD_PER_SECOND + 10 * SpendMeter.SPEECH_USD_PER_CHARACTER, report.estimatedUsd)
    }

    @Test
    fun `an answer nobody waited for is counted, and a request that never left is not`(): Unit = runBlocking {
        suspend fun cost(engine: MockEngine): Double = SpendMeter().also { spend ->
            withTimeoutOrNull(300) { runCatching { OpenRouterProvider("k", engine, spend = spend).generate(question) } }
        }.report().todayUsd
        near(SpendMeter.MODEL_USD, cost(MockEngine { delay(60_000); respond("") }))
        near(SpendMeter.MODEL_USD, cost(MockEngine { throw IOException("reset") }))
        near(0.0, cost(MockEngine { throw ConnectException("refused") }))
        near(0.0, cost(answering("{}", HttpStatusCode.TooManyRequests)))
    }

    @Test
    fun `at the limit nothing is sent, except the voice for what is already paid for`(): Unit = runBlocking {
        val spend = SpendMeter(1.0).apply { add(Paid.MODEL, 1.0, 0.0) }
        var sent = 0
        val engine = MockEngine { sent++; respond("abcd") }
        assertFailsWith<SpendLimitException> { OpenRouterProvider("k", engine, spend = spend).generate(question) }
        assertFailsWith<SpendLimitException> { OpenRouterEmbeddingProvider("k", "v/e", engine, spend = spend).embed(listOf("a")) }
        assertFailsWith<SpendLimitException> { OpenRouterVisionProvider("k", "v/v", engine, spend = spend).describe("q", byteArrayOf(1), "image/png") }
        assertFailsWith<SpendLimitException> {
            OpenAiCompatibleTranscriptionProvider("k", "w", engine = engine, spend = spend).transcribe(PcmClip(ShortArray(16_000), 16_000, 1))
        }
        assertEquals(0, sent)
        ElevenLabsTTSProvider("k", engine, spend = spend).open(TTSRequest("Yes.", "voice", "model")).close()
        assertEquals(1, sent)
        spend.add(Paid.SPEECH, 0.25, 0.0)
        assertFailsWith<TTSProviderException> { ElevenLabsTTSProvider("k", engine, spend = spend).open(TTSRequest("Yes.", "voice", "model")) }
        assertEquals(1, sent)
    }

    @Test
    fun `talk in the room stops first, then searches, and a question is heard to the end`(): Unit = runBlocking {
        fun at(usd: Double) = SpendMeter(1.0).apply { add(Paid.MODEL, usd, 0.0) }
        fun SpendMeter.allows() = listOf(
            affords(Paid.HEARING, 0.001, Spender.ROOM), affords(Paid.SEARCH, 0.03), affords(Paid.VISION, 0.01), affords(Paid.HEARING, 0.001), affords(Paid.MODEL, 0.01),
        )
        assertEquals(listOf(true, true, true, true, true), at(0.5).allows())
        assertEquals(listOf(false, true, true, true, true), at(0.6).allows())
        assertEquals(listOf(false, false, false, true, true), at(0.85).allows())
        assertEquals(listOf(false, false, false, false, false), at(1.0).allows())

        val ears = OpenAiCompatibleTranscriptionProvider("k", "w", engine = answering("""{"text":"hi"}"""), spend = at(0.6))
        val clip = PcmClip(ShortArray(16_000), 16_000, 1)
        assertFailsWith<SpendLimitException> { withContext(Spender.ROOM) { ears.transcribe(clip) } }
        assertEquals("hi", ears.transcribe(clip).text)
    }

    @Test
    fun `several at once cannot all use the last of it`(): Unit = runBlocking {
        val spend = SpendMeter(1.0).apply { add(Paid.MODEL, 0.985, 0.0) }
        val results = List(5) { async { runCatching { spend.sending(Paid.MODEL, 0.01) { delay(50) } }.isSuccess } }.awaitAll()
        assertEquals(1, results.count { it })
        assertTrue(spend.affords(Paid.MODEL, 0.01), "and what was set aside is given back")
    }

    @Test
    fun `a clock put back does not start the day again, and one far ahead does not stop it ending`() {
        val spend = SpendMeter(1.0, kansas).apply { add(Paid.MODEL, 1.0, 0.0) }
        now = Instant.parse("2026-09-05T03:00:00Z")
        near(1.0, spend.report().todayUsd)
        now = Instant.parse("2026-09-06T12:00:00Z")
        near(0.0, spend.report().todayUsd)
        now = Instant.parse("2027-09-06T12:00:00Z")
        spend.add(Paid.MODEL, 0.4, 0.0)
        now = Instant.parse("2026-09-07T12:00:00Z")
        near(0.4, spend.report().todayUsd)
        now = Instant.parse("2026-09-08T12:00:00Z")
        near(0.0, spend.report().todayUsd)
    }

    @Test
    fun `a price of nothing is not believed`() {
        near(0.01, SpendMeter().apply { add(Paid.MODEL, 0.0, 0.01) }.report().todayUsd)
    }

    @Test
    fun `what a call cost is counted before the money set aside for it is free`(): Unit = runBlocking {
        repeat(40) {
            val spend = SpendMeter(1.0).apply { add(Paid.MODEL, 0.985, 0.0) }
            val asked = java.util.concurrent.atomic.AtomicInteger()
            val engine = MockEngine { asked.incrementAndGet(); respond("""{"choices":[{"message":{"content":"a"}}],"usage":{"cost":0.01}}""", HttpStatusCode.OK, headersOf("Content-Type", "application/json")) }
            List(32) { async(Dispatchers.Default) { runCatching { OpenRouterProvider("k", engine, spend = spend).generate(question) } } }.awaitAll()
            assertEquals(1, asked.get())
        }
    }

    @Test
    fun `speech sets its money aside and gives it back`(): Unit = runBlocking {
        val spend = SpendMeter(1.0)
        ElevenLabsTTSProvider("k", MockEngine { respond("abcd") }, spend = spend).open(TTSRequest("x".repeat(1_000), "voice", "model")).close()
        val cost = 1_000 * SpendMeter.SPEECH_USD_PER_CHARACTER
        near(cost, spend.report().todayUsd)
        // Only fits when what was set aside has been given back.
        assertTrue(spend.affords(Paid.MODEL, 0.99 - cost))
    }

    @Test
    fun `a notice not yet given cannot be acknowledged`() {
        val spend = SpendMeter(1.0).apply { heard(); add(Paid.MODEL, 0.8, 0.0) }
        assertEquals(SpendMeter.NEARLY, spend.warning())
        spend.heard()
        assertEquals(null, spend.warning())
    }

    @Test
    fun `speech is counted at the price that was set, and at the guess when none was`(): Unit = runBlocking {
        // The owner's first session: 1,976 characters in twenty minutes.
        val said = "x".repeat(1_976)
        for ((perThousand, meter) in listOf(0.05 to SpendMeter(2.0, speechUsdPerCharacter = 0.05 / 1_000), 0.10 to SpendMeter(2.0))) {
            ElevenLabsTTSProvider("k", answering("abcd"), spend = meter).open(TTSRequest(said, "voice", "model")).close()
            near(1_976 * perThousand / 1_000, meter.report().byKind.getValue("SPEECH"))
        }
    }
}
