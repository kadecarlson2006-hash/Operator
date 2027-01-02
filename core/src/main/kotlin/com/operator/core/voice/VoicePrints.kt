package com.operator.core.voice

import com.operator.core.audio.PcmClip
import java.util.Base64
import kotlin.math.sqrt

/**
 * Turns a clip of speech into numbers that lie close together for one voice and apart for two.
 * Null when it cannot: the clip is too short to tell a voice by, or this phone has no model.
 */
fun interface VoiceEmbedder {
    fun embed(clip: PcmClip): FloatArray?
}

/** Whose voice a clip is taken to be, and how alike it was (1 is identical, 0 is unrelated). */
data class VoiceMatch(val name: String, val score: Float)

/**
 * The voices Operator has been taught, by the owner and one at a time (R-60).
 *
 * A voiceprint is biometric data. Nothing in here goes anywhere by itself: this class has no
 * network and no file, and [toString] gives names and never numbers, so a stray log line cannot
 * spill one. Whoever holds it decides where [encode] is kept, and that is the phone only.
 *
 * A match is a guess that adds confidence. It is never a lock: nothing that needs Operator's name
 * may be done on a voice alone.
 */
class VoicePrints(
    /** How alike a clip must be to the voice it is taken for. */
    private val threshold: Float = DEFAULT_THRESHOLD,
    /** How far the best voice must lead the next, so that two alike voices give nobody and not a coin toss. */
    private val margin: Float = DEFAULT_MARGIN,
) {
    private class Print(val name: String, val mean: FloatArray)

    private val prints = LinkedHashMap<String, Print>()

    /**
     * Learns [name]'s voice from [samples], replacing what was known under that name. False, and
     * nothing kept, when there are too few samples, they are of different sizes, or they are not
     * alike enough among themselves to be one person speaking.
     */
    @Synchronized
    fun enrol(name: String, samples: List<FloatArray>): Boolean {
        val shown = name.trim()
        if (shown.isEmpty() || samples.size < MIN_SAMPLES) return false
        val size = samples.first().size
        if (size == 0 || samples.any { it.size != size }) return false
        if (prints.values.any { it.mean.size != size }) return false
        val units = samples.map { unit(it) ?: return false }
        val mean = unit(FloatArray(size) { i -> units.sumOf { it[i].toDouble() }.toFloat() }) ?: return false
        // Each against each, not against the middle: two people lie as near their middle as one does.
        for (i in units.indices) for (j in i + 1 until units.size) if (dot(units[i], units[j]) < threshold) return false
        prints[key(shown)] = Print(shown, mean)
        return true
    }

    /** Whose voice this is, or null when it is nobody known, or could as well be two of them. */
    @Synchronized
    fun match(embedding: FloatArray): VoiceMatch? {
        val heard = unit(embedding) ?: return null
        val scored = prints.values.filter { it.mean.size == heard.size }
            .map { VoiceMatch(it.name, dot(heard, it.mean)) }
            .sortedByDescending { it.score }
        val best = scored.firstOrNull()?.takeIf { it.score >= threshold } ?: return null
        val next = scored.getOrNull(1)
        return best.takeIf { next == null || best.score - next.score >= margin }
    }

    @Synchronized
    fun knows(name: String): Boolean = key(name.trim()) in prints

    @Synchronized
    fun forget(name: String): Boolean = prints.remove(key(name.trim())) != null

    @Synchronized
    fun forgetAll() = prints.clear()

    /** In the order they were taught. */
    @Synchronized
    fun names(): List<String> = prints.values.map { it.name }

    /** For the phone's own storage and nowhere else. One line a voice: the name, a tab, the numbers. */
    @Synchronized
    fun encode(): String = prints.values.joinToString("\n") { print ->
        val bytes = java.nio.ByteBuffer.allocate(print.mean.size * Float.SIZE_BYTES)
        print.mean.forEach(bytes::putFloat)
        Base64.getEncoder().encodeToString(print.name.toByteArray()) + "\t" + Base64.getEncoder().encodeToString(bytes.array())
    }

    /** Replaces everything with what [text] holds. A line that cannot be read is left out, not guessed at. */
    @Synchronized
    fun decode(text: String) {
        prints.clear()
        for (line in text.lineSequence()) {
            val parts = line.split('\t')
            if (parts.size != 2) continue
            val read = runCatching {
                val name = String(Base64.getDecoder().decode(parts[0]))
                val bytes = java.nio.ByteBuffer.wrap(Base64.getDecoder().decode(parts[1]))
                name to FloatArray(bytes.remaining() / Float.SIZE_BYTES) { bytes.getFloat() }
            }.getOrNull() ?: continue
            val mean = unit(read.second) ?: continue
            if (read.first.isBlank() || prints.values.any { it.mean.size != mean.size }) continue
            prints[key(read.first)] = Print(read.first, mean)
        }
    }

    override fun toString(): String = "VoicePrints(${prints.size} known)"

    private fun key(name: String) = name.lowercase()

    companion object {
        /** The name the owner's own voice is kept under. Nobody can be taught under it by voice command. */
        const val OWNER = "You"

        /**
         * Measured with the bundled model, see docs/VOICES.md. Chosen so that a stranger is not
         * taken for somebody known; the price is that a known voice is sometimes "Someone".
         */
        const val DEFAULT_THRESHOLD = 0.60f
        const val DEFAULT_MARGIN = 0.05f

        /** One clip says too little about a voice to keep it. */
        const val MIN_SAMPLES = 2

        private fun dot(a: FloatArray, b: FloatArray): Float {
            var sum = 0.0
            for (i in a.indices) sum += a[i] * b[i]
            return sum.toFloat()
        }

        /** The same direction at length one, or null for silence and for numbers that are not numbers. */
        private fun unit(v: FloatArray): FloatArray? {
            var squares = 0.0
            for (x in v) squares += x.toDouble() * x
            val length = sqrt(squares)
            if (!length.isFinite() || length < 1e-9) return null
            return FloatArray(v.size) { (v[it] / length).toFloat() }
        }
    }
}
