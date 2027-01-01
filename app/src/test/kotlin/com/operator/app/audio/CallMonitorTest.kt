package com.operator.app.audio

import android.media.AudioManager
import android.media.MediaRecorder.AudioSource
import org.junit.Assert.assertEquals
import org.junit.Test

class CallMonitorTest {
    @Test
    fun `a call is a call however it is made, and Operator's own microphone is not one`() {
        fun onCall(mode: Int, vararg recordings: Pair<Int, Int>) = CallMonitor.onCall(mode, recordings.toList(), own = setOf(7))
        assertEquals(listOf(true, true), listOf(AudioManager.MODE_IN_CALL, AudioManager.MODE_RINGTONE).map { onCall(it) })
        assertEquals(false, onCall(AudioManager.MODE_NORMAL))
        assertEquals("through the glasses", false, onCall(AudioManager.MODE_IN_COMMUNICATION, AudioSource.VOICE_COMMUNICATION to 7))
        assertEquals("a call in an app", true, onCall(AudioManager.MODE_IN_COMMUNICATION, AudioSource.VOICE_COMMUNICATION to 7, AudioSource.VOICE_COMMUNICATION to 9))
        assertEquals("another assistant", false, onCall(AudioManager.MODE_NORMAL, AudioSource.VOICE_RECOGNITION to 9))
    }

    @Test
    fun `another app has the microphone only when Operator's own recording is given silence`() {
        fun taken(vararg r: Pair<Int, Boolean>) = CallMonitor.taken(r.toList(), own = setOf(7, 8))
        assertEquals(true, taken(7 to true, 9 to false))
        assertEquals("the other one is", false, taken(7 to false, 9 to true))
        assertEquals("not listening", false, taken(9 to true))
        assertEquals("the old one is on its way out", false, taken(7 to true, 8 to false))
        assertEquals(false, taken())
    }
}
