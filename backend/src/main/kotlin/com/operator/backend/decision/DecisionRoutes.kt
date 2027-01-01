package com.operator.backend.decision

import com.operator.backend.ai.LocalClock
import com.operator.backend.usage.SpendMeter
import com.operator.backend.ai.MAX_TRANSCRIPT_LINES
import com.operator.backend.ai.MAX_TRANSCRIPT_LINE_CHARS
import com.operator.backend.memory.MemoryVoice
import com.operator.backend.memory.MemoryWriteEngine
import com.operator.backend.usage.Spender
import com.operator.backend.usage.UsageTracker
import com.operator.core.transcription.Speaker
import com.operator.core.conversation.ConversationTracker
import com.operator.core.decision.DecisionRequest
import com.operator.core.decision.DecisionTrigger
import com.operator.core.decision.ResponseCategory
import com.operator.core.decision.ResponseDecisionEngine
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class DecideRequest(
    /** AMBIENT, DIRECT_ADDRESS or COMMENT_NOW. */
    val trigger: String = "AMBIENT",
    /** The phone's rolling window, oldest line first. */
    val transcript: List<String> = emptyList(),
    val mode: String? = null,
    val wit: String? = null,
    /** Operator's own recent comments, so it does not repeat itself. */
    val recentComments: List<String> = emptyList(),
    val muted: Boolean = false,
    val sessionId: String? = null,
    /** What was asked, name removed, when the trigger is an address. Null falls back to the last line. */
    val question: String? = null,
    /** The reason code of the question from Operator that this may be the answer to. */
    val replyTo: String? = null,
    /** Whether Operator's name was used. */
    val named: Boolean = true,
    /** The phone's count of what was said by name. A gap means it answered something itself. */
    val turn: Long? = null,
    /** What the user and Operator said to each other lately, older than [transcript] reaches. */
    val conversation: List<String> = emptyList(),
    /** The phone's time zone, such as America/Chicago. */
    val timeZone: String? = null,
)

@Serializable
data class DecideResponse(
    val shouldSpeak: Boolean,
    val category: String,
    /** A short diagnostic label. Never the model's reasoning (ADR-009). */
    val reasonCode: String?,
    val response: String? = null,
    /** To be said after [response] but no part of it. Sent until POST /usage/heard says it was. */
    val notice: String? = null,
    val confidence: Float = 0f,
    val urgency: Float = 0f,
    val relevance: Float = 0f,
    /** True when the local rules refused before any model was consulted. */
    val gatedLocally: Boolean = false,
    val modelCalled: Boolean = false,
    val model: String? = null,
    /** True when the model wanted to speak and the local rules overruled it. */
    val suppressedAfterModel: Boolean = false,
    val latencyMillis: Long = 0,
    /** True when live search backed the answer rather than the model's own recollection. */
    val searched: Boolean = false,
    /** Who supplied it, when that was not a web search. */
    val liveSource: String? = null,
    /** Where the time went: memory retrieval, then the model call including any search. */
    val retrievalMillis: Long = 0,
    val modelMillis: Long = 0,
    /** Turning what was said into a search query, before the search could start. */
    val rewriteMillis: Long = 0,
    /** Made from what the user had remembered, so it is theirs alone. */
    val forUser: Boolean = false,
    /** What was stored, for the phone to say instead when it put the memory together from more than one line. */
    val readBack: String? = null,
    /** Operator asked something, so a word or two said next may be the answer. */
    val expectsReply: Boolean = false,
)

/**
 * Milestone 12 decision stage.
 *
 *   POST /decide  { trigger, transcript[], mode?, wit?, recentComments[], muted?, sessionId? }
 *
 * Answers whether Operator should speak, and what. Silence is the ordinary outcome and is
 * returned as a normal 200: it is a decision, not a failure.
 *
 * This does not speak. Turning a decision into audio is the caller's job, which keeps the
 * judgement testable on its own and lets the phone decide how to deliver it.
 */
/** How transcription sometimes spells it. Nothing else is ever "the whether". */
private val THE_WHETHER = Regex("""(?<=\bthe )whether\b""", RegexOption.IGNORE_CASE)

fun Route.decisionRoutes(
    engine: ResponseDecisionEngine,
    usage: UsageTracker,
    /** Lets "Operator, remember that..." work by voice. Null leaves it to the model, which cannot store. */
    writeEngine: MemoryWriteEngine? = null,
    spend: SpendMeter? = null,
    clock: () -> Long = System::currentTimeMillis,
) {
    val memory = writeEngine?.let { MemoryVoice(it, clock) }

    post("/decide") {
        val body = call.receive<DecideRequest>()

        val trigger = DecisionTrigger.entries.firstOrNull { it.name.equals(body.trigger, ignoreCase = true) }
            ?: return@post call.respond(
                HttpStatusCode.BadRequest,
                mapOf("error" to "trigger must be one of ${DecisionTrigger.entries.joinToString { it.name }}"),
            )
        val mode = body.mode?.let { raw ->
            OperatorMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to "mode must be one of ${OperatorMode.entries.joinToString { it.name }}"),
                )
        } ?: DEFAULT_MODE
        val wit = body.wit?.let { raw ->
            WitLevel.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to "wit must be one of ${WitLevel.entries.joinToString { it.name }}"),
                )
        } ?: WitLevel.NORMAL

        // Same caps as the answer path: a client must not be able to make the prompt unbounded.
        val transcript = body.transcript
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .takeLast(MAX_TRANSCRIPT_LINES)
            .map { it.take(MAX_TRANSCRIPT_LINE_CHARS) }

        var question = body.question?.trim()?.take(MAX_TRANSCRIPT_LINE_CHARS)?.takeIf { it.isNotEmpty() }?.replace(THE_WHETHER, "weather")

        // The same rule as the answer route (ADR-024): an explicit "remember that" is stored as
        // said, with no model call. Spoken requests arrive here, so without this the one way people
        // naturally ask for something to be remembered got a promise from a model that stored nothing.
        if (question != null && trigger == DecisionTrigger.DIRECT_ADDRESS && !body.muted && mode != OperatorMode.OFF) {
            // Operator asked something else, and this answers that.
            if (body.replyTo != null) memory?.saidElse(asked = body.named)
            memory?.answer(question, mode, sourceReference = body.sessionId?.let { "session:$it" }, named = body.named, turn = body.turn, zone = LocalClock.zone(body.timeZone))?.let { done ->
                return@post call.respond(
                    DecideResponse(
                        shouldSpeak = true, category = ResponseCategory.DIRECT_REQUEST.name, reasonCode = if (done.text == MemoryVoice.NAME_FIRST) "NAME_FIRST" else if (done.forgot) "MEMORY_FORGOTTEN" else if (done.kept) "MEMORY_KEPT" else "MEMORY_COMMAND",
                        response = done.text, confidence = 1f, relevance = 1f, forUser = true, readBack = done.readBack,
                    ),
                )
            }
            val withTown = question.takeIf { body.replyTo == ModelDecisionEngine.WHICH_TOWN }?.let { (engine as? ModelDecisionEngine)?.withTown(it) }
            if (withTown != null) {
                question = withTown
            } else if (body.replyTo != null && !body.named && !ConversationTracker.soundsLikeARequest(question)) {
                // Operator asked something, and this does not answer it. Somebody else was talking.
                return@post call.respond(DecideResponse(shouldSpeak = false, category = ResponseCategory.NO_RESPONSE.name, reasonCode = "NOT_A_REPLY", gatedLocally = true))
            }
        }

        val keptMemory = memory?.takeLeft() == true
        val droppedMemory = memory?.takeDropped() == true
        // What the user had remembered is not for whoever speaks next without the name, nor for a remark nobody asked for.
        fun open(lines: List<String>) = if (body.named && question != null || memory == null) lines else memory.withoutMemory(lines)
        val said = open(body.transcript).toSet()
        val request = DecisionRequest(
            trigger = trigger,
            recentTranscript = open(transcript).joinToString("\n"),
            mode = mode,
            wit = wit,
            // Each is a line of the transcript too, and what is left out there is left out here.
            recentComments = body.recentComments.filterNot { c -> "${Speaker.OPERATOR.label}: $c".let { it in body.transcript && it !in said } }.map { it.take(MAX_TRANSCRIPT_LINE_CHARS) },
            muted = body.muted,
            question = question,
            named = body.named,
            conversation = open(body.conversation).takeLast(MAX_CONVERSATION_LINES).joinToString("\n") { it.trim().replace("\n", " ").take(MAX_TRANSCRIPT_LINE_CHARS) },
            timeZone = body.timeZone,
        )
        val (decision, outcome) = try {
            withContext(if (trigger == DecisionTrigger.AMBIENT) Spender.ROOM else Spender.ASKED) {
                if (engine is ModelDecisionEngine) engine.decideWithOutcome(request)
                else ModelDecisionEngine.Result(engine.decide(request), DecisionOutcome())
            }
        } catch (e: DecisionModelNotConfiguredException) {
            return@post call.respond(HttpStatusCode.ServiceUnavailable, mapOf("error" to e.message))
        }

        // Asked and refused is said aloud by the phone, in its own voice. An idle moment just passes.
        if (outcome.reasonCode == ModelDecisionEngine.SPEND_LIMIT && trigger != DecisionTrigger.AMBIENT) {
            return@post call.respond(HttpStatusCode.PaymentRequired, mapOf("error" to SpendMeter.REACHED))
        }

        if (outcome.modelCalled) {
            usage.record(
                kind = "decision",
                provider = "openrouter",
                model = outcome.modelId ?: "unknown",
                latencyMillis = outcome.latencyMillis,
                sessionId = body.sessionId,
                failed = outcome.reasonCode == "MODEL_UNAVAILABLE",
            )
        }

        if (decision.shouldSpeak) memory?.saidElse() else if (keptMemory) memory.stillOwed()
        call.respond(
            DecideResponse(
                shouldSpeak = decision.shouldSpeak,
                category = decision.category.name,
                reasonCode = decision.reasonCode,
                response = decision.response?.let { if (!decision.shouldSpeak) it else if (keptMemory) "$KEPT $it" else if (droppedMemory) "$DROPPED $it" else it },
                notice = if (decision.shouldSpeak && trigger != DecisionTrigger.AMBIENT) spend?.warning() else null,
                confidence = decision.confidence,
                urgency = decision.urgency,
                relevance = decision.relevance,
                gatedLocally = outcome.gatedLocally,
                modelCalled = outcome.modelCalled,
                model = outcome.modelId,
                suppressedAfterModel = outcome.suppressedAfterModel,
                latencyMillis = outcome.latencyMillis,
                searched = outcome.searched,
                liveSource = outcome.liveSource,
                retrievalMillis = outcome.retrievalMillis,
                modelMillis = outcome.modelMillis,
                forUser = outcome.fromMemory,
                expectsReply = outcome.reasonCode == ModelDecisionEngine.WHICH_TOWN,
                rewriteMillis = outcome.rewriteMillis,
            ),
        )
    }
}

// STANDBY, not ACTIVE. Since ADR-050 gave modes their own restraint, ACTIVE means
// "speaks readily" - which is not what an unspecified mode should get. This also matches
// the app's own OPERATOR_DEFAULT_MODE.
private const val MAX_CONVERSATION_LINES = 8
/** Said before the next answer, so nobody thinks that what they did not confirm was done. */
private const val KEPT = "I've kept that memory."
private const val DROPPED = "I've dropped that memory."
private val DEFAULT_MODE = OperatorMode.STANDBY
