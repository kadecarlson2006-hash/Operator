package com.operator.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import android.view.KeyEvent
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.operator.app.permissions.BluetoothPermission
import com.operator.app.permissions.CalendarPermission
import com.operator.app.permissions.MicrophonePermission
import com.operator.app.reach.Ask
import com.operator.app.reach.REMOTE_KEYS
import com.operator.app.ui.OperatorActions
import com.operator.app.ui.Front
import com.operator.app.ui.OperatorViewModel
import com.operator.app.ui.theme.OperatorTheme

class MainActivity : ComponentActivity() {
    /** Opened by something that means "I'm asking now". */
    private var pressed by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Ask.pressed(intent)?.let { pressed = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The screen is black whatever the phone's theme, so what is drawn over it is light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        // Not when the same screen is being made again.
        if (savedInstanceState == null) pressed = Ask.pressed(intent)
        val container = (application as OperatorApplication).container
        setContent {
            OperatorTheme {
                val viewModel: OperatorViewModel = viewModel(factory = OperatorViewModel.factory(container))
                OperatorRoot(viewModel, this)
                LaunchedEffect(pressed) {
                    val what = pressed ?: return@LaunchedEffect
                    pressed = null
                    if (what == Ask.RESUME) viewModel.resume(this@MainActivity) else viewModel.ask(this@MainActivity)
                }
            }
        }
    }

    /**
     * Milestone 15: a physical button, when one is connected.
     *
     * Only the keys a remote or headset actually sends are taken. Everything else - volume, back,
     * the rest - is handed straight to `super`, because an app that swallows the volume keys is a
     * worse neighbour than one without a remote.
     *
     * Foreground only. With the screen off, [com.operator.app.reach.HeadsetButton] has them.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val container = (application as OperatorApplication).container
        // repeatCount > 0 is the platform auto-repeating a held key. The mapper measures the hold
        // itself from down to up, so the repeats are noise.
        if (keyCode in REMOTE_KEYS && (event?.repeatCount ?: 0) == 0) {
            return container.remote.onKeyDown(keyCode)
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val container = (application as OperatorApplication).container
        if (keyCode in REMOTE_KEYS) return container.remote.onKeyUp(keyCode)
        return super.onKeyUp(keyCode, event)
    }

    override fun onPause() {
        super.onPause()
        // Drop any half-finished gesture rather than letting a tap fire when the screen returns.
        (application as OperatorApplication).container.remote.reset()
    }
}

/** A permission answered sooner than this was never put to the user. */
private const val NOT_SHOWN_MILLIS = 400L

/** Asked for together, in this order. Only the microphone is essential. */
private val NEEDED = listOfNotNull(
    MicrophonePermission.PERMISSION,
    BluetoothPermission.PERMISSION,
    Manifest.permission.POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU },
).toTypedArray()

@Composable
private fun OperatorRoot(viewModel: OperatorViewModel, activity: Activity) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val microphoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    val bluetoothLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    // Milestone 11: without this the "Operator is listening" notification is silently suppressed
    // on API 33+, leaving no visible sign that the microphone is open. Listening starts either
    // way; the user is simply asked first so the sign is there.
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.startListening(activity)
    }

    // Asked for when the user first asks about their calendar, and no sooner.
    var calendarAskedAt by remember { mutableStateOf(0L) }
    val calendarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { given ->
        viewModel.calendarAsked()
        // Refused faster than anyone could read it: Android no longer shows the question, so the only way left is its settings.
        if (!given && SystemClock.elapsedRealtime() - calendarAskedAt < NOT_SHOWN_MILLIS) {
            Toast.makeText(activity, "To let Operator read your calendar, tap Permissions, then Calendar.", Toast.LENGTH_LONG).show()
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)))
        }
    }
    val calendarWanted by viewModel.calendarWanted.collectAsStateWithLifecycle()
    LaunchedEffect(calendarWanted) { if (calendarWanted) { calendarAskedAt = SystemClock.elapsedRealtime(); calendarLauncher.launch(CalendarPermission.PERMISSION) } }

    var blocked by rememberSaveable { mutableStateOf(false) }
    var refusals by rememberSaveable { mutableStateOf(0) }

    // Closing the question without answering looks just like "never ask again", the first time.
    fun answered(given: Map<String, Boolean>) {
        val refused = given[MicrophonePermission.PERMISSION] == false
        if (refused) refusals++
        blocked = refused && refusals > 1 && !activity.shouldShowRequestPermissionRationale(MicrophonePermission.PERMISSION)
    }

    // START asks for everything it needs at once. Only the microphone is essential.
    val startLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        answered(it)
        viewModel.refreshPermissions()
        if (ContextCompat.checkSelfPermission(activity, MicrophonePermission.PERMISSION) == PackageManager.PERMISSION_GRANTED) {
            viewModel.start(activity)
        }
    }

    // The first-run step asks without starting.
    val allowLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { given ->
        answered(given)
        viewModel.refreshPermissions()
    }

    // Re-check permissions and routes whenever the screen comes back (e.g. from system settings).
    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermissions()
        // Milestone 11: listening deliberately survives leaving the screen — that is the point of
        // the foreground service, and it is not "behind the user's back" because the ongoing
        // notification says Operator is listening and stops it in one tap.
        //
        // Speaking outside a listening session has no notification, so it must not carry on out of
        // sight. The loopback test stops too.
        onPauseOrDispose { viewModel.onScreenLeft() }
    }

    val actions = remember(viewModel, activity, notificationLauncher, startLauncher) {
        OperatorActions(
            onActivate = viewModel::activate,
            onStandby = viewModel::standby,
            onCommentNow = viewModel::commentNow,
            onToggleMute = viewModel::toggleMute,
            onSelectMode = viewModel::setMode,
            onSelectWit = viewModel::setWit,
            onRequestMicrophone = { microphoneLauncher.launch(MicrophonePermission.PERMISSION) },
            onRequestBluetooth = { bluetoothLauncher.launch(BluetoothPermission.PERMISSION) },
            onSelectInput = viewModel::selectInput,
            onSelectOutput = viewModel::selectOutput,
            onRecordTest = viewModel::recordTest,
            onPlayTest = viewModel::playTest,
            onStopAudio = viewModel::stopAudio,
            onDiscardClip = viewModel::discardClip,
            onRefresh = viewModel::refreshPermissions,
            onClearRouteLog = viewModel::clearRouteLog,
            onGlassesAction = { action -> viewModel.runGlassesAction(action, activity) },
            onAskPromptChange = viewModel::setAskPrompt,
            onAskSend = viewModel::sendAsk,
            onAskClear = viewModel::clearAsk,
            onSpeakAnswer = viewModel::speakAnswer,
            onStopSpeaking = viewModel::stopSpeaking,
            onStart = {
                // Those already granted are not asked for again, and the answer comes straight back.
                startLauncher.launch(NEEDED)
            },
            onSetAddress = viewModel::setAddress,
            onStartListening = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.startListening(activity)
                }
            },
            onStopListening = { viewModel.stopListening(activity) },
            onClearTranscripts = viewModel::clearTranscripts,
            onConsiderCommenting = viewModel::considerCommenting,
            onClearDecision = viewModel::clearDecision,
            onSendFeedback = viewModel::sendFeedback,
            onSetAmbient = viewModel::setAmbient,
        )
    }

    Front(
        viewModel, state, actions, microphoneBlocked = blocked,
        onAllow = { allowLauncher.launch(NEEDED) },
        onPhoneSettings = { activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null))) },
        onBluetoothSettings = { activity.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
    )
}
