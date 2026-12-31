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
        assertTrue("and again afterwards", spotter.hears(clip("hey-operator.wav")))
    }
}
