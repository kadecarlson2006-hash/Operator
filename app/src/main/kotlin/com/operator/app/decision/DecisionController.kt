package com.operator.app.decision

import android.util.Log
import com.operator.app.audio.Cues
import com.operator.app.audio.SilentCues
import com.operator.app.backend.DecideResponse
import com.operator.app.backend.OperatorBackend
import com.operator.app.tools.LocalTools
import com.operator.app.tools.PhoneAnswer
import com.operator.core.wake.WakeWord
import com.operator.core.conversation.Turns
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel
import com.operator.core.decision.DecisionTrigger
import com.operator.core.decision.ResponseCategory
import com.operator.core.conversation.ConversationTracker
import com.operator.core.conversation.Turn
import com.operator.core.memory.MemoryTalk
import com.operator.core.transcription.RollingTranscript
import com.operator.core.transcription.Speaker
import com.operator.core.transcription.TranscriptEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The last thing the decision stage decided, for the panel. */
data class DecisionState(
    val inFlight: Boolean = false,
    val shouldSpeak: Boolean = false,
    val category: String? = null,
    /** A short diagnostic label, never the model's reasoning. */
    val reasonCode: String? = null,
    val spoken: String? = null,
    val confidence: Float = 0f,
    val relevance: Float = 0f,
    /** True when the local rules refused before any model was consulted — a free decision. */
    val gatedLocally: Boolean = false,
    val modelCalled: Boolean = false,
    val model: String? = null,
    val suppressedAfterModel: Boolean = false,
    val latencyMillis: Long = 0,
    /** True when live search backed the answer rather than the model's own recollection. */
    val searched: Boolean = false,
    val liveSource: String? = null,
    /** Where the time went: memory retrieval, then the model call including any search. */
    val retrievalMillis: Long = 0,
    val modelMillis: Long = 0,
    /** Turning what was said into a search query; zero when it was not needed. */
    val rewriteMillis: Long = 0,
    val decisions: Int = 0,
    val spokenCount: Int = 0,
    val error: String? = null,
    /** What the user waited for the last answer, and usually waits. */
    val waited: String? = null,
    /** Milestone 14: the trigger that produced [spoken], so a verdict can be attributed. */
    val trigger: String? = null,
    /** Set once a verdict has been sent about the current comment, so it cannot be sent twice. */
    val feedbackSent: String? = null,
    /** What [spoken] answers. Null when nobody asked. */
    val asked: String? = null,
    /** Working on something somebody is waiting for. */
    val answering: Boolean = false,
    /** When [spoken] was said. */
    val spokenAt: Long = 0,
    /** The last one that was said, which a later decision to stay silent does not wipe. */
    val said: DecisionState? = null,
) {
    /** Whether a verdict on [spoken] can be sent: what the camera saw and what is on the calendar are not to be stored. */
    val judgeable: Boolean get() = spoken != null && reasonCode != Looker.LOOKED && reasonCode != DecisionController.PRIVATE
}

/**
 * Asks the backend whether Operator should speak, and speaks it if so (Milestone 12).
 *
 * The controller does not decide anything itself. It gathers what the decision needs — the
 * rolling window, the mode and wit, whether the user is muted, and what Operator has said
 * recently so it does not repeat itself — and then does what it is told. Silence comes back far
 * more often than speech, and is displayed rather than treated as a failure.
 */
class DecisionController(
    private val backend: OperatorBackend,
    private val transcript: RollingTranscript,
    private val scope: CoroutineScope,
    /** Speaks the decision. Returns false when speech was refused (muted, busy, unconfigured). */
    private val speak: (String) -> Boolean,
    private val stateSupplier: () -> Triple<OperatorMode, WitLevel, Boolean>,
    private val sessionId: String? = null,
    /** Waits for whatever Operator is already saying, so an answer is not refused for being second. */
    private val awaitSpeechFree: suspend () -> Unit = {},
    /** Whether the answer just handed to [speak] came out. It can still be refused for money, or fail. */
    private val audible: suspend () -> Boolean = { true },
    /** Operator has just asked something it can take an answer to. */
    private val onAsked: () -> Unit = {},
    /** Something was stored for the user a moment ago. */
    private val onKept: () -> Unit = {},
    private val cues: Cues = SilentCues,
    /** Does what the phone can do by itself. Null means it is not one of those. */
    private val onPhone: suspend (question: String, continues: Boolean, named: Boolean) -> PhoneAnswer? = { _, _, _ -> null },
    /** Says it in the phone's own voice, with no computer and nothing to pay. False when it could not. */
    private val sayOnPhone: suspend (String) -> Boolean = { false },
    /** Whether doing this changes something, so that the whole of it should be heard first. */
    private val changes: (String) -> Boolean = { false },
    /** Waits, though not for long, for whoever is talking to finish. */
    private val awaitQuiet: suspend () -> Unit = {},
    /** Answers a question about what is in view. Null from it means the question is not one. */
    private val look: suspend (question: String, mode: OperatorMode, muted: Boolean, continues: Boolean) -> DecideResponse? = { _, _, _, _ -> null },
    /** The question is no longer wanted, so neither is a picture being taken for it. */
    /** What was taken for a question was somebody else talking. */
    private val onNotMeant: () -> Unit = {},
    private val onDropped: () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(DecisionState())
    val state: StateFlow<DecisionState> = _state.asStateFlow()

    private var job: Job? = null
    private var answeringQuestion = false

    /** What is being answered. */
    private var inHand = ""

    /** Asked while another question was being answered. One, the newest: older ones have gone stale. */
    private var pending: Asked? = null

    private class Asked(val question: String, val mayLook: Boolean, val continues: Boolean, val named: Boolean, val replyTo: String?, val turn: Long, val byEar: Boolean = false, val chain: Int = 0, /** Which lines of the transcript it was said in. */ val lines: Set<Long> = emptySet(), /** Said while the rest of something to remember was waited for. */ val rest: Boolean = false)

    /**
     * Counts what was said to Operator by name, what the phone said to anyone, and what ended a conversation. The computer does not
     * hear about what the phone answers, and by a gap it knows that "yes" and "forget that" may be
     * about something else.
     */
    private var turn = 0L

    /** A question and whatever completed it are one. What the phone did for an earlier one is not this one's to replace (F-260). */
    private var chain = 0
    private var phoneHadChain = -1
    private var lastLines = emptySet<Long>()

    /**
     * What was said to Operator by name, from a little before it to the end of the reply, is between it and the user, and no part of
     * what the room was talking about. By line: of "my pin is" and "123", neither can be known by its words (F-330).
     */
    private class Between(val chain: Int, val fromMillis: Long, var untilMillis: Long, var to: Long = Long.MAX_VALUE)
    private val between = ArrayDeque<Between>()
    private fun between(e: TranscriptEntry) = e.named || WakeWord.isAddressed(e.text, WakeWord.DEFAULT_NAME) || between.any { e.atMillis >= it.fromMillis && if (it.to == Long.MAX_VALUE) e.atMillis <= it.untilMillis else e.seq <= it.to }

    /** Until when what is said may be the rest of something to remember. */
    private var restUntil = Long.MIN_VALUE

    /** The question before this one was ignored without a sound, so what the phone did is still the last thing heard. */
    private var carriedChain = -1
    private var nudgedAt = Long.MIN_VALUE / 2
    private var nudgedWithAt = Long.MIN_VALUE / 2

    /** The reason code of the last thing Operator said that wants an answer. */
    private var wantsAnswer: String? = null
    private var wantedBefore: String? = null
    private var togetherAt = Long.MIN_VALUE / 2

    /** Returns false when a decision is already in flight or the backend is not configured. */
    fun request(trigger: String): Boolean {
        if (job?.isActive == true) return false
        return start(trigger, asked = null)
    }

    /**
     * Asks something the user put to Operator directly.
     *
     * Never dropped for bad timing. It takes over from an ambient decision, which nobody is waiting
     * for, and waits its turn behind another question. [replaces] is for a question that turned
     * out not to be finished: the half already sent is abandoned. [mayLook] is for one that used
     * Operator's name: without it nothing said, by anyone, can reach the camera.
     */
    fun ask(question: String, replaces: Boolean = false, mayLook: Boolean = false, named: Boolean = true, reply: Boolean = false, byEar: Boolean = false, line: Long = transcript.latestSeq): Boolean {
        lastLines = if (replaces) lastLines + line else setOf(line)
        // Short, by name, and while something is being worked out: about that, and not a question of its own. A memory may be stored by now.
        if (named && !replaces && job?.isActive == true && answeringQuestion && ABOUT_THIS.matches(question.trim()) && !MemoryTalk.begins(inHand)) {
            cancelQuestion()
            cues.dismissed()
            return true
        }
        val now = clock()
        if (named && MemoryTalk.begins(question)) restUntil = now + MemoryTalk.REST_MILLIS
        val asked = Asked(question, mayLook, replaces, named, wantsAnswer.takeIf { reply }, if (named) ++turn else turn, byEar, if (replaces) chain else ++chain, lastLines, rest = now <= restUntil)
        if (named || byEar) {
            val began = transcript.entries().filter { it.seq in lastLines }.minOfOrNull { it.startedAtMillis } ?: now
            between += Between(chain, began - BEFORE_MILLIS, now + MemoryTalk.REST_MILLIS)
            while (between.first().fromMillis < now - BETWEEN_MILLIS) between.removeFirst()
        }
        wantedBefore = wantsAnswer
        wantsAnswer = null
        if (job?.isActive == true) {
            // What it completes is the newest question, which may be the one still waiting.
            if (answeringQuestion && (!replaces || pending != null)) {
                pending = asked
                return true
            }
            job?.cancel()
        }
        return start(DecisionTrigger.DIRECT_ADDRESS.name, asked)
    }

    /** Only a question that used Operator's name may reach the camera. */
    fun ask(turn: Turn.Question, line: Long = transcript.latestSeq): Boolean = ask(turn.text, replaces = turn.continues, mayLook = !turn.unnamed && !turn.byEar, named = !turn.unnamed && !turn.byEar, reply = turn.reply, byEar = turn.byEar, line = line)

    /** "Never mind." Drops the question in flight and anything queued behind it. True when the phone had already dealt with it, so that there may be something to undo. */
    fun cancelQuestion(): Boolean {
        turn += Turns.NEVER_MIND
        restUntil = Long.MIN_VALUE
        pending = null
        if (answeringQuestion) job?.cancel()
        onDropped()
        return phoneHadChain == chain || carriedChain == chain
    }

    /** A tone or a sentence of the phone's own. A "yes" after it is not about what the computer asked before. */
    fun somethingSounded() { turn += Turns.TONE }

    /** Muted: nothing being worked out now, asked for or not, may be said later. */
    fun abandon() {
        pending = null
        job?.cancel()
        onDropped()
        // Off the screen as well, like the rest of what was being talked about.
        _state.update { it.copy(spoken = null, asked = null, said = null) }
    }

    private fun start(trigger: String, asked: Asked?): Boolean {
        val question = asked?.question
        // Somebody pressed or said something and is waiting, even where there are no words to show for it.
        val wanted = trigger != DecisionTrigger.AMBIENT.name
        if (!backend.configured) {
            _state.update { it.copy(error = "No backend URL configured. Set OPERATOR_BACKEND_URL in local.properties.") }
            if (wanted) cues.failed()
            return false
        }
        val (mode, wit, muted) = stateSupplier()
        // Without the name it may be anybody. They get what they follow up on, and nothing of what else was said here. A remark nobody asked
        // for needs the room, and gets that without what was between Operator and its user.
        val window = transcript.entries().filter { e -> if (asked == null) !between(e) else asked.named || e.seq in asked.lines && e.speaker != Speaker.OPERATOR }
        answeringQuestion = question != null
        inHand = question.orEmpty()
        _state.update { it.copy(inFlight = true, answering = wanted, error = null) }
        lateinit var started: Job
        started = scope.launch(start = CoroutineStart.LAZY) {
            var begun = false
            // Or need not be: "say my name first" to the other half of a memory leaves that waiting.
            var counted = false
            val patience = if (question == null) null else launch {
                delay(STILL_LOOKING_MILLIS)
                awaitQuiet()
                begun = true
                sayOnPhone(STILL_LOOKING)
            }
            try {
                // What is being said now may be the rest of it, and then this is cancelled and asked again whole.
                // Nor while the glasses are gone for a moment: if they stay gone this is dropped, and must not have been done.
                if (question != null && changes(question)) { awaitSpeechFree(); awaitQuiet() }
                val decision = (asked?.let { onPhone(it.question, it.continues && phoneHadChain == it.chain, it.named)?.also { _ -> phoneHadChain = it.chain }?.let { said -> turn += Turns.SPOKE; counted = true; done(said) } ?: notMeant(it) ?: if (!it.named && (it.rest || clock() <= restUntil)) { turn += Turns.TONE; counted = true; DecideResponse(shouldSpeak = true, reasonCode = "NAME_FIRST", response = LocalTools.NAME_FIRST) } else null } ?: asked?.let { if (it.mayLook) look(it.question, mode, muted, it.continues) else Looker.askByName(it.question, transcript.entries(), it.byEar) } ?: withTimeoutOrNull(ANSWER_MILLIS) { backend.decide(
                    trigger = trigger,
                    transcript = window.map { "${it.speaker.label}: ${it.text}" },
                    mode = mode.name,
                    wit = wit.name,
                    // Only Operator's own lines, so the model is told what not to repeat.
                    recentComments = window.filter { it.speaker == Speaker.OPERATOR }.map { it.text },
                    muted = muted,
                    sessionId = sessionId,
                    question = question,
                    // A remark is about the room, whoever pressed for it.
                    conversation = if (asked == null) emptyList() else if (asked.named) transcript.conversation() else transcript.conversation(named = false).takeLast(EXCHANGE_LINES),
                    replyTo = asked?.replyTo,
                    named = asked?.named ?: true,
                    turn = asked?.turn,
                ) } ?: DecideResponse(reasonCode = TOO_SLOW).also { if (wanted && question == null) cues.failed() }).let { nudge(it, byEar = asked?.byEar == true) }
                // The model may be wrong about that too, so the user may still go on without the name.
                if (decision.reasonCode == NOT_A_REPLY) {
                    onNotMeant()
                    // Somebody else's remark does not answer "Which town?" either.
                    if (asked?.named == false && pending == null && wantsAnswer == null) wantsAnswer = wantedBefore
                }
                // Two words already being said are finished.
                if (begun) patience?.join() else patience?.cancelAndJoin()
                if (question != null) awaitSpeechFree()
                // Nobody is talked over.
                if (decision.shouldSpeak || question != null) awaitQuiet()
                val saidHere = (decision.reasonCode == ON_PHONE || decision.reasonCode == PRIVATE) && sayOnPhone(decision.response.orEmpty())
                // The other voice belongs to a company, which has no business with the calendar.
                val sayable = if (decision.reasonCode == PRIVATE && !saidHere) done(PhoneAnswer(NOT_ALOUD)) else decision
                // It said "go ahead", or might have, and what came was not for it: the falling tone, rather than nothing.
                val notForUs = asked?.byEar == true && (decision.response.isNullOrBlank() || !decision.shouldSpeak) && decision.reasonCode !in FAILED
                // A tone is the last thing heard as much as words are.
                if (notForUs) { cues.dismissed(); turn += Turns.TONE }
                else if (asked != null && decision.reasonCode == NOT_A_REPLY && (phoneHadChain == asked.chain - 1 || carriedChain == asked.chain - 1)) carriedChain = asked.chain
                val said = (if (question != null && !notForUs) sayable.orAdmission(question) else sayable)
                    // The next line may have been somebody else's, and then the user hears what became of it.
                    .let { if (asked != null && asked.lines.size > 1 && it.readBack != null) it.copy(response = it.readBack) else it }
                apply(said, trigger, question, saidHere, asked)
                // Something was said to whoever that was, so a "yes" after it is not about what the computer asked before.
                if (asked?.named == false && !counted && said.shouldSpeak && !said.response.isNullOrBlank()) turn += Turns.SPOKE
            } catch (e: CancellationException) {
                // Only if nothing has taken over: the decision that replaced this one is in flight.
                if (job === started) _state.update { it.copy(inFlight = false, answering = false) }
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Decision failed: ${e::class.simpleName}")
                _state.update { it.copy(inFlight = false, answering = false, error = e.message) }
                if (wanted) cues.failed(e)
                if (asked?.named == false) turn += Turns.TONE
            } finally {
                patience?.cancel()
            }
            if (job === started) pending?.let { next ->
                pending = null
                start(DecisionTrigger.DIRECT_ADDRESS.name, next)
            }
        }
        job = started
        started.start()
        return true
    }

    /** "Say my name first" is said once. The room saying more of the same is not told again each time. */
    private fun nudge(decision: DecideResponse, byEar: Boolean): DecideResponse {
        if (decision.response == LocalTools.WITH_NAME) {
            val now = clock()
            if (now - nudgedWithAt < NUDGE_MILLIS) return DecideResponse(reasonCode = NOT_A_REPLY)
            nudgedWithAt = now
            nudgedAt = now
        }
        if (decision.response != LocalTools.NAME_FIRST) return decision
        // They may well have said it, and it was not written down. Then it is said every time, and how to get past it.
        if (byEar) return decision.copy(reasonCode = ON_PHONE, response = LocalTools.TOGETHER)
        val now = clock()
        if (now - nudgedAt < NUDGE_MILLIS) return DecideResponse(reasonCode = NOT_A_REPLY)
        nudgedAt = now
        return decision.copy(reasonCode = ON_PHONE)
    }

    private fun done(said: PhoneAnswer) =
        DecideResponse(shouldSpeak = true, category = ResponseCategory.DIRECT_REQUEST.name, reasonCode = if (said.private) PRIVATE else ON_PHONE, response = said.text, confidence = 1f, relevance = 1f, forUser = said.personal, expectsReply = !said.private && said.text.endsWith("?"))

    /** "When should I remind you?" followed by somebody else's remark, or a remark after what only sounded like the name. */
    private fun notMeant(asked: Asked): DecideResponse? =
        // "Weather tomorrow", after a chime that said to go ahead: a tone alone does not say what was wrong.
        if (!asked.named && asked.byEar && !ConversationTracker.soundsLikeARequest(asked.question) && asked.question.trim().split(' ').size <= SHORT_WORDS && clock() - togetherAt >= NUDGE_MILLIS) done(PhoneAnswer(LocalTools.TOGETHER)).also { togetherAt = clock() } else
        DecideResponse(reasonCode = NOT_A_REPLY).takeIf { !asked.named && (asked.byEar && !ConversationTracker.soundsLikeARequest(asked.question) || asked.replyTo == ON_PHONE && !ConversationTracker.soundsLikeARequest(asked.question) || LocalTools.corrects(asked.question) || ConversationTracker.onlyForThePhone(asked.question)) }

    /**
     * Turns a silent reply to a direct question into an admission. Silence is Operator's default
     * for a room, but to someone who just asked it something it is indistinguishable from broken.
     */
    private fun DecideResponse.orAdmission(question: String?): DecideResponse {
        if (shouldSpeak && !response.isNullOrBlank()) return this
        val said = when (reasonCode) {
            // The user silenced Operator; an apology would be exactly what they silenced.
            "MUTED", "MODE_OFF", NOT_A_REPLY -> return this
            // It may have been done all the same, and asking again would do it twice.
            TOO_SLOW -> if (question != null && CHANGES_MEMORY.containsMatchIn(question)) "That took too long, and I'm not sure it went through. Ask me what I remember before you try again." else "That took too long. Try me again."
            "MODEL_UNAVAILABLE", "UNREADABLE_DECISION" -> "Sorry, I couldn't get an answer. Try me again."
            else -> "I don't have an answer for that one."
        }
        return copy(shouldSpeak = true, response = said)
    }

    fun waited(summary: String) = _state.update { it.copy(waited = summary) }

    fun clear() {
        pending = null
        job?.cancel()
        job = null
        _state.value = DecisionState()
    }

    /**
     * Tells the backend what the user thought of the comment currently on screen (Milestone 14).
     *
     * Only what Operator actually said can be judged: a decision that was refused locally never
     * reached the user's ears, and a verdict on it would be about a thing that did not happen.
     * Feedback is fire-and-forget - a failed send leaves the buttons live to try again rather
     * than surfacing an error over a comment the user has already moved past.
     */
    fun sendFeedback(verdict: String) {
        val current = _state.value.let { it.said ?: it }
        val comment = current.spoken?.takeIf { it.isNotBlank() } ?: return
        // A verdict is stored with the words it is about, and these are not to be stored.
        if (current.feedbackSent != null || !current.judgeable) return

        // Optimistic: the tap is acknowledged immediately, because the point of the buttons is
        // that reacting to Operator is cheap.
        _state.update { it.copy(feedbackSent = verdict, said = it.said?.copy(feedbackSent = verdict)) }
        scope.launch {
            try {
                backend.sendFeedback(
                    comment = comment,
                    verdict = verdict,
                    trigger = current.trigger ?: "AMBIENT",
                    confidence = current.confidence,
                    relevance = current.relevance,
                    category = current.category,
                    sessionId = sessionId,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Feedback not recorded: ${e::class.simpleName}")
                // Put the buttons back rather than claiming a verdict was stored that was not.
                _state.update { s -> s.copy(feedbackSent = if (s.spoken == comment) null else s.feedbackSent, said = s.said?.let { if (it.spoken == comment) it.copy(feedbackSent = null) else it }) }
            }
        }
    }

    private fun apply(decision: DecideResponse, trigger: String, question: String?, saidHere: Boolean, asked: Asked?) {
        // Forgotten there, and so here: the thing itself was just being talked about.
        if (decision.reasonCode == "MEMORY_FORGOTTEN") transcript.clear()
        val text = decision.response?.takeIf { decision.shouldSpeak && it.isNotBlank() }
        // At once, and not when it has been said: somebody may ask something meanwhile.
        val whole = text?.startsWith(MemoryTalk.WHOLE_THING) == true
        if (asked?.named == true && decision.reasonCode !in FAILED && decision.reasonCode != ON_PHONE && decision.reasonCode != PRIVATE) restUntil = if (whole) clock() + MemoryTalk.REST_MILLIS else Long.MIN_VALUE
        // Speech can still be refused downstream — muted, already speaking, no TTS configured — so
        // a decision to speak is not the same as having spoken.
        val actuallySpoke = text != null && (saidHere || speak(listOfNotNull(text, decision.notice).joinToString(" ")))
        // What the camera saw is said once. Kept here it would go out again with every later question.
        val looked = decision.reasonCode == Looker.LOOKED
        // "Never mind" is about what was said last, and that was not the phone's doing.
        if (actuallySpoke && decision.reasonCode != ON_PHONE && decision.reasonCode != PRIVATE) phoneHadChain = -1
        if (actuallySpoke) scope.launch {
            // Nothing that was not heard is remembered as said.
            if (!saidHere && !audible()) return@launch _state.update { if (it.spoken == text) it.copy(spoken = null, said = null, error = "The voice failed.") else it }
            val kept = if (looked) Looker.PLACEHOLDER else if (decision.reasonCode == PRIVATE) LocalTools.CALENDAR_PLACEHOLDER else text!!
            if (decision.expectsReply) { wantsAnswer = decision.reasonCode; onAsked() }
            transcript.add(kept, Speaker.OPERATOR)
            between.filter { it.chain == asked?.chain }.forEach { if (whole) it.untilMillis = clock() + MemoryTalk.REST_MILLIS else it.to = transcript.latestSeq }
            if (decision.reasonCode == MEMORY_KEPT) onKept()
            val memory = decision.reasonCode?.startsWith("MEMORY_") == true
            // What was refused for want of the name may be the same secret. It is asked for again, whole.
            val refused = text in REFUSALS
            if (question != null && !refused && decision.reasonCode != "MEMORY_FORGOTTEN") transcript.keepExchange(question, kept,
                // Also where the computer made nothing of it. "Remember the Alamo?" is for anybody to go on with.
                forUser = memory || decision.forUser || MemoryTalk.begins(question) && !MemoryTalk.reminisces(question) || asked?.rest == true && (!ConversationTracker.soundsLikeARequest(question) || asked.lines.size > 1))
            if (decision.notice == null) return@launch
            // If this is lost the notice is only said again.
            try { backend.noticeHeard() } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "Notice not acknowledged") }
        }

        _state.update {
            it.copy(
                inFlight = false,
                shouldSpeak = decision.shouldSpeak,
                category = decision.category,
                reasonCode = decision.reasonCode,
                spoken = if (actuallySpoke) text else null,
                asked = question.takeIf { actuallySpoke },
                answering = false,
                confidence = decision.confidence,
                relevance = decision.relevance,
                gatedLocally = decision.gatedLocally,
                modelCalled = decision.modelCalled,
                model = decision.model,
                suppressedAfterModel = decision.suppressedAfterModel,
                latencyMillis = decision.latencyMillis,
                searched = decision.searched,
                liveSource = decision.liveSource,
                retrievalMillis = decision.retrievalMillis,
                modelMillis = decision.modelMillis,
                rewriteMillis = decision.rewriteMillis,
                trigger = trigger,
                // A new decision is a new thing to judge, so any earlier verdict stops applying.
                feedbackSent = null,
                decisions = it.decisions + 1,
                spokenCount = it.spokenCount + if (actuallySpoke) 1 else 0,
                error = if (text != null && !actuallySpoke) "Decided to speak, but speech was refused." else null,
            ).let { now -> if (actuallySpoke) now.copy(spokenAt = clock()).let { said -> said.copy(said = said.copy(said = null)) } else now }
        }
    }

    companion object {
        private const val MEMORY_KEPT = "MEMORY_KEPT"
        private val ABOUT_THIS = Regex("""\W*(?:cancel it|undo(?: that| it)?|scratch that|forget that|no)\W*""", RegexOption.IGNORE_CASE)
        private val REFUSALS = setOf(LocalTools.NAME_FIRST, LocalTools.TOGETHER)
        private const val SHORT_WORDS = 4
        private const val EXCHANGE_LINES = 2
        /** "123", and then "Operator, remember that my pin is that". */
        private const val BEFORE_MILLIS = 5_000L
        /** Longer than any line is kept. */
        private const val BETWEEN_MILLIS = 5 * 60_000L
        const val STILL_LOOKING = "Still looking."

        private val FAILED = setOf(TOO_SLOW, "MODEL_UNAVAILABLE", "UNREADABLE_DECISION", "MUTED", "MODE_OFF")
        private const val NUDGE_MILLIS = 60_000L
        const val ON_PHONE = "ON_PHONE"
        /** Said by the phone, and not to be sent, stored or said by anything else. */
        const val PRIVATE = "ON_PHONE_PRIVATE"
        const val NOT_ALOUD = "I can't read that out right now. It's in the calendar on your phone."
        const val TOO_SLOW = "TOO_SLOW"
        /** A little more than the backend allows itself, which has better words for it. */
        const val ANSWER_MILLIS = 16_500L
        /** A searched answer can take this long. Nobody should wonder whether it was heard. */
        const val STILL_LOOKING_MILLIS = 8_000L
        private val CHANGES_MEMORY = Regex("""(?<!\b(?:do|did) you )\b(remember|forget|don't forget|note that|delete)\b""", RegexOption.IGNORE_CASE)
        const val NOT_A_REPLY = "NOT_A_REPLY"
        const val TAG = "DecisionController"
    }
}
