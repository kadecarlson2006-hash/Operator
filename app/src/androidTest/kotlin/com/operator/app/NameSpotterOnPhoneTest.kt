package com.operator.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.operator.app.wake.OnDeviceNameSpotter
import com.operator.core.audio.PcmClip
import com.operator.core.audio.WavFile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The real model, on Android, with a computer-generated voice. */
@RunWith(AndroidJUnit4::class)
class NameSpotterOnPhoneTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun clip(name: String): PcmClip =
        WavFile.parse(instrumentation.context.assets.open(name).use { it.readBytes() })!!

    @Test
    fun hearsItsNameAndNothingElse() {
        val spotter = checkNotNull(OnDeviceNameSpotter.load(instrumentation.targetContext.assets)) { "the model did not load" }
        assertTrue(spotter.hears(clip("hey-operator.wav")))
        assertFalse(spotter.hears(clip("room-talk.wav")))
        for ((name, expected) in listOf("hey-operator.wav" to true, "room-talk.wav" to false)) {
            val said = clip(name)
            val follower = checkNotNull(spotter.follow(said.sampleRateHz))
            val quiet = ShortArray(said.sampleRateHz)
            val at = (said.samples + quiet).toList().chunked(said.sampleRateHz / 50).indexOfFirst { follower.hears(it.toShortArray()) }
            follower.release()
            assertTrue("$name as it is said, heard at frame $at", (at >= 0) == expected)
            android.util.Log.w("NameSpotterOnPhoneTest", "$name: heard ${at * 20} ms in, of ${said.durationMillis} ms")
        }
        assertTrue("and again afterwards", spotter.hears(clip("hey-operator.wav")))
    }
}
