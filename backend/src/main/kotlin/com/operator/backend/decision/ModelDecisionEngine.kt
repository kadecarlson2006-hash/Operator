package com.operator.backend.decision

import com.operator.backend.ai.ProviderError
import com.operator.backend.usage.SpendLimitException
import com.operator.backend.ai.AIProviderException
import com.operator.backend.ai.ContextAssembler
import com.operator.backend.ai.FollowUp
import com.operator.backend.ai.NeedsCurrentInformation
import com.operator.backend.ai.OpenRouterCall
import com.operator.backend.ai.WebSearchOptions
import com.operator.backend.ai.LocalClock
import com.operator.backend.ai.PersonalQuestion
import com.operator.backend.ai.PromptLibrary
import com.operator.backend.ai.QueryNeedsRewrite
import com.operator.backend.ai.generateWith
import com.operator.backend.memory.MemoryRetrievalEngine
import com.operator.backend.memory.RetrievalResult
import com.operator.backend.memory.RetrievalTrigger
import com.operator.backend.weather.Places
import com.operator.backend.weather.WeatherQuestion
import com.operator.backend.weather.WeatherReport
import com.operator.backend.weather.WeatherService
import com.operator.backend.weather.Whereabouts
import com.operator.core.ai.AIProvider
import com.operator.core.ai.AIRequest
import com.operator.core.ai.AIResponse
import com.operator.core.config.OperatorConfig
import com.operator.core.decision.AsksForMore
import com.operator.core.decision.ConversationPolicy
import com.operator.core.decision.DecisionRequest
import com.operator.core.decision.DecisionTrigger
import com.operator.core.decision.ResponseCategory
import com.operator.core.decision.ResponseDecision
import com.operator.core.decision.ResponseDecisionEngine
import com.operator.core.wake.WakeWord
import com.operator.core.tts.SpeakableText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

/** What the decision model is asked to return. Everything is optional: a bad reply becomes silence. */
@Serializable
internal data class DecisionJson(
    @SerialName("shouldSpeak") val shouldSpeak: Boolean = false,
    val category: String? = null,
    val confidence: Float = 0f,
    val urgency: Float = 0f,
    val relevance: Float = 0f,
    val response: String? = null,
    @SerialName("reasonCode") val reasonCode: String? = null,
)

class DecisionModelNotConfiguredException :
    IllegalStateException("no decision model configured; set ${OperatorConfig.Keys.DECISION_MODEL_ID}")

/**
 * The decision stage (Milestone 12): local rules first, then a model, then the local rules again.
 *
 * The ordering is the point. [policy] can refuse before anything is spent, so an ambient moment in
 * a quiet mode, too soon after the last comment, or over the five-minute cap never becomes a paid
 * call. Only what survives that is put to the model, and whatever the model answers is reviewed by
 * the same rules before Operator is allowed to say it.
 *
 * A model that cannot be reached, cannot be parsed, or contradicts itself produces silence. That
 * is the correct failure mode here and needs no special handling: silence is the expected outcome
 * anyway (ADR-009).
 */
class ModelDecisionEngine(
    private val provider: AIProvider,
    private val policy: ConversationPolicy,
    private val prompts: PromptLibrary,
    private val config: OperatorConfig,
    private val retrieval: MemoryRetrievalEngine? = null,
    /**
     * Supplies the remarks the user has recently marked unwanted (Milestone 14). A function rather
     * than a list because the engine outlives any one decision, and a snapshot taken at
     * construction would go stale the moment somebody gave feedback.
     */
    private val unwantedComments: () -> List<String> = ::emptyList,
    /** Live search for invited questions only (ADR-052). Null disables it entirely. */
    private val webSearch: WebSearchOptions? = null,
    /** Whether today's money still stretches to a search. An answer without one costs far less. */
    private val affordsSearch: () -> Boolean = { true },
    /** The official forecast, asked before the web is (ADR-058). */
    private val weather: WeatherService? = null,
    private val promptVersion: String = DEFAULT_PROMPT_VERSION,
    private val clock: () -> Long = System::currentTimeMillis,
    /**
     * Where "today" is. The backend runs beside the user, so its zone is theirs. UTC made a
     * weather question asked at 11pm on a Thursday in Kansas come back with Friday's forecast.
     */
    private val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
) : ResponseDecisionEngine {

    private val log = LoggerFactory.getLogger("operator-decision")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    /** Diagnostics for the last call, so the app can show what happened without guessing. */
    @Volatile
    var lastOutcome: DecisionOutcome = DecisionOutcome()
        private set

    /** A decision together with how it was reached. */
    data class Result(val decision: ResponseDecision, val outcome: DecisionOutcome)

    override suspend fun decide(request: DecisionRequest): ResponseDecision = decideWithOutcome(request).decision

    /**
     * Returns the outcome with the decision it belongs to. [lastOutcome] alone was read by the
     * route after the call, so two overlapping questions could report each other's.
     */
    suspend fun decideWithOutcome(request: DecisionRequest): Result {
        val notes = Notes()
        val result = run(request, notes).let { it.copy(outcome = it.outcome.copy(fromMemory = tells(request.question, it.decision.response, notes.memories?.run { memories.map { m -> m.memory.content } + people.map { p -> p.name } }.orEmpty()))) }
        lastOutcome = result.outcome
        return result
    }

    /** The weather question that "Which town do you mean?" was asked about. */
    private var townWanted: Pair<String, Long>? = null

    /**
     * The question again with the town in it, when [said] answers "Which town do you mean?". Null when
     * that was not asked lately, or this is no town.
     */
    fun withTown(said: String): String? {
        val (question, until) = townWanted ?: return null
        val town = Places.reply(said, weather?.home)?.takeIf { clock() <= until } ?: return null
        townWanted = null
        return "${question.trimEnd('?', '.', '!', ' ')} in $town"
    }

    /**
     * Whether an answer may give away something the user had remembered. Memories are looked up for most questions and say nothing in
     * most answers, so it is not enough that there were some: a word of one has to be in the question or the answer, or the question
     * has to be about the user.
     */
    internal fun tells(question: String?, answer: String?, memories: List<String>): Boolean {
        if (question == null || answer == null || memories.isEmpty()) return false
        if (ABOUT_ME.containsMatchIn(question)) return true
        fun words(text: String) = WORDS.findAll(text.lowercase()).map { it.value }.filter { it !in COMMON }.toSet()
        return words("$question $answer").any(memories.flatMap(::words).toSet()::contains)
    }

    private suspend fun run(request: DecisionRequest, notes: Notes): Result {
        val startedAt = clock()
        val first = attempt(request, startedAt, notes, search = false)
        val asksForSearch = first.decision.reasonCode.orEmpty().trim().replace(' ', '_').equals(NEEDS_SEARCH, ignoreCase = true)
        if (!asksForSearch || notes.searched || !maySearch(request)) return first
        // Too late for a search to finish: it would cost money and end in the same apology.
        if (config.answerDeadlineMillis - (clock() - startedAt) < SEARCH_NEEDS_MILLIS) {
            return first.copy(decision = ResponseDecision.silence("MODEL_UNAVAILABLE"), outcome = first.outcome.copy(reasonCode = "MODEL_UNAVAILABLE"))
        }
        // The word list missed it and the model knew it did not know. Once only: with results in
        // hand it is not offered the choice again.
        val second = attempt(request, startedAt, notes, search = true)
        return second.copy(outcome = second.outcome.copy(retrievalMillis = first.outcome.retrievalMillis + second.outcome.retrievalMillis))
    }

    private val ABOUT_ME = Regex("""\b(?:my|mine|our|ours|we|i)\b""", RegexOption.IGNORE_CASE)
    private val WORDS = Regex("""\d+|\p{L}{3,}""")
    private val COMMON = ("the and for are was were has have had his her hers him she they them their you your not but with from that this these those what who when where why how which " +
        "can could will would should did does done its into out about there here than then just also very one all any some more most tell say said get got").split(' ').toSet()

    /** What the first look leaves for the second. */
    private class Notes(var searched: Boolean = false, var memories: RetrievalResult? = null)

    /** Asked for by the user, search is on, and it is not about their private life. */
    private fun maySearch(request: DecisionRequest): Boolean =
        request.trigger != DecisionTrigger.AMBIENT && webSearch != null && affordsSearch() && question(request)?.let { !PersonalQuestion.neverSearch(it) } == true

    /** [search] is the second look, after the model said it needed one. */
    private suspend fun attempt(request: DecisionRequest, startedAt: Long, notes: Notes, search: Boolean): Result {
        if (!search) policy.gate(request)?.let { reason ->
            return Result(
                ResponseDecision.silence(reason),
                DecisionOutcome(gatedLocally = true, modelCalled = false, reasonCode = reason),
            )
        }

        val modelId = config.decisionModelId?.takeIf { it.isNotBlank() }
            ?: config.fastModelId?.takeIf { it.isNotBlank() }
            ?: throw DecisionModelNotConfiguredException()

        // OpenRouter's fallback, for the rewrite and the decision alike. Live, the decision model
        // was rate-limited upstream on 3 of 8 calls in ten minutes, and each time a direct
        // question would have gone unanswered. Configured rather than defaulted to the fast model,
        // which leaked its reasoning into the reply when tried as a decision model.
        val fallbacks = config.decisionFallbackModelIds.filter { it != modelId }

        // Recorded before the call, not after: a call that fails still cost a round trip, and a
        // provider that is timing out is exactly when an unbudgeted retry loop would hurt most.
        policy.recordDecision(startedAt)

        // Timed separately: retrieval embeds the transcript before searching, so it is a whole
        // provider round trip of its own. A single total hides which of the three calls on this
        // path - embed, model, search - is the slow one.
        // Live search when the user actually asked and the question concerns the present
        // (ADR-052). Spoken questions arrive here, not on the answer path, so without this
        // "Operator, what is the weather in Salina today" could never be answered with current
        // information however the search settings were configured. Ambient moments never search:
        // they run on every lull, and the question there is whether to speak, not what is true.
        //
        // Decided before retrieval, because it also decides whether retrieval is worth doing.
        //
        // Judged on the question itself rather than the whole window, for the same reason the
        // question is what goes in the user message: that is the text search builds its query
        // from. Judging the window let a "now" or a "still" from four lines back switch search on
        // for a question that did not need it - seconds of wait and four times the cost, spent
        // looking up something nobody asked.
        val invited = request.trigger != DecisionTrigger.AMBIENT
        val asked = question(request)
        // The exchange a follow-up continues: "what about tomorrow" is about the weather only
        // because the line before it was.
        val continued = asked?.takeIf { invited && (FollowUp.leansOnContext(it) || FollowUp.leansOnContext(Places.OPENING.replace(it, ""))) }?.let { earlierLines(request, it) }
        val rewriteStartedAt = clock()
        val report = if (invited && asked != null && !search) {
            try {
                officialForecast(request, asked, continued)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Such as a damaged list of towns. The web still knows the weather.
                log.warn("No official forecast: {}", e::class.simpleName)
                null
            }
        } else {
            null
        }
        // Asked in fixed words and not by the model, so that it is known what was asked.
        if (report === ASK_WHICH) {
            townWanted = asked!! to clock() + TOWN_WANTED_MILLIS
            return Result(
                ResponseDecision(shouldSpeak = true, category = ResponseCategory.DIRECT_REQUEST, response = "Which town do you mean?", confidence = 1f, urgency = 0f, relevance = 1f, reasonCode = WHICH_TOWN),
                DecisionOutcome(reasonCode = WHICH_TOWN, latencyMillis = clock() - startedAt),
            )
        }
        // A question about the user's own life looks in memory first; if that is no help the model
        // can still ask for a search, except where the web could not possibly know.
        val searched = search || report == null && maySearch(request) && (
            WeatherQuestion.judge(asked.orEmpty()) || !PersonalQuestion.judge(asked.orEmpty()) && (
                NeedsCurrentInformation.judge(asked.orEmpty()) || continued?.lines()?.any { NeedsCurrentInformation.judge(it) } == true
                )
            )
        notes.searched = searched
        // Only when it can
        // help: a plain question is already a good query, and the rewrite is a whole round trip
        // spent before the search can start (see QueryNeedsRewrite).
        val searchQuery = if (searched && config.searchQueryRewrite && (!search || config.answerDeadlineMillis - (clock() - startedAt) > REWRITE_NEEDS_MILLIS)) {
            asked
                ?.takeIf { continued != null || QueryNeedsRewrite.judge(it) }
                ?.let { rewriteForSearch(request, it, modelId, fallbacks, continued) }
        } else {
            null
        }
        val rewriteMillis = clock() - rewriteStartedAt
        val plugin = if (searched) webSearch else null

        val retrievalStartedAt = clock()
        // Skipped when live search is about to run. A question about today's weather or this
        // season's roster is about the world, not about anything the user stored, so embedding the
        // transcript to search memory is a whole provider round trip spent on nothing - and it is
        // spent on precisely the questions where latency is most visible, because search is
        // already adding seconds of its own.
        //
        // The trade is real: "what did I say about the Rams game" would want both. Search is the
        // better bet there, since the memory would have to have been stored deliberately.
        val retrieved = if (search) notes.memories else retrieval?.takeUnless { searched || report != null }?.let {
            // Capped, because this comes out of the same budget and an answer without a memory beats
            // an apology with one.
            try { withTimeoutOrNull(RETRIEVAL_MILLIS) {
                // A question looks up what it asks about, and may be answered from private memories;
                // a moment nobody asked about looks at the conversation, and may not (ADR-026).
                if (invited && !request.named) {
                    null
                } else if (request.trigger == DecisionTrigger.DIRECT_ADDRESS && asked != null) {
                    // Pressing for a remark is not asking about what the room said last, so that gets no private memories.
                    it.retrieve(asked, mode = request.mode, trigger = RetrievalTrigger.DIRECT_REQUEST)
                } else {
                    it.retrieve(request.recentTranscript, mode = request.mode, trigger = RetrievalTrigger.AMBIENT)
                }
            } } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.warn("Memory retrieval failed during decision, continuing without it: {}", ProviderError.forLog(e.message))
                null
            }
        }
        notes.memories = retrieved
        val retrievalMillis = clock() - retrievalStartedAt

        val systemPrompt = listOfNotNull(
            prompts.load(promptVersion),
            ContextAssembler.build(
                mode = request.mode,
                wit = request.wit,
                retrieval = retrieved,
                trigger = if (invited) RetrievalTrigger.DIRECT_REQUEST else RetrievalTrigger.AMBIENT,
                rollingTranscript = heardLately(request).ifBlank { null },
                recentOperatorComments = request.recentComments,
                unwantedComments = unwantedComments(),
            ),
        ).joinToString("\n\n")
            // When searching, the framing lives here instead of the user message: search builds its
            // query from the last user turn, and must see only what was asked (see userContentFor).
            .let {
                if (!searched) {
                    // Set apart by its heading, so the rule about data not being orders applies to it.
                    when {
                        report != null -> it + "\n\nLIVE DATA\n" + report.text
                        invited && webSearch != null && !affordsSearch() -> it + "\n\n" + NO_SEARCH_LEFT
                        else -> it
                    }.let { known -> if (invited && !request.named && retrieval != null) known + "\n\n" + NAME_FOR_MEMORY else known }
                } else {
                    // When the query was rewritten the model must still answer what was said, so
                    // that goes here; the user message is then the query, for the search to use.
                    val said = searchQuery?.let { asked }
                    it + "\n\n" + framingFor(request, question = said, inSystemPrompt = true)
                }
            }

        val modelStartedAt = clock()
        // Offered with a forecast in hand too: what looked like weather may have been a team called the Storm.
        val mayAsk = !searched && maySearch(request)
        fun ask(model: String) = AIRequest(
            modelId = model,
            systemPrompt = systemPrompt,
            userContent = userContentFor(request, searched, searchQuery, mayAsk = mayAsk),
            maxOutputTokens = MAX_OUTPUT_TOKENS,
            // With search results in hand the answer is mostly reading them back, and on
            // a reasoning model the thinking is the largest part of the wait that is ours
            // to cut. Separately configurable so accuracy can be traded back.
            reasoningEffort = if (searched || report != null) config.searchReasoningEffort else config.decisionReasoningEffort,
            temperature = DECISION_TEMPERATURE,
        )
        // One budget for the whole answer. Rewrite, first model and fallback each had their own
        // minute, so the backend could work for two after the phone had given up on it.
        val whole = config.answerDeadlineMillis - (clock() - startedAt)
        val left = whole.coerceAtLeast(MIN_ATTEMPT_MILLIS)
        // A first look that may end in a search brings the fallback in sooner, to leave time for one.
        // It is not cut off: an answer that arrives late is still an answer.
        val prompt = if (mayAsk) maxOf(left - SEARCH_RESERVE_MILLIS, left / 2) else left
        val answer = try {
            withTimeoutOrNull(left) {
                answerFrom(
                    fallback = fallbacks.firstOrNull(),
                    patienceMillis = (prompt - FALLBACK_RESERVE_MILLIS).coerceAtLeast(prompt / 2),
                    first = { provider.generateWith(OpenRouterCall(fallbacks, plugin, json = true), ask(modelId)) },
                    second = { provider.generateWith(OpenRouterCall(webSearch = plugin, json = true), ask(it)) },
                )
            } ?: throw AIProviderException("no answer in time", retryable = true)
        } catch (e: SpendLimitException) {
            return Result(ResponseDecision.silence(SPEND_LIMIT), DecisionOutcome(reasonCode = SPEND_LIMIT, latencyMillis = clock() - startedAt))
        } catch (e: AIProviderException) {
            log.warn("Decision model unavailable, staying silent (searched={}, after {} ms): {}", searched, clock() - modelStartedAt, ProviderError.forLog(e.message))
            // Report what was attempted even though it failed. Leaving these at zero made a failed
            // search indistinguishable from a question the gate never searched for, which is the
            // one distinction a live test of search has to be able to see.
            return Result(ResponseDecision.silence("MODEL_UNAVAILABLE"), DecisionOutcome(
                modelCalled = true, modelId = modelId, reasonCode = "MODEL_UNAVAILABLE", latencyMillis = clock() - startedAt,
                searched = searched, retrievalMillis = retrievalMillis, modelMillis = clock() - modelStartedAt,
                rewriteMillis = rewriteMillis,
            ))
        }
        val raw = answer.text
        // Which model actually answered: the fallback when the decision model was unavailable.
        val answeredBy = answer.modelId

        // Spoken, so never read out a citation or a URL - live search adds them to every answer.
        val parsed = (parse(raw) ?: proseAnswer(raw, request))
            ?.let { d -> d.copy(response = d.response?.let(SpeakableText::clean)) }
        if (parsed == null) {
            return Result(ResponseDecision.silence("UNREADABLE_DECISION"), DecisionOutcome(
                modelCalled = true, modelId = answeredBy, reasonCode = "UNREADABLE_DECISION", latencyMillis = clock() - startedAt,
                searched = searched, retrievalMillis = retrievalMillis, modelMillis = clock() - modelStartedAt,
                rewriteMillis = rewriteMillis,
            ))
        }

        // Which town is not left to the model to mention: a wrong guess about the place has to be heard.
        val reviewed = policy.review(parsed, request).let { r ->
            // Nobody who used the name is left without a word.
            if (!r.shouldSpeak && request.named && r.reasonCode == NOT_A_REPLY) r.copy(reasonCode = "NO_ANSWER") else r
        }.let { r ->
            val said = r.response
            // A town may be called Normal or Mobile, so as a name and not as a word. No forecast, no town.
            val town = report?.takeIf { it.place.isNotEmpty() }?.assumed?.takeIf { r.shouldSpeak && said != null && !names(said, it) }
            if (town == null) r else r.copy(response = "In $town: $said")
        }
        if (reviewed.shouldSpeak) policy.recordSpoken(clock())

        val outcome = DecisionOutcome(
            modelCalled = true,
            modelId = answeredBy,
            reasonCode = reviewed.reasonCode,
            suppressedAfterModel = parsed.shouldSpeak && !reviewed.shouldSpeak,
            latencyMillis = clock() - startedAt,
            searched = searched || report?.place?.isNotEmpty() == true,
            liveSource = report?.takeIf { it.place.isNotEmpty() }?.let { "National Weather Service" },
            retrievalMillis = retrievalMillis,
            modelMillis = clock() - modelStartedAt,
            rewriteMillis = rewriteMillis,
        )
        // Where the wait went, without anything that was said: the one line to read when asking
        // why an answer was slow.
        log.info(
            "Decided in {} ms: rewrite {} ms, memory {} ms, model {} ms (searched={}, rewritten={})",
            outcome.latencyMillis, rewriteMillis, retrievalMillis, outcome.modelMillis, searched, searchQuery != null,
        )
        return Result(reviewed, outcome)
    }

    /**
     * The first model's answer, or the fallback's when that one fails or is slow.
     *
     * OpenRouter's own fallback only covers a request that fails outright. Live, Azure also failed
     * mid-answer - a 200 whose one choice had finish_reason "error" - on 1 of 8 searched questions.
     *
     * A slow first model is joined by the fallback rather than cut off: searched answers have
     * taken 8.4 s, and cancelling one at 7.8 s threw away an answer that was about to arrive.
     */
    private suspend fun answerFrom(
        fallback: String?,
        patienceMillis: Long,
        first: suspend () -> AIResponse,
        second: suspend (String) -> AIResponse,
    ): AIResponse = coroutineScope {
        suspend fun attempt(call: suspend () -> AIResponse): kotlin.Result<AIResponse> =
            try { kotlin.Result.success(call()) } catch (e: AIProviderException) { kotlin.Result.failure(e) }

        if (fallback == null) return@coroutineScope first()
        val waiting = mutableListOf(async { attempt(first) })
        val early = withTimeoutOrNull(patienceMillis) { waiting[0].await() }
        early?.onSuccess { return@coroutineScope it }
        early?.let { waiting.clear() }
        log.warn("Decision model {}, asking {}", early?.exceptionOrNull()?.let { ProviderError.forLog(it.message) } ?: "is slow", fallback)
        waiting += async { attempt { second(fallback) } }

        var failure: Throwable? = null
        while (waiting.isNotEmpty()) {
            val (done, result) = select { waiting.forEach { w -> w.onAwait { w to it } } }
            waiting -= done
            result.onSuccess { answer ->
                waiting.forEach { it.cancel() }
                return@coroutineScope answer
            }.onFailure { failure = it }
        }
        throw checkNotNull(failure)
    }

    /**
     * Turns what was said into something a search engine can use.
     *
     * People talk to Operator in shorthand. Live, "did you see the rams aaron donald isn't
     * traveling to AUS with the rest of the team" searched twice and found nothing - the second
     * time reading AUS as Austin, the airport - although ESPN had reported exactly that: Donald
     * stayed home from the Melbourne opener. The words that suit a friend do not suit a search box.
     *
     * One extra call to the decision model, with minimal reasoning and no search, before the
     * searched one. Any failure, or an answer that does not look like a query, falls back to the
     * words as spoken: a worse search is better than none. The query is not logged - it is
     * transcript, and transcript logging is minimal by default.
     */
    private suspend fun rewriteForSearch(request: DecisionRequest, asked: String, modelId: String, fallbacks: List<String>, continued: String?): String? {
        val startedAt = clock()
        // Capped: past this the rewrite has cost more than it can save, and the words as spoken
        // are searched instead of waiting for it. Too tight a cap is worse than none - it pays
        // the wait and still searches the shorthand (see searchRewriteTimeoutMillis).
        val raw = try {
            withTimeoutOrNull(config.searchRewriteTimeoutMillis) {
                // No search here: this writes the query the searched call will use.
                provider.generateWith(
                    OpenRouterCall(fallbacks),
                    AIRequest(
                        modelId = modelId,
                        systemPrompt = SEARCH_QUERY_PROMPT.replace("{today}", today(request)),
                        userContent = if (continued == null) asked else "Earlier:\n$continued\n\nSaid now:\n$asked",
                        maxOutputTokens = SEARCH_QUERY_MAX_TOKENS,
                        reasoningEffort = "minimal",
                    ),
                ).text
            }
        } catch (e: AIProviderException) {
            log.warn("Search query rewrite failed after {} ms, searching on the words as spoken: {}", clock() - startedAt, ProviderError.forLog(e.message))
            return null
        }
        if (raw == null) {
            log.info("Search query rewrite passed {} ms, searching on the words as spoken", config.searchRewriteTimeoutMillis)
            return null
        }
        val query = raw.lineSequence().map { it.trim().trim('"', '\'', '`').trim() }.firstOrNull { it.isNotEmpty() }
            ?.takeIf { it.length in 3..SEARCH_QUERY_MAX_CHARS && !it.startsWith("{") }
        log.info("Search query rewritten in {} ms ({})", clock() - startedAt, if (query != null) "used" else "unusable, using the words as spoken")
        return query
    }

    /**
     * The forecast, when that is what was asked. A follow-up belongs to the latest thing that was
     * about something current: "what about tomorrow" after a score is not about the weather.
     */
    private suspend fun officialForecast(request: DecisionRequest, asked: String, continued: String?): WeatherReport? {
        val service = weather ?: return null
        // Only what Operator was asked: a voice across the room talking about Phoenix has not moved the user there.
        val earlier = continued?.let(::askedBefore).orEmpty().map { WakeWord.stripAddress(it) }
        val direct = WeatherQuestion.judge(asked)
        if (!direct) {
            if (NeedsCurrentInformation.judge(asked) && !TIME_ONLY.containsMatchIn(asked)) return null
            val topic = earlier.lastOrNull { WeatherQuestion.judge(it) || NeedsCurrentInformation.judge(it) } ?: return null
            if (!WeatherQuestion.judge(topic)) return null
        }
        val named = Places.find(asked, service.home, followUp = !direct)
        // "Why?" and "what about the Chiefs" follow a forecast without being about one.
        if (!direct && named == Whereabouts.Unsaid && !WeatherQuestion.asksWhen(asked)) return null
        val where = named.takeIf { it != Whereabouts.Unsaid }
            ?: earlier.filter { WeatherQuestion.judge(it) }.asReversed().map { Places.find(it, service.home) }.firstOrNull { it != Whereabouts.Unsaid }
        // "At my mom's house" is not for the web to know, and not for Operator to guess.
        if (where == Whereabouts.Elsewhere) return if (direct && PersonalQuestion.neverSearch(asked)) ASK_WHICH else null
        val town = (where as? Whereabouts.In)?.town ?: service.home
            ?: return ASK_WHICH
        val report = service.forecast(town, warningsAsked = WARNINGS.containsMatchIn(asked)) ?: return null
        // "At the lake of the ozarks", and home was assumed. Said out loud, a wrong guess costs one more question instead of an umbrella.
        return if (where == null && WeatherQuestion.saysSomewhere(asked)) report.copy(text = report.text + "\n" + ASSUMED, assumed = town.name) else report
    }

    /** The lines before the question that were put to Operator: by name, or because it answered them. */
    private fun askedBefore(lines: String): List<String> = lines.lines().let { all ->
        all.filterIndexed { i, line ->
            !line.startsWith(OPERATOR_LINE) && (WakeWord.stripAddress(line) != line.substringAfter(": ") || all.getOrNull(i + 1)?.startsWith(OPERATOR_LINE) == true)
        }
    }

    /** Today's date where the user is, spelled out so "today" and "tonight" resolve correctly. */
    private fun today(request: DecisionRequest): String = LocalClock.now(request.timeZone, LocalClock.DATE, clock(), zone)

    /** The date and the hour: at 11pm "today's weather" means what is left of it, which is tonight. */
    private fun now(request: DecisionRequest): String = LocalClock.now(request.timeZone, LocalClock.DATE_AND_TIME, clock(), zone)

    /**
     * The user message. When searching it is the question and nothing else.
     *
     * OpenRouter's web search builds its query from the last user turn. It used to read
     * "Trigger: DIRECT_ADDRESS / Operator was addressed directly. Answer the question. / What was
     * said to you: ... / Decide now. Reply with the JSON object only." - and live, a forgiving
     * query survived that (the Salina forecast came back right) while a specific news story did
     * not: "did you see the rams aaron donald isn't traveling to AUS" searched and found nothing,
     * although ESPN had reported exactly that. The framing still reaches the model, from the end
     * of the system prompt; it just no longer reaches the search engine.
     */
    private fun userContentFor(request: DecisionRequest, searched: Boolean, searchQuery: String? = null, mayAsk: Boolean = false): String {
        val asked = question(request)
        if (searched && asked != null) return searchQuery ?: asked
        return framingFor(request, question = asked, mayAsk = mayAsk)
    }

    /** Who asked and what to do about it, and - when not searching - what was said. */
    private fun framingFor(request: DecisionRequest, question: String? = null, inSystemPrompt: Boolean = false, mayAsk: Boolean = false): String = buildString {
        appendLine("Trigger: ${request.trigger.name}")
        when (request.trigger) {
            // "if you have anything worth saying" read as permission to decline, and the model
            // took it: a live session got silence on a plain question it could certainly answer.
            DecisionTrigger.COMMENT_NOW -> appendLine("The user pressed COMMENT NOW. They have asked to hear from you. Answer them unless you genuinely do not know or it would be harmful.")
            DecisionTrigger.DIRECT_ADDRESS -> appendLine(if (request.named) "Operator was addressed directly. Answer the question." else UNNAMED)
            DecisionTrigger.AMBIENT -> appendLine("Nobody asked. Say nothing unless it clearly earns its place.")
        }

        // The thing actually said, in the user message rather than only inside the system prompt.
        // Two reasons. The model reads the last user turn as the request, and web search builds
        // its query from it - a user message reading only "Trigger: DIRECT_ADDRESS ... Decide now"
        // gives the search nothing to look for, so search would be enabled and useless.
        question?.let { asked ->
            appendLine()
            appendLine(if (request.trigger == DecisionTrigger.AMBIENT) "Last thing said:" else "What was said to you:")
            appendLine(asked)
        }

        appendLine()
        // Always, not only when searching: "what time is it" and "how many days until Christmas"
        // search nothing, and without this the model had no clock to answer from.
        if (!inSystemPrompt) appendLine("It is ${now(request)} where the user is.")
        if (inSystemPrompt) {
            // Search results carry their own dates and the model has no clock; without this it
            // took "today" from whichever forecast day the results happened to lead with. Knowing
            // the hour was not enough on its own: at 11pm Thursday it still called Friday "today".
            appendLine("It is ${now(request)} where the user is. Name days relative to that: late in the evening, today's weather is tonight's, and the next day is tomorrow.")
            appendLine(
                if (question != null) {
                    "The user message is a web search query Operator wrote from what was said; the user never saw it, so never correct it. Answer what was said, from the search results."
                } else {
                    "The user message is exactly what was said to you."
                },
            )
            // Said again here, last, because the system prompt's rule was not enough: live, 3 Rams
            // runs in 16 "corrected" the user - twice from memory ("Donald retired in 2024"), once
            // from a report four days older than the one that mattered.
            appendLine("Search results are newer than anything you remember: never contradict them, or what was said, from memory, and when they disagree the newest report wins.")
        }
        if (mayAsk) appendLine("If the answer depends on something current that you were not given, or live data you were given is not about what was asked, do not guess: set shouldSpeak false and reasonCode $NEEDS_SEARCH, and it will be looked up.")
        // The same rule the reply is cut by, so that what is cut is not what mattered.
        if (request.trigger != DecisionTrigger.AMBIENT) {
            appendLine(
                if (question(request)?.let(AsksForMore::judge) == true) "They want the longer answer: up to ${AsksForMore.SENTENCES_WHEN_ASKED} spoken sentences, adding to what you already said and not repeating it."
                else "At most ${AsksForMore.SENTENCES} sentences. Anything after that is cut off.",
            )
        }
        appendLine("Decide now. Reply with the JSON object only.")
    }

    /**
     * What was actually asked: what the phone says was asked, or else the most recent line of the
     * window without its speaker prefix; either way without the wake word. One definition, used both to decide whether to search and as the user
     * message - so the gate can never switch search on for text the search will not see.
     */
    private fun question(request: DecisionRequest): String? =
        request.question?.trim()?.takeIf { it.isNotEmpty() } // The phone has already taken the name off.
            ?: latestLine(request.recentTranscript)?.let { WakeWord.stripAddress(it) }?.takeIf { it.isNotBlank() }

    /** The last few lines before the question, or null when there are none. */
    private fun earlierLines(request: DecisionRequest, asked: String): String? {
        val talk = conversationLines(request)
        val room = request.recentTranscript.lines().map { it.trim() }.filter { it.isNotEmpty() }.dropLastWhile { WakeWord.stripAddress(it) == asked }
        // The exchange goes last, next to the question that leans on it, however much the room has said since.
        return (room.filterNot { it.isOneOf(talk) }.takeLast(FOLLOW_UP_LINES) + talk).joinToString("\n").ifBlank { null }
    }

    private fun conversationLines(request: DecisionRequest): List<String> = request.conversation.lines().filter { it.isNotBlank() }

    private fun String.isOneOf(lines: List<String>) = lines.any { WakeWord.stripAddress(it) == WakeWord.stripAddress(this) }

    /** The window, after whatever was said to and by Operator before it began. */
    private fun heardLately(request: DecisionRequest): String {
        val window = request.recentTranscript.lines()
        return (conversationLines(request).filterNot { it.isOneOf(window) } + window).joinToString("\n")
    }

    /** The most recent line of the rolling window, speaker prefix and all. */
    private fun latestLine(transcript: String): String? =
        transcript.lineSequence().map { it.trim() }.lastOrNull { it.isNotEmpty() }

    /**
     * A plain-prose reply to a question the user asked, taken as the answer.
     *
     * With search on, the model sometimes forgets the JSON contract and just answers: live, two
     * Rams runs in eight replied "Yes - ESPN reported on September 8, 2026, that Aaron Donald would
     * not travel with the Rams to Melbourne ..." and were thrown away as unreadable, so a correct
     * answer to a direct question became silence. Invited only - nobody asked for an ambient
     * remark, and there silence is the right reading of a reply that broke the contract. A reply
     * containing a brace is a broken JSON object, never read aloud.
     */
    private fun proseAnswer(raw: String, request: DecisionRequest): ResponseDecision? {
        if (request.trigger == DecisionTrigger.AMBIENT) return null
        val text = salvagedResponse(raw)
            ?: raw.trim().takeIf { it.isNotEmpty() && '{' !in it && !THINKING_ALOUD.containsMatchIn(it) }
            ?: return null
        return ResponseDecision(
            shouldSpeak = true,
            category = ResponseCategory.DIRECT_REQUEST,
            confidence = 0f,
            urgency = 0f,
            relevance = 0f,
            response = text,
            reasonCode = "PROSE_REPLY",
        )
    }

    /** The words meant to be spoken, from an object that was cut off or doubled and will not parse. */
    private fun salvagedResponse(raw: String): String? {
        // It may have been about to say nothing, and said why.
        if (CHOSE_SILENCE.containsMatchIn(raw)) return null
        val opening = SPOKEN_FIELD.find(raw) ?: return null
        // By hand: a pattern for "anything up to the closing quote" recurses once a character, and
        // overflowed the stack on exactly the long answers this exists for.
        var end = opening.range.last + 1
        while (end < raw.length && raw[end] != '"') end += if (raw[end] == '\\') 2 else 1
        if (end >= raw.length) return null
        val quoted = raw.substring(opening.range.last + 1, end)
        return runCatching { json.decodeFromString<String>("\"$quoted\"") }.getOrNull()?.trim()
            ?.takeIf { it.isNotEmpty() && !THINKING_ALOUD.containsMatchIn(it) }
    }

    /**
     * Turns the model's reply into a decision, or null when it cannot be read.
     *
     * A reply claiming `shouldSpeak` with no text is not an error to propagate: it is simply
     * silence, and has to be converted here because [ResponseDecision] refuses to hold that state.
     */
    private fun parse(raw: String): ResponseDecision? {
        val body = extractJsonObject(raw) ?: return null
        val decoded = runCatching { json.decodeFromString(DecisionJson.serializer(), body) }.getOrNull() ?: return null

        val text = decoded.response?.trim()
        val category = ResponseCategory.entries.firstOrNull { it.name.equals(decoded.category, ignoreCase = true) }
            ?: if (decoded.shouldSpeak) ResponseCategory.USEFUL_CONTEXT else ResponseCategory.NO_RESPONSE

        if (!decoded.shouldSpeak || text.isNullOrBlank()) {
            // Keep what the model reported. These are the only numbers that say how near it came
            // to speaking, which is what makes the floors tunable at all (risk 44, risk 50).
            return ResponseDecision.silence(
                reasonCode = decoded.reasonCode?.takeIf { it.isNotBlank() } ?: "MODEL_CHOSE_SILENCE",
                confidence = decoded.confidence.coerceIn(0f, 1f),
                relevance = decoded.relevance.coerceIn(0f, 1f),
                urgency = decoded.urgency.coerceIn(0f, 1f),
            )
        }

        return ResponseDecision(
            shouldSpeak = true,
            category = category,
            confidence = decoded.confidence.coerceIn(0f, 1f),
            urgency = decoded.urgency.coerceIn(0f, 1f),
            relevance = decoded.relevance.coerceIn(0f, 1f),
            response = text,
            reasonCode = decoded.reasonCode?.takeIf { it.isNotBlank() } ?: category.name,
        )
    }

    /** Models wrap JSON in prose or fences more often than they should. Take the outermost object. */
    private fun extractJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else null
    }

    companion object {
        const val DEFAULT_PROMPT_VERSION = "operator-decision-v2"

        /** How the model says it would have to look something up. */
        const val NEEDS_SEARCH = "NEEDS_SEARCH"

        /** "What about tomorrow": current, and still a follow-up. */
        private val TIME_ONLY = Regex("""^(and |so |but )?(what|how) about |^and (today|tonight|tomorrow|this|on)\b""", RegexOption.IGNORE_CASE)
        // Room for a reasoning model to think and then answer. 300 was sized for the answer
        // alone - a sentence or two of JSON - and a reasoning model spent all of it thinking on
        // the first live weather question, returning nothing. Output is billed as used, so the
        // headroom costs nothing unless it is needed.
        private const val MAX_OUTPUT_TOKENS = 1_500

        /** Low: this follows a contract and reads back facts. At 0.7 one live reply in four broke it. */
        private const val DECISION_TEMPERATURE = 0.3

        /** What the first model leaves for the fallback to join it with. */
        private const val FALLBACK_RESERVE_MILLIS = 5_000L
        const val SPEND_LIMIT = "SPEND_LIMIT"
        /** A bystander must not be able to ask what the user has told Operator. */
        private const val NAME_FOR_MEMORY = "This was asked without your name, so you have not been shown anything the user told you to remember. If it needs that, say only that they should ask again with your name."
        const val WHICH_TOWN = "WHICH_TOWN"
        /** The phone plays nothing for it, where any other silence is owned up to. */
        const val NOT_A_REPLY = "NOT_A_REPLY"
        private const val UNNAMED = "This came without your name, though most likely meant for you. Answer it as a question to you. Only if it is plainly said to " +
            "somebody else in the room, like \"can you pass the salt, Dana\", set shouldSpeak false and reasonCode $NOT_A_REPLY."

        /** As a name, and not the word: "Normal highs near 79" does not say the town of Normal. */
        private fun names(said: String, town: String): Boolean = Regex.escape(town).let { t ->
            Regex("\\b(?:[Ii]n|[Ff]or|[Aa]t|[Aa]round|[Nn]ear|[Oo]ver|[Aa]cross) $t\\b|\\b$t(?:[,:]|['’]s\\b| (?:is|will|has|gets|looks|can|should|stays)\\b)").containsMatchIn(said)
        }
        private const val ASSUMED = "The user mentioned a place that was not recognised, so this is for their home town."
        private val ASK_WHICH = WeatherReport("", "")
        private const val TOWN_WANTED_MILLIS = 60_000L
        private const val SEARCH_NEEDS_MILLIS = 6_000L
        private val WARNINGS = Regex("""\b(warnings?|watch|watches|alerts?|advisor(y|ies)|tornado(es)?|hurricane|severe)\b""", RegexOption.IGNORE_CASE)
        /** A search asked for late has no time to have its words improved first. */
        private const val REWRITE_NEEDS_MILLIS = 9_000L
        private const val OPERATOR_LINE = "Operator:"
        private const val SEARCH_RESERVE_MILLIS = 5_000L
        private const val RETRIEVAL_MILLIS = 2_500L
        private const val MIN_ATTEMPT_MILLIS = 2_000L

        /** Up to the opening quote of the words to speak. */
        private val SPOKEN_FIELD = Regex(""""response"\s*:\s*"""")
        private val CHOSE_SILENCE = Regex(""""shouldSpeak"\s*:\s*false""")

        /** A model talking about the job instead of doing it. Prose is only an answer if it answers. */
        private val THINKING_ALOUD = Regex(
            """\bthe user (is|asks|asked|wants|said)\b|^\W*user (asks|asked|wants|said)\b|\bshouldSpeak\b""" +
                """|\bI (should|need to|must) (respond|reply|answer|output)\b|\b(respond|reply|output) (with|in|as) (a |the )?json\b""" +
                """|\bthe question is (about|asking)\b|\blet me (check|look at|think)\b""",
            RegexOption.IGNORE_CASE,
        )

        private const val SEARCH_QUERY_MAX_TOKENS = 300
        private const val FOLLOW_UP_LINES = 4
        private const val SEARCH_QUERY_MAX_CHARS = 200
        private val SEARCH_QUERY_PROMPT = """
            Turn what someone said into one web search query that would find the answer, or the news
            they are referring to. Today is {today}.
            - Expand shorthand only where it has one meaning. An abbreviation that could be more than one
              thing stays exactly as said: the search engine sees today's news and you do not.
            - Drop conversational filler such as "did you see", "I heard", "apparently", "hey".
            - Keep every name. Add the place when it narrows the search, and for news or an event the
              season or year - which also says what an abbreviation most likely means right now.
            - For current conditions - weather, scores, prices - keep "today", "tonight" or "now" and
              add no date: a dated weather query finds history pages instead of the forecast.
            - When earlier conversation is given, search for what was said now, taking from earlier only
              the subject or place it leaves out: "what about tomorrow" after Salina's weather is
              "Salina Kansas weather tomorrow".
            Reply with the query only, on one line, under fifteen words. No quotes, no explanation.
        """.trimIndent()
    }
}

/** What happened on the last decision, for the diagnostics panel. Never carries model reasoning. */
data class DecisionOutcome(
    val gatedLocally: Boolean = false,
    val modelCalled: Boolean = false,
    val modelId: String? = null,
    val reasonCode: String? = null,
    val suppressedAfterModel: Boolean = false,
    val latencyMillis: Long = 0,
    /** Whether live search backed this answer, so a current fact is distinguishable from a
     *  remembered one (risk 64). */
    val searched: Boolean = false,
    /** Who supplied it, when that was not a web search. */
    val liveSource: String? = null,
    /** Time spent embedding and searching memory before the model was asked anything. */
    val retrievalMillis: Long = 0,
    /** Time in the model call itself, including any web search it performed. */
    val modelMillis: Long = 0,
    /** Turning what was said into a search query; zero when it was not needed. */
    val rewriteMillis: Long = 0,
    /** Something the user had remembered may be in the answer. */
    val fromMemory: Boolean = false,
)

/** Told to a model that would otherwise have searched. */
internal const val NO_SEARCH_LEFT = "Searching the web is off for the rest of today, to stay inside the user's spending limit. " +
    "If the answer depends on current information, say that you can't look it up until tomorrow. Do not answer it from memory."
