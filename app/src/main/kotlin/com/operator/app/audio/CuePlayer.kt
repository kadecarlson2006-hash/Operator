package com.operator.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.operator.core.audio.RouteSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

    /** It could not be answered. */
    fun failed()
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
) : Cues {
    /** True while a cue is sounding, so the open microphone can ignore it. */
    @Volatile var sounding = false
        private set

    // Short as well, below ListenController.MIN_SPEECH_MILLIS: an echo that outlasts [sounding] is
    // then discarded as a click instead of being transcribed.
    override fun attention() = play(Tone(660.0, 60), Tone(990.0, 70))
    override fun working() = play(Tone(660.0, 60))
    override fun failed() = play(Tone(440.0, 80), Tone(330.0, 80))

    private class Tone(val hz: Double, val millis: Int)

    private fun play(vararg tones: Tone) {
        scope.launch(Dispatchers.IO) {
            try {
                render(tones.flatMap { samples(it) }.toShortArray())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A missing chime must never take the answer down with it.
                Log.w(TAG, "Cue not played", e)
            }
        }
    }

    private suspend fun render(pcm: ShortArray) {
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
                    .setSampleRate(SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            output?.let { monitor.findOutput(it) }?.let { track.setPreferredDevice(it) }
            track.write(pcm, 0, pcm.size)
            sounding = true
            track.play()
            delay(pcm.size * 1_000L / SAMPLE_RATE_HZ + DRAIN_MILLIS)
        } finally {
            sounding = false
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

    private companion object {
        const val TAG = "CuePlayer"
        const val SAMPLE_RATE_HZ = 16_000
        const val FADE_MILLIS = 10
        const val DRAIN_MILLIS = 120L
        const val VOLUME = 0.25
    }
}
