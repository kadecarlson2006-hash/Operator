package com.operator.app.reach

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent

/** What a Bluetooth remote, ring or headset button sends. */
val REMOTE_KEYS = setOf(
    KeyEvent.KEYCODE_HEADSETHOOK,
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
    KeyEvent.KEYCODE_MEDIA_PLAY,
    KeyEvent.KEYCODE_MEDIA_PAUSE,
    KeyEvent.KEYCODE_MEDIA_NEXT,
    KeyEvent.KEYCODE_MEDIA_PREVIOUS,
)

/** Those that ask something of Operator. Next and previous belong to the music. */
val PRESS_KEYS = REMOTE_KEYS - setOf(KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS)

/**
 * A headset's button while Operator is listening with the screen off (R-30).
 *
 * Android gives media buttons to whichever app last played sound. Music that is playing keeps its
 * button: the press is handed back. Music that was paused before Operator last spoke does not get it
 * back until it is started on the phone. Whether the glasses send their taps here at all is UNKNOWN
 * TO VERIFY.
 */
class HeadsetButton(
    context: Context,
    private val speaking: () -> Boolean,
    private val onDown: (Int) -> Unit,
    private val onUp: (Int) -> Unit,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var wanted = false
    private val session by lazy {
        MediaSession(context, "Operator").apply {
            setCallback(
                object : MediaSession.Callback() {
                    override fun onMediaButtonEvent(intent: Intent): Boolean {
                        @Suppress("DEPRECATION")
                        val event = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
                        return pressed(event)
                    }
                },
                handler,
            )
        }
    }

    /** Holds the button for as long as Operator is listening, and muted too, because it is how to unmute with the phone put away. */
    fun hold(on: Boolean) {
        if (on == wanted) return
        wanted = on
        if (on) show(speaking())
        session.isActive = on
    }

    /** Playing only while there is something to hear: "playing" all day keeps the button from music that was paused. */
    fun show(speaking: Boolean) {
        if (!wanted) return
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
                .setState(if (speaking) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                .build(),
        )
    }

    private fun pressed(event: KeyEvent): Boolean {
        if (event.keyCode !in PRESS_KEYS) return false
        if (audio?.isMusicActive == true && !speaking()) {
            session.isActive = false
            audio.dispatchMediaKeyEvent(event)
            handler.postDelayed({ session.isActive = wanted }, HAND_BACK_MILLIS)
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) onDown(event.keyCode)
        if (event.action == KeyEvent.ACTION_UP) onUp(event.keyCode)
        return true
    }

    private companion object {
        /** Next and previous belong to music, and mean nothing to Operator. */
        const val HAND_BACK_MILLIS = 300L
    }
}
