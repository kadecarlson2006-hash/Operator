package com.operator.app.decision

import com.operator.core.conversation.ConversationTracker
import com.operator.core.conversation.Turn
import com.operator.core.decision.DecisionTrigger
import com.operator.core.transcription.RollingTranscript
import com.operator.core.transcription.Speaker
import com.operator.core.transcription.TranscriptEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class AmbientState(
    /** Off by default: see [AmbientDecider]. */
    val enabled: Boolean = false,
    val waiting: Boolean = false,
    val considered: Int = 0,
)

/**
 * Makes Operator active: it decides whether to speak on its own, rather than when a button is
 * pressed (Milestone 13).
 *
 * Deliberately off by default. The confidence and relevance floors it depends on were chosen to
 * be testable rather than measured, and no model has yet judged a real conversation
 * (docs/RISKS_AND_UNKNOWNS.md items 43-44). Switching this on before those numbers have been
 * checked against a real room is how an assistant becomes the nuisance the whole policy exists to
 * prevent, so turning it on is a deliberate act.
 *
 * It waits for a lull rather than firing on every line. Someone mid-sentence has not finished the
 * thought, and interrupting a thought is worse than being slow to it; the pause also means the
 * transcript the model sees is a complete exchange rather than half of one. The backend's own
 * budget is what actually bounds spending — this only avoids obviously wasted calls.
 *
 * Being spoken to is a separate matter, and [attend] turns that on by itself. Someone who says
 * "Hey Operator" has finished waiting: their question goes at once, with no lull, whether or not
 * Operator may volunteer anything. The two were one switch, so with this off the name did nothing.
 */
class AmbientDecider(
    private val transcript: RollingTranscript,
    private val scope: CoroutineScope,
    /** Asks the decision stage, given a trigger. Returns false when it declined to start. */
    private val decide: (String) -> Boolean,
    /** Whether Operator is in a state where deciding makes sense at all. */
    private val audioAllowed: () -> Boolean,
    private val settleMillis: Long = DEFAULT_SETTLE_MILLIS,
    private val conversation: ConversationTracker = ConversationTracker(),
    /** Asks a question put to Operator directly. Returns false when it could not be taken. */
    private val ask: (Turn.Question) -> Boolean = { decide(DecisionTrigger.DIRECT_ADDRESS.name) },
    /** Told about every turn addressed to Operator, before it is acted on. */
    private val onAddressed: (Turn) -> Unit = {},
) {
    private val _state = MutableStateFlow(AmbientState())
    val state: StateFlow<AmbientState> = _state.asStateFlow()

    private var watcher: Job? = null
    private var settling: Job? = null
    private var attending = false
    private var lastSeq = 0L

    /** The line being handled, or handled last. */
    val line: Long get() = lastSeq

    /** Whether Operator may volunteer. Answering to its name does not depend on this. */
    val enabled: Boolean get() = _state.value.enabled

    private var hush: Job? = null

    /** Stops volunteering for a while. Anything that sets it either way in the meantime ends that. */
    fun hushFor(millis: Long): Boolean {
        if (!enabled) return false
        setEnabled(false)
        hush = scope.launch { delay(millis); hush = null; setEnabled(true) }
        return true
    }

    fun setEnabled(on: Boolean) {
        hush?.cancel()
        hush = null
        if (on == enabled) return
        _state.update { it.copy(enabled = on) }
        if (!on) stopSettling()
        updateWatcher()
    }

    /** Answers to its name for as long as anything is being heard. */
    fun attend(on: Boolean = true) {
        attending = on
        updateWatcher()
    }

    private fun updateWatcher() {
        if (!attending && !enabled) {
            watcher?.cancel()
            watcher = null
            conversation.reset()
        } else if (watcher?.isActive != true) {
            // Only what is said from now on: switching this on is not a comment on the past.
            lastSeq = transcript.latestSeq
            watcher = scope.launch { transcript.state.collect(::onWindow) }
        }
    }

    /** The flow drops intermediate values, so every line not yet seen is handled, not just the last. */
    private fun onWindow(lines: List<TranscriptEntry>) {
        if (lines.isEmpty()) stopSettling()
        lines.filter { it.seq > lastSeq }.forEach { line ->
            lastSeq = line.seq
            onLine(line)
        }
    }

    private fun onLine(line: TranscriptEntry) {
        // Whatever was being waited out has been added to, or answered.
        stopSettling()
        // Nothing to react to if the last thing said was Operator's own.
        if (line.speaker == Speaker.OPERATOR || !audioAllowed()) return

        when (val turn = conversation.onHeard(line.text, line.startedAtMillis, line.atMillis, line.named)) {
            Turn.Ambient -> if (enabled) settle()
            is Turn.Question -> {
                onAddressed(turn)
                if (ask(turn)) countConsidered()
            }
            Turn.Attention, Turn.Dismissed -> onAddressed(turn)
        }
    }

    /** The session is over, or what was said in it is forgotten. A new one a second later has no remark to make about it. */
    fun drop() = stopSettling()

    private fun settle() {
        _state.update { it.copy(waiting = true) }
        settling = scope.launch {
            delay(settleMillis)
            _state.update { it.copy(waiting = false) }
            if (audioAllowed() && decide(DecisionTrigger.AMBIENT.name)) countConsidered()
        }
    }

    private fun stopSettling() {
        settling?.cancel()
        settling = null
        _state.update { it.copy(waiting = false) }
    }

    private fun countConsidered() = _state.update { it.copy(considered = it.considered + 1) }

    private companion object {
        /** Long enough to be a pause in speech rather than a gap between words. */
        const val DEFAULT_SETTLE_MILLIS = 2_500L
    }
}
