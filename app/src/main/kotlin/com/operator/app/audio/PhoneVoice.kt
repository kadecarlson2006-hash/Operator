package com.operator.app.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.operator.core.audio.PcmClip
import com.operator.core.audio.WavFile
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * The phone's own voice, for the few things that must be said when the real one cannot be reached.
 *
 * The lines are recorded once when the app starts and played like any other cue, so they reach the
 * glasses by the same path and the microphone knows to ignore them.
 */
class PhoneVoice(private val context: Context) {
    private val ready = ConcurrentHashMap<String, PcmClip>()
    private val batches = AtomicInteger()

    init {
        // Left by a crash. They may be reminders, in words.
        runCatching { context.cacheDir.listFiles { _, name -> name.startsWith("phone-voice-") }?.forEach { it.delete() } }
    }

    /** The recording, or null when this phone has no voice installed or it is not ready yet. */
    fun line(text: String): PcmClip? = ready[text]

    fun prepare(lines: List<String>) {
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) record(engine, lines) }
    }

    /** No longer going to be said. */
    fun drop(line: String) { ready.remove(line) }

    private fun record(voice: TextToSpeech, lines: List<String>) {
        // More than one may be recording at once.
        val batch = batches.incrementAndGet()
        fun fileFor(id: String) = File(context.cacheDir, "phone-voice-$batch-$id.wav")
        voice.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = Unit
            override fun onDone(id: String) {
                runCatching { WavFile.parse(fileFor(id).readBytes()) }.getOrNull()?.let { ready[lines[id.toInt()]] = it }
                finish(id)
            }

            @Deprecated("Required by the platform", ReplaceWith("onError(id, 0)"))
            override fun onError(id: String) {
                Log.w(TAG, "The phone's voice could not record a line")
                finish(id)
            }

            private fun finish(id: String) {
                fileFor(id).delete()
                if (id.toInt() == lines.lastIndex) voice.shutdown()
            }
        })
        lines.forEachIndexed { i, text -> voice.synthesizeToFile(text, null, fileFor("$i"), "$i") }
    }

    private companion object { const val TAG = "PhoneVoice" }
}
