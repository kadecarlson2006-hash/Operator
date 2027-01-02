package com.operator.app.ui

import com.operator.app.front.refused
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.app.NotificationManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.operator.app.BuildConfig
import com.operator.app.backend.Reach
import com.operator.app.front.Personality
import com.operator.app.front.Talk
import com.operator.app.ui.theme.OperatorColors
import com.operator.core.glasses.GlassesAction
import com.operator.core.glasses.GlassesRegistration

/** Which screen is showing, and what each is given. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Front(
    viewModel: OperatorViewModel,
    state: OperatorUiState,
    actions: OperatorActions,
    microphoneBlocked: Boolean,
    onAllow: () -> Unit,
    onPhoneSettings: () -> Unit,
    onBluetoothSettings: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val still = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val now = state.now(microphoneBlocked)
    val setUp by viewModel.setUp.collectAsStateWithLifecycle()
    // Changes many times a second, so it is read only where it is drawn (F-054).
    val level by viewModel.level.collectAsStateWithLifecycle()
    var settings by rememberSaveable { mutableStateOf(false) }
    var diagnostics by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableStateOf(Step.MICROPHONE) }

    // Felt as well as seen: the phone may be in a hand and not in view.
    LaunchedEffect(state.attentive) { if (state.attentive) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM) }

    val home = HomeActions(
        onStart = actions.onStart,
        onAsk = viewModel::askNow,
        onStopSpeaking = actions.onStopSpeaking,
        onStopListening = actions.onStopListening,
        onToggleMute = { view.performHapticFeedback(HapticFeedbackConstants.CONFIRM); actions.onToggleMute() },
        onVerdict = actions.onSendFeedback,
        onOpenSettings = { settings = true },
        onPhoneSettings = onPhoneSettings,
        onRetry = viewModel::retry,
        onUsePhone = viewModel::carryOnWithPhone,
        onCancel = viewModel::neverMind,
    )

    if (!setUp) {
        LaunchedEffect(step, state.microphonePermissionGranted) { if (step == Step.MICROPHONE && state.microphonePermissionGranted) step = Step.GLASSES }
        // What was said before this step does not count as the answer to it.
        var before by rememberSaveable { mutableStateOf(-1) }
        LaunchedEffect(step) { if (step == Step.SAY_IT && before < 0) before = state.decision.spokenCount }
        FirstRun(
            step, now, { level }, still, answered = before >= 0 && state.decision.spokenCount > before, state.namesSpottedOnPhone, home,
            FirstRunActions(onAllow, onPhoneSettings, onBluetoothSettings, onNext = { step = Step.SAY_IT; actions.onStart() }, onDone = viewModel::finishSetUp),
            state.connection, actions.onSetAddress,
        )
        return
    }
    if (diagnostics) {
        BackHandler { diagnostics = false }
        DiagnosticsScreen(state.copy(listen = state.listen.copy(level = level)), actions, onBack = { diagnostics = false })
        return
    }
    // Looked at again on coming back from the phone's settings.
    var notifications by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notifications = context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() != false
        onPauseOrDispose { }
    }
    val refusals = refused(notifications, !state.bluetoothPermissionIsRuntime || state.bluetoothPermissionGranted)
    HomeScreen(now, { level }, state.decision, still, home, refused = refusals.isNotEmpty())
    if (settings) {
        val volunteers by viewModel.volunteers.collectAsStateWithLifecycle()
        val memories by viewModel.memories.collectAsStateWithLifecycle()
        val voices by viewModel.voices.collectAsStateWithLifecycle()
        val teaching by viewModel.teaching.collectAsStateWithLifecycle()
        // A lesson ends with the sheet: what is said afterwards is not for it.
        DisposableEffect(Unit) { onDispose { viewModel.stopTeaching() } }
        ModalBottomSheet(onDismissRequest = { settings = false }, containerColor = OperatorColors.Surface) {
            SettingsContent(
                SettingsState(
                    Talk.of(volunteers, state.operator.mode), Personality.of(state.operator.wit), state.namesSpottedOnPhone, memories, state.connection, now.glasses,
                    state.glassesActions.filter {
                        it.purpose == GlassesAction.Purpose.CONNECT && state.glasses.registration != GlassesRegistration.REGISTERED ||
                            it.purpose == GlassesAction.Purpose.CAMERA && state.glasses.registration == GlassesRegistration.REGISTERED
                    },
                    whyNoVoice = when {
                        state.operator.muted -> "Unmute to hear it."
                        state.onCall -> "It can be heard after your call."
                        state.connection.reach != Reach.CONNECTED -> "It can be heard once your computer is connected."
                        now.glasses == null -> "Put your glasses on to hear it. Otherwise it would be said out loud."
                        else -> null
                    },
                    refused = refusals,
                    version = state.appVersion,
                    testing = BuildConfig.DEBUG,
                    voices = VoicesState(voices, teaching, state.listen.listening),
                ),
                SettingsActions(
                    onTalk = viewModel::setTalk, onPersonality = viewModel::setPersonality, onHearVoice = viewModel::hearVoice, onLoadMemories = viewModel::loadMemories,
                    onForget = viewModel::forget, onSetAddress = actions.onSetAddress, onGlassesStep = actions.onGlassesAction, onDiagnostics = { settings = false; diagnostics = true },
                    onPhoneSettings = onPhoneSettings,
                    onTeachVoice = viewModel::teachVoice, onStopTeaching = viewModel::stopTeaching, onForgetVoice = viewModel::forgetVoice,
                ),
                still,
            )
        }
    }
}
