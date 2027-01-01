package com.operator.app.wake

import android.content.res.AssetManager
import android.util.Log
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import com.operator.core.audio.PcmClip
import com.operator.core.wake.NameFollower
import com.operator.core.wake.NameSpotter

/**
 * Spots "Operator" with a small speech model that runs on the phone and needs no network.
 *
 * sherpa-onnx and its GigaSpeech keyword model, both Apache 2.0, fetched by the build at a pinned
 * checksum. Measured on 20 computer-generated voices: the name was heard in 80 of 80 clips, 78 of
 * 80 at Bluetooth quality and 75 of 80 in noise; near-soundalikes ("opera to...", "proper actor")
 * set it off in 4 to 13 of 160. That is only the first of two checks: the transcript is still read
 * for the name before anything is answered. Real voices and the glasses are UNKNOWN TO VERIFY.
 */
class OnDeviceNameSpotter private constructor(private val engine: KeywordSpotter) : NameSpotter {

    @Synchronized
    override fun hears(clip: PcmClip): Boolean {
        val stream = engine.createStream("")
        try {
            // Quiet at both ends, because the model reports a word a little after it has ended.
            val lead = clip.sampleRateHz * LEAD_MILLIS / 1_000
            val tail = clip.sampleRateHz * TAIL_MILLIS / 1_000
            val padded = FloatArray(lead + clip.samples.size + tail)
            for (i in clip.samples.indices) padded[lead + i] = clip.samples[i] / 32_768f
            stream.acceptWaveform(padded, clip.sampleRateHz)
            while (engine.isReady(stream)) {
                engine.decode(stream)
                if (engine.getResult(stream).keyword.isNotBlank()) return true
            }
            return false
        } finally {
            stream.release()
        }
    }

    override fun follow(sampleRateHz: Int): NameFollower = object : NameFollower {
        private val stream = synchronized(this@OnDeviceNameSpotter) { engine.createStream("") }
        private var heard = false
        private var started = false

        override fun hears(samples: ShortArray): Boolean {
            if (heard) return true
            synchronized(this@OnDeviceNameSpotter) {
                if (!started) stream.acceptWaveform(FloatArray(sampleRateHz * LEAD_MILLIS / 1_000), sampleRateHz)
                started = true
                stream.acceptWaveform(FloatArray(samples.size) { samples[it] / 32_768f }, sampleRateHz)
                while (!heard && engine.isReady(stream)) {
                    engine.decode(stream)
                    heard = engine.getResult(stream).keyword.isNotBlank()
                }
            }
            return heard
        }

        override fun release() = synchronized(this@OnDeviceNameSpotter) { stream.release() }
    }

    companion object {
        private const val TAG = "OnDeviceNameSpotter"
        private const val LEAD_MILLIS = 500
        private const val TAIL_MILLIS = 750

        /** Null when this phone cannot run it, which is a loss of privacy but not of function. */
        fun load(assets: AssetManager): NameSpotter? = try {
            OnDeviceNameSpotter(
                KeywordSpotter(
                    assets,
                    KeywordSpotterConfig(
                        modelConfig = OnlineModelConfig(
                            transducer = OnlineTransducerModelConfig(
                                encoder = "wake/encoder.onnx",
                                decoder = "wake/decoder.onnx",
                                joiner = "wake/joiner.onnx",
                            ),
                            tokens = "wake/tokens.txt",
                            numThreads = 1,
                        ),
                        keywordsFile = "wake/keywords.txt",
                        keywordsScore = 1.0f,
                        keywordsThreshold = 0.25f,
                        // The library's default here is 2, which misses a name run straight into the
                        // question. The measurements above are with 1.
                        numTrailingBlanks = 1,
                    ),
                ),
            )
        } catch (e: Throwable) {
            // A missing native library is an Error, not an Exception.
            Log.w(TAG, "Cannot spot the name on this phone: ${e::class.simpleName}")
            null
        }
    }
}
