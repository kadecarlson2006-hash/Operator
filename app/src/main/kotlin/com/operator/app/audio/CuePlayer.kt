package com.operator.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.operator.app.backend.BackendException
import com.operator.core.audio.PcmClip
import com.operator.core.audio.RouteSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Short sounds that say what Operator is doing when there is no screen to look at.
 *
 * Generated on the phone rather than spoken: the moment one of these matters most is when the
 * backend, and so the voice, cannot be reached.
 */
interface Cues {
    /** The name was heard; go ahead. */
    fun attention()

    /** The question was heard and is being worked on. */
    fun working()

    /** A photograph was just taken. Nothing else sounds like it. */
    fun looked() = working()

    /** "Never mind", or "thanks": it has stopped waiting. */
    fun dismissed() = Unit

    fun muted() = Unit

    fun unmuted() = Unit

    /** It could not be answered. */
    fun failed()

    /** It could not even be asked, because the computer cannot be reached. */
    fun unreachable() = failed()

    /** It may not be asked: today's spending limit is reached. */
    fun spent() = failed()

    /** What is left of today's money is kept for questions. */
    fun savingMoney() = Unit

    /** What was just set has been taken back. */
    fun undone() = working()

    fun failed(why: Throwable) {
        val failure = why as? BackendException
        if (failure?.unreachable == true) unreachable() else if (failure?.spent == true) spent() else failed()
    }
}

object SilentCues : Cues {
    override fun attention() = Unit
    override fun working() = Unit
    override fun failed() = Unit
}

class CuePlayer(
    private val scope: CoroutineScope,
    private val monitor: AudioRouteMonitor,
    private val selectionSupplier: () -> RouteSelection,
    /** A recording of the phone saying this, when it has one. */
    private val line: (String) -> PcmClip? = { null },
    /** True when what is played cannot be heard, because the volume is at nothing. */
    private val inaudible: (voiceLink: Boolean) -> Boolean = { false },
    /** Something was sounded that tells the user how it ended, and is now the last thing they heard. */
    private val onVerdict: () -> Unit = {},
    /** What to say when the computer cannot be reached. */
    private val unreachable: () -> String = { UNREACHABLE },
) : Cues {
    /** True while a cue is sounding, so the open microphone can ignore it. */
    val sounding: Boolean get() = playing.get() > 0
    private val playing = AtomicInteger()

    private val _speaking = MutableStateFlow(false)

    /** Words, and not a chime, are being said in the phone's own voice. */
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    /** The recordings being said, each ended by completing it. One flag for all let the first to end cut off the second. */
    private val saying = ConcurrentHashMap.newKeySet<CompletableDeferred<Unit>>()
    private val stops = AtomicInteger()

    /** Ends the words being said now. */
    fun stop() {
        stops.incrementAndGet()
        if (saying.isNotEmpty()) deafen()
        saying.forEach { it.complete(Unit) }
    }

    /** What was cut off goes on sounding for a moment over Bluetooth, and is not somebody talking. */
    fun deafen() {
        playing.incrementAndGet()
        scope.launch { try { delay(TAIL_MILLIS) } finally { playing.decrementAndGet() } }
    }

    @Volatile private var askedAt = 0L

    // These four come while the user has the floor, so the microphone goes on listening through them: a
    // question may begin before they end. Each is below ListenController.MIN_SPEECH_MILLIS, so that on
    // its own it is discarded as a click instead of being transcribed.
    override fun attention() {
        val now = System.currentTimeMillis()
        // Two quick taps are one invitation.
        if (now - askedAt < ONE_INVITATION_MILLIS) return
        askedAt = now
        over(Tone(660.0, 60), Tone(990.0, 70))
    }
    override fun working() = over(Tone(660.0, 60))
    override fun looked() = over(Tone(1_320.0, 30), Tone(880.0, 30), Tone(1_320.0, 30))
    override fun dismissed() { onVerdict(); over(Tone(660.0, 60), Tone(495.0, 70)) }

    private fun over(vararg tones: Tone) { scope.launch { renderSafely(tones(tones.toList()), deafen = false) } }

    override fun muted() = play(Tone(495.0, 70), Tone(330.0, 110))
    override fun unmuted() = play(Tone(330.0, 70), Tone(495.0, 70), Tone(660.0, 70))
    override fun failed() { onVerdict(); play(Tone(440.0, 80), Tone(330.0, 80)) }
    override fun unreachable() { onVerdict(); say(unreachable.invoke()) }
    override fun spent() { onVerdict(); say(SPENT) }
    override fun savingMoney() = say(SAVING)
    override fun undone() { onVerdict(); say(UNDONE) }

    /** Says a prepared line and returns when it is over. False when it was not heard. */
    suspend fun sayNow(text: String): Boolean = line(text)?.takeIf { it.channels == 1 }?.let { renderSafely(it, words = true) } ?: false

    /** A timer or reminder: a chime, then the line if it was recorded, or else a longer chime. True when the words were heard. */
    suspend fun announce(text: String): Boolean {
        val spoken = line(text)?.takeIf { it.channels == 1 }
        val chime = listOf(Tone(880.0, 120), Tone(1_175.0, 120), Tone(880.0, 120), Tone(1_175.0, 160))
        val before = stops.get()
        renderSafely(tones(if (spoken == null) chime + chime else chime))
        return stops.get() == before && spoken != null && renderSafely(spoken, words = true)
    }

    private suspend fun renderSafely(clip: PcmClip, deafen: Boolean = true, words: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        try { render(clip.samples, clip.sampleRateHz, deafen, words) } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "Cue not played", e); false }
    }

    private fun say(text: String) {
        val said = line(text)?.takeIf { it.channels == 1 } ?: return failed()
        scope.launch { renderSafely(said, words = true) }
    }

    private class Tone(val hz: Double, val millis: Int)

    private fun tones(tones: List<Tone>) = PcmClip(tones.flatMap { samples(it) }.toShortArray(), SAMPLE_RATE_HZ, 1)

    private fun play(vararg tones: Tone) = play(tones(tones.toList()))

    private fun play(clip: PcmClip) {
        // A missing chime must never take the answer down with it.
        scope.launch { renderSafely(clip) }
    }

    private suspend fun render(pcm: ShortArray, rateHz: Int, deafen: Boolean, words: Boolean): Boolean {
        val output = selectionSupplier().output
        val voiceLink = output?.usesCommunicationLink == true
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(if (voiceLink) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rateHz)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        return try {
            output?.let { monitor.findOutput(it) }?.let { track.setPreferredDevice(it) }
            track.write(pcm, 0, pcm.size)
            val cut = CompletableDeferred<Unit>()
            if (deafen) playing.incrementAndGet()
            try {
                if (words) { saying += cut; _speaking.value = true }
                track.play()
                val lasts = pcm.size * 1_000L / rateHz + DRAIN_MILLIS
                if (words) withTimeoutOrNull(lasts) { cut.await() } else delay(lasts)
                track.playbackHeadPosition > 0 && !inaudible(voiceLink)
            } finally {
                if (words) { saying -= cut; _speaking.value = saying.isNotEmpty() }
                if (deafen) playing.decrementAndGet()
            }
        } finally {
            track.release()
        }
    }

    /** A quiet sine with short fades, because an abrupt edge is heard as a click. */
    private fun samples(tone: Tone): List<Short> {
        val count = SAMPLE_RATE_HZ * tone.millis / 1_000
        val fade = SAMPLE_RATE_HZ * FADE_MILLIS / 1_000
        return List(count) { i ->
            val envelope = min(1.0, min(i, count - 1 - i).toDouble() / fade)
            (sin(2 * PI * tone.hz * i / SAMPLE_RATE_HZ) * envelope * VOLUME * Short.MAX_VALUE).toInt().toShort()
        }
    }

    companion object {
        const val UNREACHABLE = "I can't reach your computer."
        const val UNREACHABLE_TUNNEL = "I can't reach your computer. Tailscale may be off on your phone."
        const val SAVING = "To save money, I'll only answer to my name for the rest of today."
        const val UNDONE = "Cancelled."
        const val SPENT = "I've reached today's spending limit."
        private const val TAG = "CuePlayer"
        private const val SAMPLE_RATE_HZ = 16_000
        private const val FADE_MILLIS = 10
        private const val ONE_INVITATION_MILLIS = 700L
        private const val DRAIN_MILLIS = 120L
        private const val TAIL_MILLIS = 300L
        private const val VOLUME = 0.25
    }
}
