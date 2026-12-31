package com.operator.core.audio

import kotlin.math.sqrt

/**
 * Energy-based voice activity detection over PCM-16 frames (Milestone 8).
 *
 * This is the privacy gate, not a quality feature: nothing is uploaded until this says a frame
 * contains speech, so silence never leaves the device (project rule: no permanent raw audio,
 * rolling in-memory buffers only). It is deliberately simple and deterministic — an RMS level
 * against an adaptive noise floor, with hysteresis so a single loud sample cannot open the gate
 * and a short pause mid-sentence cannot close it.
 *
 * UNKNOWN TO VERIFY: the thresholds below are estimates chosen to be testable, not values
 * measured on the glasses' microphone in a noisy room. See docs/RISKS_AND_UNKNOWNS.md item 33.
 */
class VoiceActivityDetector(
    /** RMS (0..1) must exceed the noise floor by this factor before a frame counts as speech. */
    private val activationFactor: Float = 3.0f,
    /** Absolute floor so a silent room with near-zero noise cannot be triggered by dither. */
    private val minimumRms: Float = 0.01f,
    /** Consecutive speech frames needed to open the gate. */
    private val onsetFrames: Int = 2,
    /** Consecutive non-speech frames needed to close it (mid-sentence pauses stay open). */
    private val hangoverFrames: Int = 12,
    /** How quickly the noise floor follows the room, per non-speech frame. */
    private val noiseAdaptation: Float = 0.05f,
    /**
     * Frames spent learning the room before the gate may open at all. Without this, starting up
     * inside a noisy room latches the gate open on the noise itself and Operator uploads the
     * whole room; the floor can never adapt because it only adapts while the gate is shut.
     *
     * The default is one second at the 20 ms frames the app uses (`ListenController.FRAME_SAMPLES`
     * is 320 at 16 kHz), and the length is the point. This was 8 frames - 160 ms - which is
     * shorter than a single syllable and shorter than most of the noises calibration exists to
     * measure, so a door closing or a momentary lull decided the floor for the whole session. A
     * second spans several noise events without being a wait anyone minds, and it is long enough
     * that "Learning the room" is actually visible on screen, which it was not before (risk 33).
     */
    private val calibrationFrames: Int = DEFAULT_CALIBRATION_FRAMES,
    /**
     * A floor already learned in this room, when the microphone was only closed for a moment.
     * [calibrationFrames] are then skipped over rather than learned from, which is worth a few
     * frames because a microphone that has just opened often begins with a pop.
     */
    private val knownNoiseFloor: Float? = null,
) {
    init {
        require(activationFactor > 1f) { "activationFactor must be > 1" }
        require(minimumRms > 0f) { "minimumRms must be > 0" }
        require(onsetFrames >= 1) { "onsetFrames must be >= 1" }
        require(hangoverFrames >= 1) { "hangoverFrames must be >= 1" }
        require(noiseAdaptation in 0f..1f) { "noiseAdaptation must be 0..1" }
        require(calibrationFrames >= 0) { "calibrationFrames must be >= 0" }
    }

    private val startingFloor = maxOf(minimumRms, knownNoiseFloor ?: minimumRms)

    /** The level of the room as currently understood. */
    var noiseFloor = startingFloor
        private set
    private var consecutiveSpeech = 0
    private var consecutiveSilence = 0
    private var framesSeen = 0
    private val calibrationLevels = ArrayList<Float>()

    /** True while the gate is open, i.e. while frames should be kept for transcription. */
    var speaking: Boolean = false
        private set

    /** True when the most recent frame was itself loud, rather than kept open by the hangover. */
    var lastFrameLoud: Boolean = false
        private set

    /** Level of the most recent frame, for the UI meter. */
    var lastRms: Float = 0f
        private set

    /**
     * Feeds one frame and returns whether it should be retained.
     *
     * The frame that opens the gate is retained, so an utterance is never clipped at its onset.
     */
    fun accept(frame: ShortArray): Boolean {
        val rms = rms(frame)
        lastRms = rms
        framesSeen++
        if (framesSeen <= calibrationFrames) {
            if (knownNoiseFloor != null) {
                lastFrameLoud = false
                return false
            }
            // The quiet end of what was heard, not the average. People press START and talk, and an
            // average took their voice for the room: they then had to shout over themselves.
            // Speech has gaps between syllables; a fan does not, so its quiet end is its level.
            calibrationLevels += rms
            noiseFloor = maxOf(minimumRms, calibrationLevels.sorted()[(calibrationLevels.size - 1) / 5])
            lastFrameLoud = false
            return false
        }
        val loud = rms >= minimumRms && rms >= noiseFloor * activationFactor
        lastFrameLoud = loud
        if (loud) {
            consecutiveSpeech++
            consecutiveSilence = 0
            if (!speaking && consecutiveSpeech >= onsetFrames) speaking = true
        } else {
            consecutiveSilence++
            consecutiveSpeech = 0
            // Only adapt to the room while it is quiet, so speech cannot raise the floor above itself.
            if (!speaking) noiseFloor = maxOf(minimumRms, noiseFloor * (1 - noiseAdaptation) + rms * noiseAdaptation)
            if (speaking && consecutiveSilence >= hangoverFrames) speaking = false
        }
        return speaking
    }

    /** Consecutive loud frames up to and including the latest. */
    val speechRun: Int get() = consecutiveSpeech

    /** Frames of trailing silence seen since the last speech frame. */
    val silenceRun: Int get() = consecutiveSilence

    /** True until the room has been learned; the gate cannot open before this clears. */
    val calibrating: Boolean get() = framesSeen < calibrationFrames

    /**
     * Accepts [level] as the sound of the room and closes the gate. The floor otherwise adapts only
     * while the gate is shut, so a fan switched on after calibration held it open indefinitely.
     */
    fun learnRoom(level: Float) {
        noiseFloor = maxOf(minimumRms, level)
        speaking = false
        lastFrameLoud = false
        consecutiveSpeech = 0
        consecutiveSilence = 0
    }

    fun reset() {
        noiseFloor = startingFloor
        consecutiveSpeech = 0
        consecutiveSilence = 0
        framesSeen = 0
        calibrationLevels.clear()
        speaking = false
        lastFrameLoud = false
        lastRms = 0f
    }

    companion object {
        /**
         * One second at 20 ms frames. Expressed in frames because the detector never sees a
         * sample rate, so the caller owns the arithmetic; anything using a different frame size
         * should pass its own value rather than inherit this one by accident.
         */
        const val DEFAULT_CALIBRATION_FRAMES = 50

        fun rms(frame: ShortArray): Float {
            if (frame.isEmpty()) return 0f
            var sum = 0.0
            for (s in frame) {
                val v = s / 32768.0
                sum += v * v
            }
            return sqrt(sum / frame.size).toFloat()
        }
    }
}
