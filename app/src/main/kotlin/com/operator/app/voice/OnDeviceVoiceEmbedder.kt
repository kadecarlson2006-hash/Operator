package com.operator.app.voice

import android.content.res.AssetManager
import android.util.Log
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import com.operator.core.audio.PcmClip
import com.operator.core.voice.VoiceEmbedder

/**
 * Tells one voice from another with a model that runs on the phone and needs no network (R-60).
 *
 * sherpa-onnx with 3D-Speaker's CAM++ model, fetched by the build at a pinned checksum. What it
 * makes of a clip is biometric data: it is returned to the caller and goes nowhere else, and
 * nothing of it is logged. The numbers it was chosen on are in docs/VOICES.md; how well it does
 * through the glasses' microphones is UNKNOWN TO VERIFY.
 */
class OnDeviceVoiceEmbedder private constructor(private val engine: SpeakerEmbeddingExtractor) : VoiceEmbedder {

    @Synchronized
    override fun embed(clip: PcmClip): FloatArray? {
        // Too little speech says too little about who is speaking, and a wrong name is worse than none.
        if (clip.samples.size < clip.sampleRateHz * clip.channels * MIN_MILLIS / 1_000) return null
        val stream = try {
            engine.createStream()
        } catch (e: Throwable) {
            Log.w(TAG, "Could not tell the voice: ${e::class.simpleName}")
            return null
        }
        return try {
            stream.acceptWaveform(mono(clip), clip.sampleRateHz)
            stream.inputFinished()
            if (engine.isReady(stream)) engine.compute(stream).takeIf { it.isNotEmpty() } else null
        } catch (e: Throwable) {
            Log.w(TAG, "Could not tell the voice: ${e::class.simpleName}")
            null
        } finally {
            try { stream.release() } catch (e: Throwable) { Log.w(TAG, "Could not tell the voice: ${e::class.simpleName}") }
        }
    }

    private fun mono(clip: PcmClip): FloatArray {
        val channels = clip.channels.coerceAtLeast(1)
        return FloatArray(clip.samples.size / channels) { frame ->
            var sum = 0
            for (c in 0 until channels) sum += clip.samples[frame * channels + c]
            sum / (channels * 32_768f)
        }
    }

    companion object {
        private const val TAG = "OnDeviceVoiceEmbedder"

        /** The shortest clip a voice is judged on. Shorter ones stay "Someone". */
        const val MIN_MILLIS = 3_000

        /** Which model makes the numbers. Voices kept under another are not read, and must be taught again. */
        const val MODEL = "3dspeaker-campplus-en-voxceleb-16k"

        /** Null when this phone cannot run it: everybody stays "Someone", and nothing else changes. */
        fun load(assets: AssetManager): VoiceEmbedder? = try {
            OnDeviceVoiceEmbedder(SpeakerEmbeddingExtractor(assets, SpeakerEmbeddingExtractorConfig(model = "voice/speaker.onnx", numThreads = 1, debug = false, provider = "cpu")))
        } catch (e: Throwable) {
            // A missing native library is an Error, not an Exception.
            Log.w(TAG, "Cannot tell voices apart on this phone: ${e::class.simpleName}")
            null
        }
    }
}
