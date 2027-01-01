package com.operator.core.audio

/**
 * When a question is over in a room that is never quiet (F-020).
 *
 * In a cafe or a car the voice gate stays open to its limit, and the question was sent seven seconds late with the room around it.
 * The voice that said the name is louder than the room, so once it has been gone for a while, compared with itself, that was all.
 * Used only after the name was heard, and while the gate is still open: in a quiet room the gate closes first.
 */
class QuestionEnd(private val lullFrames: Int, private val capFrames: Int) {
    private val recent = ArrayDeque<Float>()
    private val before = ArrayDeque<Float>()
    private var loudest = 0f
    private var since = 0
    private var lull = 0

    /** One frame of the utterance. True when it should be ended here. */
    fun over(level: Float, named: Boolean): Boolean {
        recent.addLast(level)
        if (recent.size > SYLLABLE_FRAMES) recent.removeFirst()
        val syllable = recent.average().toFloat()
        if (!named) {
            before.addLast(syllable)
            if (before.size > NAME_FRAMES) before.removeFirst()
            return false
        }
        if (since++ == 0) loudest = before.maxOrNull() ?: 0f
        loudest = maxOf(loudest, syllable)
        lull = if (syllable < loudest * GONE) lull + 1 else 0
        return lull >= lullFrames || since >= capFrames
    }

    private companion object {
        const val SYLLABLE_FRAMES = 10
        /** The name itself, which is reported a little late. */
        const val NAME_FRAMES = 60
        const val GONE = 0.45f
    }
}
