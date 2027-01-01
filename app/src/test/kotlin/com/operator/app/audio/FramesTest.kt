package com.operator.app.audio

import com.operator.core.audio.AudioException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FramesTest {
    @Test
    fun `a microphone that stops giving sound is an error, after every whole frame it gave`() = runTest {
        val given = ArrayDeque(listOf(3, 0, 2, 4, 1))
        var next: Short = 0
        val frames = mutableListOf<List<Short>>()
        val error = runCatching {
            readFrames(4, { into, at, count ->
                val n = minOf(given.removeFirstOrNull() ?: 0, count)
                repeat(n) { into[at + it] = next++ }
                n
            }, { currentTime }) { frames += it.toList() }
        }.exceptionOrNull()
        assertTrue("$error", error is AudioException)
        assertEquals(listOf<List<Short>>(listOf(0, 1, 2, 3), listOf(4, 5, 6, 7)), frames)
        assertTrue("not before three seconds", currentTime in 3_000..3_100)
    }

    @Test
    fun `it can be closed while nothing is coming, and pauses shorter than a stall are waited out`() = runTest {
        var frames = 0
        val job = launch { readFrames(1, { into, at, _ -> if (currentTime in 2_900L..2_914L) { into[at] = 1; 1 } else 0 }, { currentTime }) { frames++; kotlinx.coroutines.delay(10) } }
        advanceTimeBy(5_000)
        assertEquals(1, frames)
        assertTrue(job.isActive)
        job.cancel()
        advanceTimeBy(10)
        assertTrue(job.isCompleted)
    }
}
