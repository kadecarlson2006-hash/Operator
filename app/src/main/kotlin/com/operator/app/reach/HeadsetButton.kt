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
 * Whose a press is. All of it goes where its beginning went: pausing music with a slow press left the end of it to Operator, which was
 * muted, and took it for a wish to be unmuted.
 */
class PressRoute {
    enum class To { MUSIC, OPERATOR, NOBODY }

    private val handed = mutableSetOf<Int>()

    fun of(key: Int, up: Boolean, repeat: Boolean, cancelled: Boolean, music: Boolean): To = when {
        up && handed.remove(key) || repeat && key in handed -> To.MUSIC
        cancelled -> To.NOBODY
        music -> To.MUSIC.also { if (!up) handed += key }
        else -> To.OPERATOR.also { if (!up) handed -= key }
    }
}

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
    private val onCancelled: () -> Unit,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val route = PressRoute()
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
        // The end of a press begun before this will not come here, so its beginning must not wait for one.
        if (!on) onCancelled()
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
        val to = route.of(event.keyCode, event.action == KeyEvent.ACTION_UP, event.repeatCount > 0, event.isCanceled, music = audio?.isMusicActive == true && !speaking())
        if (to == PressRoute.To.MUSIC) {
            session.isActive = false
            audio?.dispatchMediaKeyEvent(event)
            handler.postDelayed({ session.isActive = wanted }, HAND_BACK_MILLIS)
            return true
        }
        if (to == PressRoute.To.NOBODY) { onCancelled(); return true }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) onDown(event.keyCode)
        if (event.action == KeyEvent.ACTION_UP) onUp(event.keyCode)
        return true
    }

    private companion object {
        const val HAND_BACK_MILLIS = 300L
    }
}
