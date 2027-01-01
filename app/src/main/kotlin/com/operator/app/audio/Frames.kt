package com.operator.app.audio

import com.operator.core.audio.AudioException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

/**
 * Whole frames from a microphone, for as long as it gives any (R-51).
 *
 * [read] must not block. A blocking read on a microphone that Android has let go of may never return:
 * nothing could then close it, and Operator would go on saying it was listening. One that has given
 * nothing for [stallMillis] is an error like any other, and is opened again.
 */
internal suspend fun readFrames(
    size: Int,
    read: (ShortArray, Int, Int) -> Int,
    clock: () -> Long,
    stallMillis: Long = STALL_MILLIS,
    onFrame: suspend (ShortArray) -> Unit,
): Nothing {
    var frame = ShortArray(size)
    var filled = 0
    var lastAt = clock()
    while (true) {
        currentCoroutineContext().ensureActive()
        val got = read(frame, filled, size - filled)
        if (got < 0) throw AudioException("AudioRecord.read error $got")
        if (got == 0) {
            if (clock() - lastAt >= stallMillis) throw AudioException("The microphone went silent")
            delay(POLL_MILLIS)
            continue
        }
        lastAt = clock()
        filled += got
        if (filled == size) {
            onFrame(frame)
            frame = ShortArray(size)
            filled = 0
            // Being slow to take a frame is not the microphone's silence.
            lastAt = clock()
        }
    }
}

private const val STALL_MILLIS = 3_000L
private const val POLL_MILLIS = 15L
