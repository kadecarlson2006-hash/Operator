package com.operator.core.audio

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpeechSegmenterTest {

    private fun silence() = ShortArray(FRAME)

    /** Stands in for speech, so its level rises and falls the way syllables do. */
    private var syllable = 0
    private fun tone(amplitude: Float = 0.4f): ShortArray = steadyTone(amplitude * (0.4f + 0.6f * (syllable++ % 5) / 4))

    private fun steadyTone(amplitude: Float = 0.4f) =
        ShortArray(FRAME) { i -> (sin(2 * PI * 300 * i / RATE) * amplitude * Short.MAX_VALUE).toInt().toShort() }

    private fun segmenter(
        minSpeechMillis: Long = 100,
        maxSegmentMillis: Long = 2_000,
        preRollFrames: Int = 4,
    ) = SpeechSegmenter(
        sampleRateHz = RATE,
        frameSamples = FRAME,
        detector = VoiceActivityDetector(onsetFrames = 2, hangoverFrames = 4, calibrationFrames = 2),
        preRollFrames = preRollFrames,
        minSpeechMillis = minSpeechMillis,
        maxSegmentMillis = maxSegmentMillis,
    )

    /** Feeds calibration frames so the detector has learned the (silent) room. */
    private fun SpeechSegmenter.settle() = repeat(12) { assertNull(accept(silence())) }

    @Test
    fun `silence alone never produces a segment`() {
        val s = segmenter()
        repeat(100) { assertNull(s.accept(silence())) }
        assertFalse(s.capturing)
    }

    @Test
    fun `an utterance is emitted once the speaker stops`() {
        val s = segmenter()
        s.settle()
        repeat(20) { assertNull(s.accept(tone())) }
        assertTrue(s.capturing)
        // Hangover is 4 frames; the fourth silent frame closes the gate and emits.
        assertNull(s.accept(silence()))
        assertNull(s.accept(silence()))
        assertNull(s.accept(silence()))
        val clip = s.accept(silence())
        assertNotNull(clip)
        assertEquals(RATE, clip.sampleRateHz)
        assertEquals(1, clip.channels)
        assertFalse(s.capturing)
    }

    @Test
    fun `the pre-roll keeps the frames just before the gate opened`() {
        fun capture(preRollFrames: Int): PcmClip {
            val s = segmenter(preRollFrames = preRollFrames)
            s.settle()
            repeat(20) { s.accept(tone()) }
            repeat(3) { s.accept(silence()) }
            return assertNotNull(s.accept(silence()), "the hangover should have closed the gate")
        }

        val withPreRoll = capture(preRollFrames = 4)
        val without = capture(preRollFrames = 0)

        assertEquals(
            4 * FRAME,
            withPreRoll.samples.size - without.samples.size,
            "the pre-roll should add exactly the frames captured before the gate opened",
        )
    }

    @Test
    fun `a click shorter than the minimum is discarded rather than uploaded`() {
        val s = segmenter(minSpeechMillis = 300) // 15 frames at 20 ms
        s.settle()
        repeat(3) { s.accept(tone(0.9f)) }
        repeat(4) { assertNull(s.accept(silence()), "a 60 ms knock is not an utterance") }
        assertFalse(s.capturing)
    }

    @Test
    fun `a monologue is cut at the maximum segment length`() {
        val s = segmenter(maxSegmentMillis = 400) // 20 frames at 20 ms
        s.settle()
        var emitted: PcmClip? = null
        repeat(40) { if (emitted == null) emitted = s.accept(tone()) }
        val clip = assertNotNull(emitted, "a speaker who never stops must still be cut")
        assertTrue(clip.durationMillis <= 500, "segment was ${clip.durationMillis} ms")
    }

    @Test
    fun `flush ends an utterance in progress`() {
        val s = segmenter()
        s.settle()
        repeat(20) { s.accept(tone()) }
        assertTrue(s.capturing)
        val clip = assertNotNull(s.flush())
        assertTrue(clip.samples.isNotEmpty())
        assertFalse(s.capturing)
        assertNull(s.flush(), "a second flush has nothing left to emit")
    }

    @Test
    fun `flush with nothing captured returns null`() {
        val s = segmenter()
        s.settle()
        assertNull(s.flush())
    }

    @Test
    fun `two utterances separated by silence are emitted separately`() {
        val s = segmenter()
        s.settle()
        repeat(20) { s.accept(tone()) }
        repeat(3) { s.accept(silence()) }
        val first = assertNotNull(s.accept(silence()))
        repeat(20) { s.accept(tone()) }
        repeat(3) { s.accept(silence()) }
        val second = assertNotNull(s.accept(silence()))
        assertTrue(first.samples.isNotEmpty() && second.samples.isNotEmpty())
    }

    @Test
    fun `a buzz is discarded however loud it is`() {
        val s = segmenter()
        s.settle()
        repeat(20) { assertNull(s.accept(steadyTone())) }
        repeat(10) { assertNull(s.accept(silence()), "a phone vibrating on a table is not speech") }
    }

    @Test
    fun `a noise that starts and never stops becomes the room`() {
        val s = segmenter(maxSegmentMillis = 20_000)
        s.settle()
        repeat(150) { assertNull(s.accept(steadyTone(0.1f))) }
        assertFalse(s.capturing, "three seconds of a fan must not hold the gate open")
        repeat(20) { assertNull(s.accept(tone(0.9f))) }
        assertTrue(s.capturing, "and someone speaking over it is still heard")
    }

    @Test
    fun `sound is counted, not the pause kept after it`() {
        val s = SpeechSegmenter(RATE, FRAME, VoiceActivityDetector(hangoverFrames = 35, calibrationFrames = 2), minSpeechMillis = 180)
        s.settle()
        repeat(3) { s.accept(tone()) }
        repeat(60) { assertNull(s.accept(silence()), "60 ms of sound is a click, whatever follows it") }
        repeat(12) { s.accept(tone()) }
        assertNotNull((1..60).firstNotNullOfOrNull { s.accept(silence()) }, "240 ms is a short word")
    }

    private companion object {
        const val RATE = 16_000
        const val FRAME = 320 // 20 ms
    }

    /** Two minutes of [level] per frame; returns how many clips would have been uploaded. */
    private fun uploads(level: (Int) -> Float): Int {
        val s = SpeechSegmenter(16_000, 320, VoiceActivityDetector(calibrationFrames = 0), minSpeechMillis = 180)
        return (0 until 6_000).count { s.accept(steadyTone(level(it))) != null }
    }

    @Test
    fun `noise that varies but never falls away is not uploaded`() {
        val random = kotlin.random.Random(1)
        assertEquals(0, uploads { 0.1f * (0.6f + 0.8f * random.nextFloat()) })
        assertTrue(uploads { (0.10 + 0.04 * kotlin.math.sin(it / 200.0)).toFloat() } <= 1)
    }

    @Test
    fun `a long sentence with gaps between syllables is kept`() {
        assertTrue(uploads { if (it % 10 < 7) 0.1f + 0.06f * (it % 10) else 0.02f } > 0)
    }

    @Test
    fun `a long sentence that sounds steady is kept when it is wanted, and only then`() {
        fun clips(wanted: Boolean): List<PcmClip> {
            var asked = 0
            val s = SpeechSegmenter(RATE, FRAME, VoiceActivityDetector(onsetFrames = 2, hangoverFrames = 4, calibrationFrames = 2),
                minSpeechMillis = 100, maxSegmentMillis = 20_000, spares = { asked++; wanted })
            s.settle()
            // Eight seconds whose gaps stay at 60% of the syllables, as a headset's gain control leaves them.
            val spoken = (0 until 8_000 / (FRAME * 1_000 / RATE)).mapNotNull { s.accept(steadyTone(if (it % 10 < 6) 0.4f else 0.24f)) }
            val clips = spoken + (0 until 8).mapNotNull { s.accept(silence()) }
            assertTrue(asked in 1..3, "decided once for the utterance, not every frame: $asked")
            return clips
        }
        assertTrue(clips(wanted = true).single().durationMillis >= 8_000)
        assertTrue(clips(wanted = false).isEmpty())
    }
}
