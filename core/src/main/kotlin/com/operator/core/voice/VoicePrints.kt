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

/** What came of teaching a voice. Only [Kept] keeps anything. */
sealed interface Taught {
    data object Kept : Taught

    /** Not a name a line could safely be shown under. */
    data object BadName : Taught

    /** Not exactly [VoicePrints.SAMPLES] clips of one person. */
    data object NotOneVoice : Taught

    /** It sounds like [name], who is already known: kept, the two would each hide the other. */
    data class TooLike(val name: String) : Taught

    /** [VoicePrints.MAX_VOICES] are known already. Each one more makes a stranger likelier to be taken for somebody. */
    data object Full : Taught
}

/**
 * The voices Operator has been taught, by the owner and one at a time (R-60).
 *
 * A voiceprint is biometric data. Nothing in here goes anywhere by itself: this class has no
 * network and no file, and [toString] gives a count and never numbers, so a stray log line cannot
 * spill one. Whoever holds it decides where [encode] is kept, and that is the phone only.
 *
 * A match is a guess that adds confidence. It is never a lock: nothing that needs Operator's name
 * may be done on a voice alone. A recording of a voice matches as the voice does.
 */
class VoicePrints(
    /** How alike a clip must be to the voice it is taken for. */
    private val threshold: Float = DEFAULT_THRESHOLD,
    /** How far the best voice must lead the next, so that two alike voices give nobody and not a coin toss. */
    private val margin: Float = DEFAULT_MARGIN,
    /** Which model made the numbers. Prints from another are not comparable, and are not read. */
    private val model: String = "",
) {
    private class Print(val name: String, val mean: FloatArray)

    private val prints = LinkedHashMap<String, Print>()

    /**
     * Learns the owner's own voice, replacing what was kept for it. The only way to the name
     * [OWNER]: [teach] refuses it, so nobody becomes "You" by being introduced.
     */
    @Synchronized
    fun teachOwner(samples: List<FloatArray>): Taught = keep(OWNER, samples)

    /** Learns [name]'s voice, replacing what was known under that name. */
    @Synchronized
    fun teach(name: String, samples: List<FloatArray>): Taught {
        val shown = nameOf(name) ?: return Taught.BadName
        return keep(shown, samples)
    }

    /** [teach], as yes or no. */
    fun enrol(name: String, samples: List<FloatArray>): Boolean = teach(name, samples) == Taught.Kept

    private fun keep(shown: String, samples: List<FloatArray>): Taught {
        // Exactly so many: the bar was measured for that number, and more of them let more strangers in.
        if (samples.size != SAMPLES) return Taught.NotOneVoice
        val size = samples.first().size
        if (size == 0 || samples.any { it.size != size }) return Taught.NotOneVoice
        if (prints.values.any { it.mean.size != size }) return Taught.NotOneVoice
        val units = samples.map { unit(it) ?: return Taught.NotOneVoice }
        val mean = unit(FloatArray(size) { i -> units.sumOf { it[i].toDouble() }.toFloat() }) ?: return Taught.NotOneVoice
        // Each against each, not against the middle: two people lie as near their middle as one does.
        for (i in units.indices) for (j in i + 1 until units.size) if (dot(units[i], units[j]) < threshold) return Taught.NotOneVoice
        val key = key(shown)
        prints.values.firstOrNull { key(it.name) != key && dot(it.mean, mean) >= threshold - margin }?.let { return Taught.TooLike(it.name) }
        if (key !in prints && prints.size >= MAX_VOICES) return Taught.Full
        prints[key] = Print(shown, mean)
        return Taught.Kept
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
    fun knows(name: String): Boolean = key(name) in prints

    @Synchronized
    fun forget(name: String): Boolean = prints.remove(key(name)) != null

    @Synchronized
    fun forgetAll() = prints.clear()

    /** In the order they were taught. */
    @Synchronized
    fun names(): List<String> = prints.values.map { it.name }

    /** For the phone's own storage and nowhere else. The model first, then one line a voice: the name, a tab, the numbers. */
    @Synchronized
    fun encode(): String = (listOf(HEADER + model) + prints.values.map { print ->
        val bytes = java.nio.ByteBuffer.allocate(print.mean.size * Float.SIZE_BYTES)
        print.mean.forEach(bytes::putFloat)
        Base64.getEncoder().encodeToString(print.name.toByteArray(Charsets.UTF_8)) + "\t" + Base64.getEncoder().encodeToString(bytes.array())
    }).joinToString("\n")

    /**
     * Replaces everything with what [text] holds. A line that cannot be read is left out, not
     * guessed at, and so is all of it when another model made it.
     */
    @Synchronized
    fun decode(text: String) {
        prints.clear()
        val lines = text.lines()
        if (lines.firstOrNull() != HEADER + model) return
        for (line in lines.drop(1)) {
            val parts = line.split('\t')
            if (parts.size != 2 || prints.size >= MAX_VOICES) continue
            val read = runCatching {
                val name = String(Base64.getDecoder().decode(parts[0]), Charsets.UTF_8)
                val bytes = java.nio.ByteBuffer.wrap(Base64.getDecoder().decode(parts[1]))
                name to FloatArray(bytes.remaining() / Float.SIZE_BYTES) { bytes.getFloat() }
            }.getOrNull() ?: continue
            val mean = unit(read.second) ?: continue
            val shown = if (read.first == OWNER) OWNER else nameOf(read.first) ?: continue
            if (prints.values.any { it.mean.size != mean.size }) continue
            prints[key(shown)] = Print(shown, mean)
        }
    }

    override fun toString(): String = "VoicePrints(${prints.size} known)"

    private fun key(name: String) = name.trim().lowercase()

    companion object {
        /** The name the owner's own voice is kept under. Only [teachOwner] keeps a voice under it. */
        const val OWNER = "You"

        /**
         * Measured with the bundled model, see docs/VOICES.md. Chosen so that a stranger is not
         * taken for somebody known; the price is that a known voice is sometimes "Someone".
         */
        const val DEFAULT_THRESHOLD = 0.60f
        const val DEFAULT_MARGIN = 0.05f

        /** How many clips a voice is learned from. The bar was measured for exactly this many. */
        const val SAMPLES = 3

        /** The owner and seven more. */
        const val MAX_VOICES = 8
        const val MAX_NAME = 30
        private const val HEADER = "voices 1\t"

        /** Names a line is shown under already, which a person must not be taught as. */
        private val taken = setOf("you", "me", "someone", "operator")
        private val allowed = Regex("""[\p{L}]+(?:[ '\u2019-][\p{L}]+)*""")

        /**
         * [said] as a name a transcript line can stand under, or null. One line of letters, with
         * single spaces, hyphens and apostrophes inside: a name with a colon or a new line in it
         * could pass itself off as somebody else's line.
         */
        fun nameOf(said: String): String? {
            val name = said.trim()
            if (name.length > MAX_NAME || !allowed.matches(name)) return null
            if (name.lowercase().split(' ', '-').any { it in taken }) return null
            return name
        }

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
