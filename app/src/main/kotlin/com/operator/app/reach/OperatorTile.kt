package com.operator.app.reach

import android.annotation.SuppressLint
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.operator.app.OperatorApplication
import com.operator.app.transcription.ListenStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Quick Settings: shows whether Operator is listening, and one tap asks. */
class OperatorTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var showing: Job? = null
    private val container get() = (application as OperatorApplication).container

    override fun onStartListening() {
        showing = scope.launch {
            combine(container.glassesAudio.session, container.stateManager.state, container.calls.active, container.glassesAway, combine(container.voice, container.listen.state, ::Pair)) { on, state, onCall, away, (speech, listen) ->
                if (!on) "Off" else if (state.muted) "Muted" else if (onCall) "On a call" else if (away) "Tap to use phone" else if (speech.busy) "Speaking" else if (listen.status == ListenStatus.TAKEN) "Mic in use" else if (listen.status.deaf) "Can't hear" else "Listening"
            }.distinctUntilChanged().collect { said ->
                qsTile?.apply {
                    state = if (said == "Listening" || said == "Speaking") Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                    subtitle = said
                    updateTile()
                }
            }
        }
    }

    override fun onStopListening() { showing?.cancel() }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        if (container.press()) return
        // A microphone may only be opened from a screen, so the app has to come up.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) startActivityAndCollapse(Ask.pending(this))
        else @Suppress("DEPRECATION") startActivityAndCollapse(Ask.intent(this))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
