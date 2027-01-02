package com.operator.app.di

import com.operator.app.transcription.ListenStatus
import com.operator.app.tools.ReminderNotifier
import com.operator.app.tools.Reminder
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.app.Application
import android.os.SystemClock
import android.util.Log
import com.operator.app.BuildConfig
import com.operator.app.audio.AndroidAudioPlayer
import com.operator.app.audio.AndroidAudioRecorder
import com.operator.app.audio.AndroidStreamingSpeechPlayer
import com.operator.app.audio.AudioRouteMonitor
import com.operator.app.audio.CallMonitor
import com.operator.app.audio.AudioSubsystemReporter
import com.operator.app.audio.CommunicationLink
import com.operator.app.audio.PhoneVoice
import com.operator.app.audio.Unheard
import com.operator.app.backend.BackendLocator
import com.operator.app.backend.Reach
import com.operator.app.config.OperatorSettings
import com.operator.app.config.SavedOperatorSettings
import com.operator.app.audio.ContinuousMicrophone
import com.operator.app.audio.CuePlayer
import com.operator.app.audio.GlassesAudioCoordinator
import com.operator.app.backend.AskOperatorController
import com.operator.app.backend.OperatorBackendClient
import com.operator.app.backend.SpeechController
import com.operator.app.backend.SpeechPhase
import com.operator.app.backend.SpeechState
import com.operator.app.bluetooth.BluetoothStatusMonitor
import com.operator.app.config.BuildConfigLoader
import com.operator.app.decision.Looker
import com.operator.app.decision.ResponseTimes
import com.operator.app.decision.AmbientDecider
import com.operator.app.decision.DecisionController
import com.operator.app.glasses.GlassesProviderLoader
import com.operator.app.glasses.GlassesSubsystemReporter
import com.operator.app.permissions.BluetoothPermission
import com.operator.app.permissions.CalendarPermission
import com.operator.app.permissions.MicrophonePermission
import com.operator.app.remote.RemoteControlCoordinator
import com.operator.app.tools.LocalTools
import com.operator.app.tools.PhoneCalendar
import com.operator.app.tools.ReminderAlarm
import com.operator.app.tools.Reminders
import com.operator.app.transcription.ListenController
import com.operator.app.wake.OnDeviceNameSpotter
import com.operator.app.voice.KeystoreSeal
import com.operator.app.voice.OnDeviceVoiceEmbedder
import com.operator.app.voice.VoiceStore
import com.operator.core.audio.PcmClip
import com.operator.core.voice.VoiceEmbedder
import com.operator.core.voice.VoicePrints
import com.operator.core.voice.VoiceTeacher
import com.operator.core.wake.Admission
import java.io.File
import com.operator.core.wake.NameGate
import com.operator.core.wake.NameSpotter
import com.operator.core.audio.AudioLoopbackController
import com.operator.core.audio.AudioPlayer
import com.operator.core.audio.AudioRecorder
import com.operator.core.audio.HeadsetChoice
import com.operator.core.audio.RouteSelection
import com.operator.core.config.OperatorConfig
import com.operator.core.conversation.ConversationTracker
import com.operator.core.conversation.Turn
import com.operator.core.decision.ResponseDecisionEngine
import com.operator.core.decision.SilentDecisionEngine
import com.operator.core.diagnostics.RouteEventLog
import com.operator.core.glasses.GlassesProvider
import com.operator.core.model.Subsystem
import com.operator.core.model.SubsystemState
import com.operator.core.model.SubsystemStatus
import com.operator.core.remote.RemoteAction
import com.operator.core.state.OperatorStateManager
import com.operator.core.transcription.RollingTranscript
import com.operator.core.tools.LocalRequest
import com.operator.core.transcription.Speaker
import com.operator.app.audio.GlassesAway
import com.operator.core.audio.AudioRoute
import com.operator.app.audio.Telling
import com.operator.app.audio.Pausing
import com.operator.app.reach.HeadsetButton
import com.operator.core.tools.LocalRequests
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Manual dependency container (ADR-008: no DI framework until it earns its keep).
 * One instance per process, owned by [com.operator.app.OperatorApplication].
 *
 * Everything the UI needs is reachable from here; everything here is replaceable with a
 * fake for tests. Future subsystems (AI, TTS, memory, glasses, remote) are added as
 * properties on this class behind their core interfaces.
 */
@OptIn(FlowPreview::class)
class OperatorContainer(app: Application) {

    val config: OperatorConfig = BuildConfigLoader.load()

    val settings: OperatorSettings = SavedOperatorSettings(app)

    /** Process-wide scope for long-lived collectors. Main-immediate so state updates hit the UI promptly. */
    val appScope: CoroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, e ->
            // The last resort. One failed job must not end a session in someone's ear. The type
            // only: a message can quote what was said.
            Log.e("Operator", "Unhandled ${e::class.simpleName} at ${e.stackTrace.firstOrNull { "operator" in it.className }}")
        },
    )

    val stateManager = OperatorStateManager(
        initialMode = settings.mode ?: config.defaultMode,
        initialWit = settings.wit ?: config.defaultWit,
    )

    val routeEventLog = RouteEventLog()

    val microphonePermission = MicrophonePermission(app)
    val bluetoothPermission = BluetoothPermission(app)
    val calendarPermission = CalendarPermission(app)

    val audioRouteMonitor = AudioRouteMonitor(app, routeEventLog)

    /** Operator neither hears nor speaks during a call, and comes back by itself after it. */
    val calls = CallMonitor(app, audioRouteMonitor::log)

    private val wearing = GlassesAway()

    /** The glasses were in use and are gone. It waits for them rather than answer the room from the phone. */
    val glassesAway: StateFlow<Boolean> = wearing.away

    fun carryOnWithPhone() {
        // What was being said into the glasses is not for the room.
        glassesAudio.sayNoMore()
        wearing.carryOn()
    }

    private fun silenced(): Boolean = stateManager.current.muted || calls.active.value || glassesAway.value

    /** [silenced], and not only for the moment in which the glasses may be back. What is asked then is answered after it. */
    private fun silencedForLong(): Boolean = silenced() && (stateManager.current.muted || calls.active.value || !pausing.holding.value)
    val bluetoothStatus = BluetoothStatusMonitor(app, bluetoothPermission, routeEventLog)

    private val communicationLink = CommunicationLink(app, audioRouteMonitor)
    val audioRecorder: AudioRecorder = AndroidAudioRecorder(app, audioRouteMonitor, communicationLink)
    val audioPlayer: AudioPlayer = AndroidAudioPlayer(app, audioRouteMonitor, communicationLink)

    val loopback = AudioLoopbackController(
        recorder = audioRecorder,
        player = audioPlayer,
        scope = appScope,
        recordDurationMillis = config.recordTestDurationMillis,
    )

    /**
     * The phone holds no decision engine of its own: the judgement needs a model, and the model
     * needs a credential, so it lives on the backend behind POST /decide (ADR-005). This stays as
     * the honest local answer for anything that asks without going through [decision].
     */
    val decisionEngine: ResponseDecisionEngine = SilentDecisionEngine

    /**
     * Milestone 11: the last [OperatorConfig.rollingContextSeconds] of conversation, in memory
     * only. One instance for the process, so the Listen panel, the foreground service, and any
     * question asked all see the same window.
     */
    val transcript = RollingTranscript(windowMillis = config.rollingContextSeconds * 1_000L)

    /** What to listen and speak through right now: the user's pick, else the glasses, else the phone. */
    private fun audioSelection(): RouteSelection =
        audioRouteMonitor.routes.value.let { HeadsetChoice.resolve(loopback.state.value.selection, it.inputs, it.outputs) }

    /** Whether what Operator says is heard by the user alone. */
    private fun worn(): Boolean = audioSelection().output?.usesCommunicationLink == true

    /** [worn], and the microphone in use does not say otherwise. Android may give the phone's when the glasses' link fails. */
    private fun surelyWorn(): Boolean = worn() && listen.state.value.throughHeadset != false

    /** Milestone 6: the phone's only route to the models; credentials stay on the backend. */
    val backendClient: OperatorBackendClient =
        OperatorBackendClient({ locator.address }, { BuildConfig.OPERATOR_ACCESS_TOKEN }, onUnreachable = { lookAgain() }, onReached = { locator.reached() })

    /** Where that is, which a home router changes from time to time. */
    val locator: BackendLocator = BackendLocator(
        builtIn = config.backendUrl,
        load = { settings.backendAddress },
        loadTyped = { settings.typedAddress },
        saveTyped = { settings.typedAddress = it },
        save = { settings.backendAddress = it },
        probe = { backendClient.probe(it) },
        discover = { port -> BackendLocator.askNetwork(BuildConfig.OPERATOR_ACCESS_TOKEN, port) },
        tunnelUp = ::tunnelUp,
    )

    private val connectivity: ConnectivityManager? = app.getSystemService(ConnectivityManager::class.java)

    private fun tunnelUp(): Boolean = connectivity?.let { it.getNetworkCapabilities(it.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) } == true

    /** Left home, came back, or Tailscale went on or off: the computer is looked for before the next question finds it gone. */
    private fun watchNetwork() {
        val changes = object : ConnectivityManager.NetworkCallback() {
            private var known: String? = null
            // A tunnel stays the same network while what carries it goes from Wi-Fi to mobile data.
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val now = "$network " + CARRIERS.map(capabilities::hasTransport)
                if (known != null && known != now) lookAgain(afterChange = true)
                known = now
            }
        }
        runCatching { connectivity?.registerDefaultNetworkCallback(changes) }
    }

    private fun lookAgain(afterChange: Boolean = false) { appScope.launch { locator.locate(afterChange) } }

    fun useAddress(typed: String): Boolean = locator.use(typed).also { if (it) lookAgain(afterChange = true) }

    /**
     * START: everything needed to put the phone away. Operator answers to its name and nothing said
     * around it leaves the phone. Letting it speak up unasked sends the room, so that is only ever on
     * because the user turned it on.
     */
    fun prepareToStart() {
        stateManager.unmute()
        carryOnWithPhone()
        if (!stateManager.current.isProcessing) stateManager.standby()
        ambient.setEnabled(settings.volunteers ?: false)
        lookAgain()
    }

    val ask = AskOperatorController(
        backendClient,
        appScope,
        stateSupplier = { stateManager.current.let { it.mode to it.wit } },
        transcriptSupplier = { transcript.entries().map { "${it.speaker.label}: ${it.text}" } },
    )
    val speechPlayer = AndroidStreamingSpeechPlayer(app, audioRouteMonitor, communicationLink)
    val speech = SpeechController(
        backendClient,
        speechPlayer,
        appScope,
        selectionSupplier = ::audioSelection,
    )

    /** Sounds for an assistant worn rather than watched. */
    private val phoneVoice = PhoneVoice(app)
    internal val cues: CuePlayer = CuePlayer(appScope, audioRouteMonitor, selectionSupplier = ::audioSelection, line = phoneVoice::line, inaudible = { voiceLink ->
        app.getSystemService(AudioManager::class.java)?.getStreamVolume(if (voiceLink) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC) == 0
    }, onVerdict = { lastSpoken = null; decision.somethingSounded() }, unreachable = { if (locator.tunnelMissing()) CuePlayer.UNREACHABLE_TUNNEL else CuePlayer.UNREACHABLE })

    /** What is being said, in either voice. */
    val voice: StateFlow<SpeechState> = combine(speech.state, cues.speaking) { paid, own -> if (own && !paid.busy) paid.copy(phase = SpeechPhase.PLAYING) else paid }
        .stateIn(appScope, SharingStarted.Eagerly, SpeechState())

    private fun talking() = speech.state.value.busy || cues.speaking.value

    fun stopTalking() {
        cues.stop()
        if (speech.state.value.busy) cues.deafen()
        glassesAudio.stopSpeaking()
    }

    /** Whether what is heard is meant for Operator: the name, the pause after it, and follow-ups. */
    private val conversation = ConversationTracker()

    /** Listens for the name without sending anything. Null when this phone cannot. */
    private val loadingSpotter = appScope.async(Dispatchers.Default) { OnDeviceNameSpotter.load(app.assets) }

    /** Waits for it if it is still loading, so never for the screen. */
    private fun nameSpotter(): NameSpotter? = runBlocking { loadingSpotter.await() }

    /** True while it loads too: until it has, nothing heard is judged, and so nothing is sent. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val spotsName: Boolean get() = !loadingSpotter.isCompleted || loadingSpotter.getCompleted() != null

    private val _attentive = MutableStateFlow(false)

    /** The name was just heard, or the screen was tapped, and the question is being waited for. */
    val attentive: StateFlow<Boolean> = _attentive.asStateFlow()
    private var attention: Job? = null

    /** [promised] when a chime said to go ahead, so that a second one says when that is over. */
    private fun attend(on: Boolean, promised: Boolean = false) {
        attention?.cancel()
        _attentive.value = on
        if (on) attention = appScope.launch {
            delay(ATTENTION_MILLIS)
            _attentive.value = false
            if (promised && glassesAudio.session.value && !silenced() && !hearing() && !talking()) cues.dismissed()
        }
    }

    /** Somebody is talking, or what they said is being written down. */
    private fun hearing(): Boolean = listen.state.value.status.let { it == ListenStatus.CAPTURING || it == ListenStatus.TRANSCRIBING }

    private var tick: Job? = null

    /** Heard, and taking a while. Only when it does, and never over anybody. */
    private fun tickIfSlow(askedAtMillis: Long) {
        tick?.cancel()
        tick = appScope.launch {
            // It has been heard, but not asked yet: this runs at once if there is nothing to wait for.
            delay((askedAtMillis + TICK_MILLIS - System.currentTimeMillis()).coerceAtLeast(100))
            if (decision.state.value.answering && !talking() && listen.state.value.status != ListenStatus.CAPTURING) cues.working()
        }
    }

    /** "I'm asking now": a tap in place of the name. */
    fun askNow() {
        if (silenced() || !glassesAudio.session.value) return
        // Nothing would be heard, so nothing may say "go ahead".
        if (listen.state.value.status.deaf) return retry()
        val talking = talking()
        if (talking) stopTalking()
        conversation.invite(System.currentTimeMillis())
        attend(true, promised = true)
        // Not over the end of its own voice.
        if (talking) appScope.launch { speechFree(); cues.attention() } else cues.attention()
    }

    /** A tap instead of saying it: whatever was asked, or about to be, is dropped. */
    fun neverMind() {
        conversation.reset()
        attend(false)
        decision.cancelQuestion()
        responseTimes.dropped()
        cues.dismissed()
    }

    /** Something is wrong, and the user has asked for another try. */
    fun retry() {
        // Opening it again does not get it back from another app. That it is still gone is all there is to say.
        if (listen.state.value.status == ListenStatus.TAKEN) return cues.muted()
        microphonePermission.refresh()
        audioRouteMonitor.refresh()
        lookAgain()
        glassesAudio.reopen()
    }

    /** [askNow], for something that has only just started listening. */
    fun askWhenReady() {
        // Unmuting later is not asking.
        if (stateManager.current.muted) return
        appScope.launch {
            withTimeoutOrNull(READY_MILLIS) {
                glassesAudio.session.first { it }
                listen.state.first { it.listening && it.status != ListenStatus.CALIBRATING }
                askNow()
            }
        }
    }

    /** One press from outside the app: quiet, unmute or ask, as the orb does. False when there is nothing running to press. */
    fun press(): Boolean {
        when {
            !glassesAudio.session.value -> return false
            stateManager.current.muted -> stateManager.unmute()
            glassesAway.value -> carryOnWithPhone()
            talking() -> stopTalking()
            else -> askNow()
        }
        return true
    }

    private fun isMute(turn: Turn.Question) = !turn.unnamed && !turn.byEar && LocalRequests.isMute(turn.text)

    @Volatile private var acknowledgedAt = -ACKNOWLEDGED_MILLIS

    /** The name and then a pause: answered from the phone, without waiting for it to be written down. */
    private fun acknowledgeName() {
        acknowledgedAt = SystemClock.elapsedRealtime()
        conversation.nameHeard(System.currentTimeMillis())
        attend(true, promised = true)
        cues.attention()
    }

    private val unheard = Unheard(cues, clock = SystemClock::elapsedRealtime, spotsName = ::spotsName)

    private val nameGate = NameGate(::nameSpotter, hearsEverything = ::volunteering, attentive = conversation::attentive)

    /** Nothing unasked is said out loud to a room, so the room is not sent for it either. */
    private fun volunteering(): Boolean = ambient.enabled && surelyWorn()

    /** Milestone 8: open microphone, gated by voice-activity detection before anything is sent. */
    private val continuousMicrophone = ContinuousMicrophone(app, audioRouteMonitor, communicationLink)

    /** Tells voices apart without sending anything (R-60). Loaded when first needed; null when this phone cannot. */
    private val voiceEmbedder: VoiceEmbedder? by lazy { OnDeviceVoiceEmbedder.load(app.assets) }

    /** The voices the owner has taught: on this phone, locked to it, and nowhere else. */
    private val voiceStore = VoiceStore(File(app.noBackupFilesDir, "voices"), KeystoreSeal())
    private val voicePrints = VoicePrints(model = OnDeviceVoiceEmbedder.MODEL).apply { voiceStore.read()?.let(::decode) }
    private val _voices = MutableStateFlow(voicePrints.names())

    /** The names only. */
    val voices: StateFlow<List<String>> = _voices.asStateFlow()
    val voiceTeacher = VoiceTeacher({ voiceEmbedder }, voicePrints, changed = ::keepVoices)

    private fun keepVoices() {
        val names = voicePrints.names()
        _voices.value = names
        if (!voiceStore.write(if (names.isEmpty()) null else voicePrints.encode())) Log.w("Operator", "Could not keep the voices")
    }

    /** Whose voice this is, if one that was taught. Nobody's while none has been, and the model is then never loaded. */
    private fun whose(clip: PcmClip): String? = if (_voices.value.isEmpty()) null else voiceEmbedder?.embed(clip)?.let(voicePrints::match)?.name

    /** What is said during a lesson is for the lesson, and stays on the phone. */
    private fun admit(clip: PcmClip, from: Long, to: Long, named: Boolean): Admission =
        if (voiceTeacher.take(clip)) Admission.KEEP else nameGate.admit(clip, from, to, named)

    val listen = ListenController(continuousMicrophone, backendClient, appScope, transcript, whose = ::whose, voiceOn = Dispatchers.Default, ignoring = { cues.sounding }, admits = ::admit, follows = { rate -> nameSpotter()?.follow(rate) }, onName = { attend(true) }, onNameAlone = ::acknowledgeName, admitOn = Dispatchers.Default, onFailed = { failure, admission ->
        if (failure.spent && admission == Admission.OVERHEARD) nameGate.roomRefused(System.currentTimeMillis())
        unheard.report(failure, admission)
    }, spares = { clip, at -> nameGate.expecting(at) || loadingSpotter.isCompleted && nameGate.spares(clip, at) }, reselect = { audioSelection() }, taken = { calls.micTaken.value })

    /**
     * Milestone 10 decides *who holds the microphone*; Milestone 11's TranscriptionService keeps
     * the process in the foreground so it can be held at all. Both are needed: the coordinator
     * pauses capture while Operator speaks, and the service is what lets capture survive the
     * screen going off. The service therefore drives listening through this, never around it.
     */
    val glassesAudio = GlassesAudioCoordinator(
        listen,
        speech,
        appScope,
        selectionSupplier = ::audioSelection,
        audioAllowed = { !silenced() && stateManager.current.isProcessing },
        waiting = { calls.active.value && !stateManager.current.muted && stateManager.current.isProcessing },
        onEnded = {
            stops++
            cues.stop()
            droppedByCall = false
            abandonConversation()
            localTools.reset()
        },
    )

    /** How often the session was ended. A line cut off by that is not one to be answered, not even after a new START. */
    @Volatile private var stops = 0

    /** Meta Wearables toolkit when compiled in, otherwise an honest no-op (ADR-004 / ADR-013). */
    val glasses: GlassesProvider = GlassesProviderLoader.load(app, appScope)
    private val looker = Looker(glasses, backendClient, appScope, onPhoto = { cues.looked() })

    /** Timers and reminders. Said in the phone's own recorded voice, so they need neither computer nor credit. */
    val reminders: Reminders = Reminders(
        scope = appScope,
        load = { settings.reminders },
        save = { settings.reminders = it },
        wake = { ReminderAlarm.set(app, it) },
        prepare = { phoneVoice.prepare(listOf(it)) },
        release = phoneVoice::drop,
        announce = ::announce,
    )

    private val reminderNotifier = ReminderNotifier(app)
    private val alreadyShown = mutableSetOf<Reminder>()

    fun stopRinging(): Boolean = reminderNotifier.stopRinging()

    private suspend fun announce(reminder: Reminder): Boolean = tell(reminder).also { if (it) alreadyShown -= reminder }

    private fun saidReminder(reminder: Reminder) {
        lastSpoken = reminder.line
        localTools.announced(reminder.line)
        conversation.onAnnounced()
    }

    /** Shown always and said where only the wearer hears it. True when it reached them in either way. */
    private suspend fun tell(reminder: Reminder): Boolean {
        // It counts as something said: a "no" or "forget it" after it is not about what was confirmed before it.
        saidReminder(reminder)
        val late = System.currentTimeMillis() - reminder.atMillis
        // One that had to wait is not news from now.
        val line = if (late < LATE_MILLIS) reminder.line else "${reminder.line} That was ${LocalRequests.sayAgo(late)}.".also { phoneVoice.prepare(listOf(it)) }
        // One kept to be said later does not sound, or ring, a second time.
        val before = reminder in alreadyShown
        val shown = before || reminderNotifier.show(reminder)
        if (shown) alreadyShown += reminder
        val rang = shown && reminder.kind == LocalRequest.Kind.ALARM
        if (rang && !before) appScope.launch { delay(ReminderNotifier.RING_MILLIS); reminderNotifier.settle(reminder) }
        when (Telling.of(calls.active.value, stateManager.current.muted, glassesAway.value, surelyWorn())) {
            // Said when that is over. An alarm that rang has done what it is for.
            Telling.LATER -> return rang
            // Not a word while muted, but a timer that says nothing at all is a broken one. It is said at unmute.
            Telling.TONE_NOW -> { cues.attention(); return rang }
            Telling.SHOW -> return shown
            Telling.SAY -> Unit
        }
        speechFree()
        if (shown && !before) { delay(NOTIFICATION_SOUND_MILLIS); speechFree() }
        // The app may have been started for this, and the words are then still being recorded.
        withTimeoutOrNull(RECORDING_WAIT_MILLIS) { while (phoneVoice.line(line) == null) delay(100) }
        // Better without how late it is than not at all.
        val heard = cues.announce(if (phoneVoice.line(line) != null) line else reminder.line)
        // Once more, words or only the chime: a confirmation may have been said while this waited for its turn.
        saidReminder(reminder)
        return (heard || shown).also { if (line != reminder.line) phoneVoice.drop(line) }
    }

    /** What the phone did by itself is confirmed by itself. */
    private suspend fun sayOnPhone(text: String): Boolean {
        if (silenced()) return false
        val before = stops
        val during = glassesAudio.session.value
        phoneVoice.prepare(listOf(text))
        withTimeoutOrNull(CONFIRMATION_WAIT_MILLIS + text.length * RECORDING_MILLIS_A_LETTER) { while (phoneVoice.line(text) == null) delay(50) }
        if (phoneVoice.line(text) == null) return false
        // Stop was pressed while it was being got ready.
        if (during && !glassesAudio.session.value) { phoneVoice.drop(text); return false }
        // Not the answer, so nothing that waits for one is told.
        if (text == DecisionController.STILL_LOOKING) return cues.sayNow(text).also { if (it) lastSpoken = text }
        conversation.onAnswering()
        firstWord(ResponseTimes.Kind.PHONE)
        return cues.sayNow(text).also { phoneVoice.drop(text); if (it) lastSpoken = text; if (it && text != LocalTools.NAME_FIRST && text != LocalTools.TOGETHER && text != DROPPED_BY_CALL && stops == before) conversation.onOperatorFinished(System.currentTimeMillis()) }
    }

    /** Until whoever is talking stops, and what they said has come back as words. */
    private suspend fun quiet() {
        withTimeoutOrNull(TALKER_WAIT_MILLIS) { listen.state.first { it.status != ListenStatus.CAPTURING && it.status != ListenStatus.TRANSCRIBING } }
    }

    private suspend fun speechFree() { withTimeoutOrNull(SPEECH_WAIT_MILLIS) {
        // The glasses may be back at once. If they are not, the question is dropped with the rest.
        val away = glassesAway.value || pausing.holding.value
        withTimeoutOrNull(BACK_AT_ONCE_MILLIS) { glassesAway.first { !it } }
        pausing.holding.first { !it }
        // Seen again is not yet heard through: their link takes a moment to come up.
        if (away) delay(ROUTE_SETTLE_MILLIS)
        speech.state.first { !it.busy }
        cues.speaking.first { !it }
    } }

    /** Whether the answer came out, if only the second time. */
    private suspend fun heard(): Boolean {
        if (speech.audible()) return true
        if (!glassesAudio.willSayAgain) return false
        pausing.holding.first { !it }
        // Not wanted any more when it was muted or stopped meanwhile.
        withTimeoutOrNull(BACK_AT_ONCE_MILLIS + ROUTE_SETTLE_MILLIS) { speech.state.first { it.busy && !it.cancelled } } ?: return false
        return speech.audible()
    }

    private val localTools: LocalTools = LocalTools(
        reminders,
        quietFor = { ambient.hushFor(it) },
        calendar = PhoneCalendar(app, { calendarPermission.granted }),
        onCalendarWanted = { calendarPermission.want() },
        canRing = reminderNotifier::canRing,
        stopRinging = ::stopRinging,
        lastSaid = { lastSpoken },
    )

    /** The words of the last thing said in either voice. */
    @Volatile private var lastSpoken: String? = null

    private val responseTimes = ResponseTimes()

    private fun firstWord(kind: ResponseTimes.Kind) {
        responseTimes.spoke(kind)?.let { Log.i("Operator", "Answered: $it"); decision.waited(it) }
    }

    /**
     * Milestone 12: whether Operator says anything at all. Speech goes through the coordinator so
     * a decision cannot barge in while Operator is already speaking, or while muted.
     */
    val decision: DecisionController = DecisionController(
        backend = backendClient,
        transcript = transcript,
        scope = appScope,
        speak = { text -> glassesAudio.speak(text).also { if (it) { lastSpoken = text; conversation.onAnswering() } } },
        stateSupplier = { stateManager.current.let { Triple(it.mode, it.wit, silencedForLong()) } },
        awaitSpeechFree = ::speechFree,
        audible = ::heard,
        onAsked = conversation::expectReply,
        onKept = { conversation.onKept(System.currentTimeMillis()); localTools.somethingElseKept() },
        cues = cues,
        onPhone = localTools::respond,
        sayOnPhone = ::sayOnPhone,
        changes = localTools::changes,
        awaitQuiet = ::quiet,
        look = looker::answer,
        onDropped = looker::stop,
        onNotMeant = conversation::wasNotForUs,
    )

    /**
     * Milestone 13: decides on its own when to consider speaking. Off until switched on, and the
     * backend's decision budget is what actually bounds what it can spend.
     */
    val ambient: AmbientDecider = AmbientDecider(
        transcript = transcript,
        scope = appScope,
        decide = { trigger -> surelyWorn() && decision.request(trigger = trigger) },
        // Asked again when the pause after a remark is over: Stop may have been pressed in it, and then there is nothing left to stop it with.
        audioAllowed = { glassesAudio.session.value && !silencedForLong() && stateManager.current.isProcessing },
        conversation = conversation,
        ask = { question -> if (isMute(question)) { stateManager.emergencyMute(); true } else decision.ask(question, ambient.line) },
        onAddressed = { turn ->
            // The last word, and not the end of the pause that showed it was the last.
            val saidAt = transcript.entries().lastOrNull { it.speaker != Speaker.OPERATOR }?.let { it.atMillis - ListenController.HANGOVER_MILLIS }
            if (turn is Turn.Question && saidAt != null) responseTimes.heard(saidAt, turn.continues)
            attend(turn == Turn.Attention, promised = true)
            when (turn) {
                // Already answered, if the phone heard the name as it was said.
                // They may have gone on without waiting for it, and nobody is chimed over.
                Turn.Attention -> if (SystemClock.elapsedRealtime() - acknowledgedAt > ACKNOWLEDGED_MILLIS && listen.state.value.status != ListenStatus.CAPTURING) cues.attention()
                // A remark that turns out to answer nothing is met with silence, so no chime promises otherwise.
                is Turn.Question -> if (!isMute(turn) && !turn.continues && !(turn.reply && turn.unnamed)) tickIfSlow(saidAt ?: System.currentTimeMillis())
                Turn.Dismissed -> {
                    cues.stop()
                    // With a question being worked out, that is what is cancelled.
                    val idle = !decision.state.value.answering
                    val done = decision.cancelQuestion()
                    responseTimes.dropped()
                    val ended = localTools.dismissed(conversation.byName, takesBack = done && conversation.tookBack || idle && conversation.saidCancel, cancels = conversation.saidCancel)
                    if (ended.alarm) cues.dismissed()
                    else if (ended.said != null) appScope.launch { if (!sayOnPhone(ended.said)) { if (ended.asked) cues.dismissed() else cues.undone() } }
                    else if (conversation.wantedBack && localTools.stillSet()) appScope.launch { sayOnPhone(LocalTools.STILL_SET) }
                    else cues.dismissed()
                }
                Turn.Ambient -> Unit
            }
        },
    )

    /** Whether Operator may hear and speak. Followed here, not on the screen, which may not exist. */
    private fun onAudioAllowed(allowed: Boolean) {
        if (allowed) pausing.go()
        else pausing.stop(onlyGlasses = glassesAway.value && !stateManager.current.muted && stateManager.current.isProcessing && !calls.active.value)
    }

    private val pausing: Pausing = Pausing(
        appScope,
        quiet = { briefly -> loopback.cancel(); cues.stop(); if (briefly) glassesAudio.hold() else glassesAudio.mute() },
        forget = { glassesAudio.mute(); forgetExchange() },
        resume = ::hearAgain,
        talking = ::talking,
    )

    /** A voice was cut off, and neither said again nor owned up to. The glasses may drop out twice before there is a chance. */
    private var owesTone = false

    private fun hearAgain(cut: Boolean) {
        owesTone = owesTone || cut
        glassesAudio.unmute()
        val dropped = droppedByCall
        droppedByCall = false
        // Not before the glasses' link is up, or it is lost, or comes out of the phone.
        appScope.launch {
            delay(ROUTE_SETTLE_MILLIS)
            // They heard half of it, or none, and would wait for the rest.
            if (glassesAudio.session.value && !silenced()) {
                // Nor over a new answer, which is its own sign that the old one is done with.
                if (!glassesAudio.sayAgain() && owesTone && !talking()) cues.failed()
                owesTone = false
            }
            reminders.check()?.join()
            if (dropped && glassesAudio.session.value) sayOnPhone(DROPPED_BY_CALL)
        }
        if (volunteeringBeforeMute) ambient.setEnabled(true)
        volunteeringBeforeMute = false
    }

    private fun forgetExchange() {
        // Forget what was already heard: keeping it would feed prompts the conversation the user
        // just muted.
        transcript.clear()
        owesTone = false
        droppedByCall = calls.active.value && decision.state.value.answering
        abandonConversation()
        volunteeringBeforeMute = ambient.state.value.enabled
        ambient.setEnabled(false)
    }

    private var volunteeringBeforeMute = false
    private var droppedByCall = false

    /** Mute means forgetting the exchange too: nothing asked before it may be answered after it. */
    private fun abandonConversation() {
        ambient.drop()
        conversation.reset()
        attend(false)
        decision.abandon()
    }

    /**
     * Milestone 15: a physical button, when one is connected.
     *
     * Foreground only - key events arrive through the activity. Nothing is claimed about any
     * particular remote: this responds to whatever HID or media keys the platform delivers, which
     * is the generic path risk 10 says to design for while the hardware question is open.
     */
    val remote = RemoteControlCoordinator(
        scope = appScope,
        speaking = ::talking,
        silenced = { stateManager.current.muted || glassesAway.value },
        onAction = { action ->
            when (action) {
                // Both are "I'm asking now", in place of the name (R-30).
                RemoteAction.PUSH_TO_TALK, RemoteAction.COMMENT_NOW -> if (stateManager.current.muted || glassesAway.value) press() else askNow()
                // Through the coordinator, not the speech controller, so the microphone resumes
                // afterwards exactly as it does for the on-screen stop (ADR-037).
                RemoteAction.STOP_SPEAKING -> stopTalking()
                // The same call the on-screen control makes, so a remote cannot reach a mute the
                // rest of the app does not know about. It toggles: whatever silenced Operator
                // should be able to bring it back, and a remote you cannot un-mute from is worse
                // than one you cannot mute from.
                RemoteAction.MUTE -> stateManager.toggleMute()
            }
        },
    )

    /** The same button with the screen off. Held only while there is something for it to do. */
    private val headsetButton = HeadsetButton(app, speaking = ::talking, onDown = { remote.onKeyDown(it) }, onUp = { remote.onKeyUp(it) }, onCancelled = { remote.onKeyCancelled() })

    private val glassesSubsystemReporter = GlassesSubsystemReporter(stateManager, glasses)

    private val audioSubsystemReporter = AudioSubsystemReporter(
        stateManager = stateManager,
        permission = microphonePermission,
        routes = audioRouteMonitor,
        loopback = loopback,
    )

    init {
        audioRouteMonitor.start()
        calls.start()
        bluetoothStatus.start()
        audioSubsystemReporter.start(appScope)
        glassesSubsystemReporter.start(appScope)
        phoneVoice.prepare(listOf(CuePlayer.UNREACHABLE, CuePlayer.UNREACHABLE_TUNNEL, CuePlayer.SPENT, CuePlayer.SAVING, CuePlayer.UNDONE, DecisionController.STILL_LOOKING))
        locator.state
            .onEach { c ->
                stateManager.updateSubsystem(
                    Subsystem.AI,
                    when (c.reach) {
                        Reach.CONNECTED -> SubsystemStatus(SubsystemState.READY, c.address)
                        Reach.NOT_PAIRED -> SubsystemStatus(SubsystemState.ERROR, "This phone is not paired")
                        Reach.NOT_FOUND -> SubsystemStatus(SubsystemState.ERROR, if (c.tunnelOff) "Tailscale may be off on this phone" else "Can't find the computer")
                        Reach.LOOKING, Reach.UNKNOWN -> SubsystemStatus(SubsystemState.NOT_CONFIGURED, "Looking for the computer")
                    },
                )
            }
            .launchIn(appScope)
        lookAgain()
        watchNetwork()
        stateManager.state.map { it.mode }.distinctUntilChanged().drop(1).onEach { settings.mode = it }.launchIn(appScope)
        combine(glassesAudio.session, calls.active) { on, onCall -> on && !onCall }.distinctUntilChanged().onEach(headsetButton::hold).launchIn(appScope)
        stateManager.state.map { it.muted }.distinctUntilChanged().drop(1)
            .onEach { if (glassesAudio.session.value && !calls.active.value) { if (it) cues.muted() else if (!glassesAway.value) cues.unmuted() } }.launchIn(appScope)
        // Heard once each way, so that nobody talks to a microphone somebody else has. Not for the blink in which another app only looks.
        var toldTaken = false
        appScope.launch { listen.state.map { it.status == ListenStatus.TAKEN }.distinctUntilChanged().collectLatest { taken ->
            if (taken) { attend(false); delay(TAKEN_MILLIS); if (!silenced()) { toldTaken = true; cues.muted() } }
            else if (toldTaken) { toldTaken = false; if (glassesAudio.session.value && !silenced()) cues.unmuted() }
        } }
        calls.active.drop(1).onEach { if (glassesAudio.session.value && !stateManager.current.muted && !glassesAway.value) { if (it) cues.muted() else cues.unmuted() } }.launchIn(appScope)
        voice.map { it.phase == SpeechPhase.PLAYING }.distinctUntilChanged().onEach(headsetButton::show).launchIn(appScope)
        // One that ended in a tone instead of words is still a wait, and the next question is not it.
        decision.state.map { !it.answering && it.error != null }.distinctUntilChanged().filter { it }.onEach { firstWord(ResponseTimes.Kind.FAILED) }.launchIn(appScope)
        // And one that ended in nothing at all.
        decision.state.map { s -> s.decisions.takeIf { !s.answering && s.error == null && s.spoken == null } }.distinctUntilChanged().filter { it != null }.onEach { responseTimes.dropped() }.launchIn(appScope)
        // Muted counts as stopped: opening the app again must not undo a mute.
        combine(glassesAudio.session, stateManager.state.map { it.muted }) { on, muted -> on && !muted }
            .distinctUntilChanged().drop(1).onEach { settings.listening = it }.launchIn(appScope)
        stateManager.state.map { it.wit }.distinctUntilChanged().drop(1).onEach { settings.wit = it }.launchIn(appScope)
        stateManager.updateSubsystem(
            Subsystem.HEARING,
            if (backendClient.configured) SubsystemStatus(SubsystemState.READY, "Voice detection on device, transcription on the backend")
            else SubsystemStatus(SubsystemState.NOT_CONFIGURED, "No computer yet"),
        )
        listen.state
            .onEach { l ->
                stateManager.updateSubsystem(
                    Subsystem.HEARING,
                    when {
                        l.error != null -> SubsystemStatus(SubsystemState.ERROR, l.error)
                        l.listening -> SubsystemStatus(SubsystemState.ACTIVE, l.status.label)
                        !backendClient.configured -> SubsystemStatus(SubsystemState.NOT_CONFIGURED, "No computer yet")
                        else -> SubsystemStatus(SubsystemState.READY, "Idle")
                    },
                )
            }
            .launchIn(appScope)
        stateManager.updateSubsystem(
            Subsystem.VOICE,
            if (backendClient.speechConfigured) SubsystemStatus(SubsystemState.READY, "ElevenLabs via backend")
            else SubsystemStatus(SubsystemState.NOT_CONFIGURED, "No computer yet"),
        )
        // The end of a reply is when a follow-up may skip the name.
        appScope.launch {
            var wasBusy = false
            speech.state.collect { now ->
                if (wasBusy && !now.busy) {
                    if (glassesAudio.session.value) conversation.onOperatorFinished(System.currentTimeMillis())
                    if (now.phase == SpeechPhase.ERROR) now.failure?.let(cues::failed) ?: cues.failed()
                }
                if (now.phase == SpeechPhase.PLAYING) decision.state.value.let {
                    firstWord(if (it.reasonCode in FAILURES) ResponseTimes.Kind.FAILED else if (it.reasonCode?.startsWith("MEMORY_") == true) ResponseTimes.Kind.MEMORY else if (it.reasonCode == Looker.LOOKED) ResponseTimes.Kind.LOOKED else if (it.searched) ResponseTimes.Kind.SEARCHED else if (it.modelCalled || it.liveSource != null) ResponseTimes.Kind.PLAIN else ResponseTimes.Kind.PHONE)
                }
                wasBusy = now.busy
            }
        }
        // Operator answers to its name whenever it is listening. Volunteering stays opt-in.
        ambient.attend()
        // Meta's samples start the toolkit once Bluetooth is allowed, which on a first run is later.
        appScope.launch {
            bluetoothPermission.granted.first { it }
            glasses.initialize()
        }
        // At once, so that an answer on its way does not come out of the phone.
        combine(glassesAudio.session, audioRouteMonitor.routes, loopback.state) { on, routes, audio -> Triple(on, routes, audio.selection) }
            .distinctUntilChanged().onEach { (on, routes, chosen) ->
                fun name(route: AudioRoute) = "${route.kind}:${route.address ?: route.name}"
                val outputs = routes.outputs.map(::name).toSet()
                wearing.update(
                    on, audioSelection().output?.takeIf { it.usesCommunicationLink }?.let(::name), otherChosen = chosen != RouteSelection.Default,
                    present = routes.inputs.map(::name).filter { it in outputs }.toSet(),
                )
            }.launchIn(appScope)
        glassesAway.debounce(ROUTE_SETTLE_MILLIS).distinctUntilChanged().drop(1)
            .onEach { away -> if (glassesAudio.session.value && !stateManager.current.muted && !calls.active.value) { if (away) cues.muted() else cues.unmuted() } }.launchIn(appScope)
        combine(stateManager.state, calls.active, glassesAway) { state, onCall, away -> !state.muted && state.isProcessing && !onCall && !away }
            .distinctUntilChanged()
            .drop(1)
            .onEach(::onAudioAllowed)
            .launchIn(appScope)
        // Glasses put on, taken off or swapped mid-session: move to what is there now. Waits a
        // moment because one connection arrives as several changes.
        combine(audioRouteMonitor.routes, loopback.state) { _, _ -> HeadsetChoice.identity(audioSelection()) }
            .distinctUntilChanged()
            .drop(1)
            .debounce(ROUTE_SETTLE_MILLIS)
            .onEach { glassesAudio.reopen() }
            .launchIn(appScope)
        // A selected device that disconnects must not silently keep being "selected".
        audioRouteMonitor.routes
            .onEach { loopback.onRoutesChanged(it.inputs, it.outputs) }
            .launchIn(appScope)
        // Whatever came due while the app was not running, now that there is something to say it with.
        reminders.check()
    }

    private companion object {
        val CARRIERS = listOf(NetworkCapabilities.TRANSPORT_WIFI, NetworkCapabilities.TRANSPORT_CELLULAR, NetworkCapabilities.TRANSPORT_ETHERNET, NetworkCapabilities.TRANSPORT_VPN)
        /** Longer than any reply Operator gives; past it, something is stuck and the answer goes anyway. */
        /** Longer than writing down two words ever takes. */
        const val ACKNOWLEDGED_MILLIS = 15_000L
        const val DROPPED_BY_CALL = "I dropped your question when the call came in."
        val FAILURES = setOf("TOO_SLOW", "MODEL_UNAVAILABLE", "UNREADABLE_DECISION")
        const val TAKEN_MILLIS = 1_000L
        const val TICK_MILLIS = 1_500L
        const val READY_MILLIS = 10_000L
        const val ATTENTION_MILLIS = 8_000L
        const val SPEECH_WAIT_MILLIS = 30_000L
        const val CONFIRMATION_WAIT_MILLIS = 1_500L
        const val RECORDING_MILLIS_A_LETTER = 15L
        const val TALKER_WAIT_MILLIS = 2_000L
        const val RECORDING_WAIT_MILLIS = 3_000L
        /** About how long the phone's own notification sound lasts. */
        const val NOTIFICATION_SOUND_MILLIS = 1_500L
        const val ROUTE_SETTLE_MILLIS = 700L
        const val LATE_MILLIS = 60_000L
        const val BACK_AT_ONCE_MILLIS = 1_000L
    }
}
