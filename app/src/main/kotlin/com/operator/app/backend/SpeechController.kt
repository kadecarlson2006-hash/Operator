package com.operator.app.backend

import com.operator.app.audio.SpeechPlaybackResult
import com.operator.app.audio.StreamingSpeechPlayer
import com.operator.core.audio.RouteSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

enum class SpeechPhase { IDLE, CONNECTING, PLAYING, ERROR }

data class SpeechState(
    val phase: SpeechPhase = SpeechPhase.IDLE,
    val text: String? = null,
    val firstAudioMillis: Long? = null,
    val totalMillis: Long? = null,
    val bytesPlayed: Long = 0,
    val route: String? = null,
    val cancelled: Boolean = false,
    val error: String? = null,
    /** What went wrong, for choosing what to say about it. */
    val failure: Exception? = null,
) {
    val busy: Boolean get() = phase == SpeechPhase.CONNECTING || phase == SpeechPhase.PLAYING
}

interface SpeakingSession {
    val state: StateFlow<SpeechState>
    fun speak(text: String): Boolean
    fun cancel()
}

class SpeechController(
    private val backend: OperatorSpeechBackend,
    private val player: StreamingSpeechPlayer,
    private val scope: CoroutineScope,
    private val selectionSupplier: () -> RouteSelection,
    private val clock: () -> Long = System::currentTimeMillis,
) : SpeakingSession {
    private val _state = MutableStateFlow(SpeechState())
    override val state: StateFlow<SpeechState> = _state.asStateFlow()
    private val generation = AtomicLong()
    private var job: Job? = null

    @Synchronized
    override fun speak(text: String): Boolean {
        val spoken = text.trim()
        if (spoken.isEmpty() || _state.value.busy || !backend.speechConfigured) return false
        val requestId = generation.incrementAndGet()
        val startedAt = clock()
        _state.value = SpeechState(phase = SpeechPhase.CONNECTING, text = spoken)
        job = scope.launch {
            try {
                val stream = withTimeoutOrNull(FIRST_AUDIO_MILLIS) { backend.openSpeech(spoken) }
                    ?: throw BackendException("The voice took too long to start.")
                // Closed here as well as by the player, which can fail before it takes charge of it.
                val result = try {
                    player.play(stream, selectionSupplier()) {
                        updateIfCurrent(requestId) {
                            it.copy(phase = SpeechPhase.PLAYING, firstAudioMillis = clock() - startedAt)
                        }
                    }
                } finally {
                    stream.close()
                }
                complete(requestId, startedAt, result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateIfCurrent(requestId) {
                    it.copy(phase = SpeechPhase.ERROR, totalMillis = clock() - startedAt, error = e.message ?: "Speech failed", failure = e)
                }
            }
        }
        return true
    }

    @Synchronized
    override fun cancel() {
        val running = job?.takeIf { it.isActive }
        generation.incrementAndGet()
        job = null
        if (running == null) {
            // Already stopping: the first press frees the microphone when the player has let go.
            if (_state.value.busy) return
            _state.value = SpeechState(cancelled = true)
            return
        }
        // Still busy until the player has let go of the speaker and the headset link. Saying "free"
        // at once reopened the microphone on a link that was about to be taken down.
        _state.update { it.copy(cancelled = true) }
        running.invokeOnCompletion { synchronized(this) { _state.value = SpeechState(cancelled = true) } }
        running.cancel()
    }

    fun clear() {
        if (!_state.value.busy) _state.value = SpeechState()
    }

    /** Whether what was just given to [speak] is really being heard. Waits until that is known. */
    suspend fun audible(): Boolean = state.first { it.phase != SpeechPhase.CONNECTING }.let { !it.cancelled && it.phase != SpeechPhase.ERROR }

    private fun complete(requestId: Long, startedAt: Long, result: SpeechPlaybackResult) {
        updateIfCurrent(requestId) {
            it.copy(
                phase = SpeechPhase.IDLE,
                totalMillis = clock() - startedAt,
                bytesPlayed = result.bytesPlayed,
                route = result.route?.summary,
                cancelled = false,
                error = null,
            )
        }
    }

    private companion object {
        /** The microphone is closed meanwhile, so give up well before an ordinary request would. */
        const val FIRST_AUDIO_MILLIS = 8_000L
    }

    private inline fun updateIfCurrent(requestId: Long, transform: (SpeechState) -> SpeechState) {
        synchronized(this) {
            if (generation.get() == requestId) _state.update(transform)
        }
    }
}
