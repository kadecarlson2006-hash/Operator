package com.operator.core.audio

/**
 * Turns a stream of PCM-16 frames into complete utterances (Milestone 8).
 *
 * Everything here is a bounded in-memory buffer that is dropped as soon as a segment is emitted
 * or discarded: no ambient audio is ever written to disk, and audio the detector never opened the
 * gate for is not retained at all. A small pre-roll ring is kept so that the first syllable — the
 * one that opened the gate — survives, and nothing older than that ring is remembered.
 *
 * @param preRollFrames frames kept before the gate opens so utterances are not clipped.
 * @param minSpeechMillis utterances with less *sound* than this are discarded as coughs, clicks, or
 *   knocks. The quiet the hangover keeps is not counted: at 700 ms it carried a 40 ms click past
 *   any reasonable minimum, which is how every buzz of the phone came to be uploaded.
 * @param maxSegmentMillis hard cap; a long monologue is cut here rather than buffered forever.
 */
class SpeechSegmenter(
    private val sampleRateHz: Int,
    private val frameSamples: Int,
    private val detector: VoiceActivityDetector = VoiceActivityDetector(),
    private val preRollFrames: Int = 4,
    private val minSpeechMillis: Long = 350,
    private val maxSegmentMillis: Long = 20_000,
    /**
     * Asked before a sound is thrown away as the room. Bluetooth headsets lift the gaps between
     * syllables, which can make a long sentence look like steady noise, and losing a question is
     * worse than sending a hum.
     */
    private val spares: (PcmClip) -> Boolean = { false },
) {
    init {
        require(sampleRateHz > 0) { "sampleRateHz must be > 0" }
        require(frameSamples > 0) { "frameSamples must be > 0" }
        require(preRollFrames >= 0) { "preRollFrames must be >= 0" }
        require(minSpeechMillis >= 0) { "minSpeechMillis must be >= 0" }
        require(maxSegmentMillis > minSpeechMillis) { "maxSegmentMillis must exceed minSpeechMillis" }
    }

    private val preRoll = ArrayDeque<ShortArray>()
    private var current: MutableList<ShortArray>? = null
    private var speechFrames = 0

    /** Decided once for each utterance: it is wanted, however steady it sounds. */
    private var spared = false

    /** Level of each loud frame in the utterance, to tell speech from something merely loud. */
    private val loudLevels = mutableListOf<Float>()

    /** Level of every frame in the utterance, quiet ones included, to see whether it ever dips. */
    private val levels = mutableListOf<Float>()

    /** Sounds judged to be the room rather than a voice. Shown, because a wrong judgement loses words. */
    var discardedAsNoise = 0
        private set

    private val frameMillis: Long get() = frameSamples * 1000L / sampleRateHz
    private val maxFrames: Int get() = (maxSegmentMillis / frameMillis).toInt().coerceAtLeast(1)

    /** True while an utterance is being captured. Drives the "listening" indicator. */
    val capturing: Boolean get() = current != null

    /** What has been captured of it so far, from before the first word. */
    val captured: List<ShortArray> get() = current.orEmpty()

    /** Level of the most recent frame (0..1), for a level meter. */
    val level: Float get() = detector.lastRms

    /**
     * Feeds one frame. Returns a finished utterance when the speaker stops (or the cap is hit),
     * otherwise null. Frames outside speech are dropped immediately.
     */
    fun accept(frame: ShortArray): PcmClip? {
        val keep = detector.accept(frame)
        if (keep) {
            val segment = current ?: mutableListOf<ShortArray>().also { started ->
                started.addAll(preRoll)
                preRoll.clear()
                current = started
                // The onset frames before the gate opened were loud too, and sit in the pre-roll.
                speechFrames = (detector.speechRun - 1).coerceAtLeast(0)
            }
            segment.add(frame)
            levels += detector.lastRms
            if (detector.lastFrameLoud) {
                speechFrames++
                loudLevels += detector.lastRms
            }
            // Checked while it is still going, because a noise that does not stop never ends the
            // segment: it would be uploaded twenty seconds at a time for as long as it lasted.
            if (loudLevels.size >= roomFrames && loudLevels.size % roomFrames == 0 && isSteady(loudLevels) && !spare(segment)) {
                detector.learnRoom(loudLevels.average().toFloat())
                discardedAsNoise++
                discard()
                return null
            }
            if (levels.size % unbrokenFrames == 0 && neverDips(levels.takeLast(unbrokenFrames)) && !spare(segment)) {
                detector.learnRoom(levels.takeLast(unbrokenFrames).average().toFloat())
                discardedAsNoise++
                discard()
                return null
            }
            if (segment.size >= maxFrames) return finish()
            return null
        }
        val segment = current
        if (segment != null) {
            // Trailing silence inside the hangover is part of the utterance; the detector has
            // already closed the gate by the time we get here, so this is the end of it.
            return finish()
        }
        rememberPreRoll(frame)
        return null
    }

    /** Ends any utterance in progress, e.g. when the user releases push-to-talk. */
    fun flush(): PcmClip? = finish()

    fun reset() {
        preRoll.clear()
        discard()
        detector.reset()
    }

    private fun rememberPreRoll(frame: ShortArray) {
        if (preRollFrames == 0) return
        preRoll.addLast(frame)
        while (preRoll.size > preRollFrames) preRoll.removeFirst()
    }

    private fun discard() {
        current = null
        speechFrames = 0
        spared = false
        loudLevels.clear()
        levels.clear()
    }

    /** Two seconds without variation is the room, not a person. */
    private val roomFrames: Int get() = (2_000 / frameMillis).toInt()

    private val unbrokenFrames: Int get() = (4_000 / frameMillis).toInt()

    private fun finish(): PcmClip? {
        val segment = current ?: return null
        val speechMillis = speechFrames * frameMillis
        val steady = speechMillis >= minSpeechMillis && isSteady(loudLevels) && !spare(segment)
        discard()
        // Too short to be speech either way: a click, a knock, a chair. Discard it, do not upload it.
        if (speechMillis < minSpeechMillis) return null
        // Loud but unvarying: a phone vibrating on a table, a motor, a tone.
        if (steady) {
            discardedAsNoise++
            return null
        }
        return clipOf(segment)
    }

    private fun spare(segment: List<ShortArray>): Boolean {
        if (!spared) spared = spares(clipOf(segment))
        return spared
    }

    private fun clipOf(segment: List<ShortArray>): PcmClip {
        val samples = ShortArray(segment.sumOf { it.size })
        var offset = 0
        for (f in segment) {
            f.copyInto(samples, offset)
            offset += f.size
        }
        return PcmClip(samples = samples, sampleRateHz = sampleRateHz, channels = 1)
    }

    internal companion object {
        private const val EDGE_FRAMES = 2
        private const val MIN_FRAMES_TO_JUDGE = 6
        private const val LONG_FRAMES = 50
        private const val SHORT_STEADINESS = 0.06
        private const val LONG_STEADINESS = 0.20
        private const val UNBROKEN = 0.55

        /**
         * Whether four seconds passed without a real dip. Noise can vary a great deal, which
         * [isSteady] misses, yet never fall away the way speech does between syllables. Measured
         * as the quietest tenth over the median: 0.67-0.77 for noise varying by 40% and for slow
         * swells; for unbroken speech, over 0.55 in 0.6% of two-second windows at 15 dB of noise.
         * Gusts of wind (0.38) and a crowd's talk (0.3-0.76) do dip, and still get through.
         */
        fun neverDips(levels: List<Float>): Boolean {
            val sorted = levels.sorted()
            return sorted[sorted.size / 10] > UNBROKEN * sorted[sorted.size / 2]
        }

        /**
         * Whether a run of loud frames holds one level, which speech does not: syllables rise and
         * fall. Measured as standard deviation over mean, on 240 synthetic utterances in 20 voices
         * speech was never below 0.42, against 0.01 for a buzz and 0.04-0.19 for fans and rumble.
         * Short runs get a far stricter limit, since a single held vowel can be fairly even, and
         * mistaking a word for a noise loses it. Not yet measured against a real phone's vibration.
         */
        fun isSteady(levels: List<Float>): Boolean {
            val body = levels.drop(EDGE_FRAMES).dropLast(EDGE_FRAMES)
            if (body.size < MIN_FRAMES_TO_JUDGE) return false
            val mean = body.average()
            val deviation = kotlin.math.sqrt(body.sumOf { (it - mean) * (it - mean) } / body.size)
            return deviation / mean < if (body.size < LONG_FRAMES) SHORT_STEADINESS else LONG_STEADINESS
        }
    }
}
