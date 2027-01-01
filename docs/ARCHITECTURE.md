# OPERATOR — Architecture

## Modules

```
operator/
├── core/   pure Kotlin/JVM — no Android
│   └── com.operator.core
│       ├── model         OperatorMode, WitLevel, OperatorStatus, OperatorState, Subsystem
│       ├── state         OperatorStateManager (StateFlow + events)
│       ├── config        OperatorConfig (+ canonical key names)
│       ├── audio         AudioRoute, RouteSelection, PcmClip, RecordingState,
│       │                 AudioRecorder/AudioPlayer ports, AudioLoopbackController,
│       │                 VoiceActivityDetector, SpeechSegmenter, WavEncoder (Milestone 8)
│       ├── diagnostics   LatencyTimeline, DiagnosticsSnapshot, RouteEventLog
│       ├── glasses       GlassesProvider contract, GlassesState, NoGlassesProvider (Milestone 3)
│       ├── decision      ResponseCategory, ResponseDecision, ResponseDecisionEngine,
│       │                 SilentDecisionEngine, ConversationPolicy (Milestone 12)
│       ├── ai            AIProvider contract            (Milestone 6)
│       ├── tts           TTSProvider contract           (Milestone 9)
│       ├── transcription TranscriptionProvider contract (Milestone 8),
│       │                 RollingTranscript, TranscriptEntry, Speaker (Milestone 11)
│       └── memory        MemoryRepository contract      (Milestone 5)
├── backend/   Ktor server (pure JVM) — ADR-017
│   └── com.operator.backend
│       ├── config        BackendConfig (+ .env loader, redaction, DATABASE_URL → JDBC)
│       ├── db            DatabaseGateway, PostgresGateway (HikariCP + Flyway), migrations
│       ├── health        HealthReporter, GET /health
│       ├── memory        MemoryStore contract, PostgresMemoryStore (JDBC + pgvector),
│       │                 InMemoryMemoryStore, MemoryRoutes, DemoMemories (Milestone 5)
│       ├── transcription OpenAiCompatibleTranscriptionProvider, POST /transcribe (Milestone 8)
│       ├── decision      ModelDecisionEngine, POST /decide (Milestone 12)
│       └── providers     ProviderRegistry — AI (M6), transcription (M8), TTS (M9) slots
├── glasses-meta/  optional Android library — the only module importing com.meta.wearable.dat.*
│   └── com.operator.glasses.meta   MetaGlassesManager, MetaGlassesProviderFactory, MetaCapabilities
└── app/    Android — Jetpack Compose
    └── com.operator.app
        ├── OperatorApplication, MainActivity
        ├── di            OperatorContainer (manual wiring)
        ├── config        BuildConfigLoader
        ├── permissions   MicrophonePermission, BluetoothPermission
        ├── audio         AudioRouteMapper, AudioRouteMonitor, CommunicationLink,
        │                 AndroidAudioRecorder, AndroidAudioPlayer, AudioSubsystemReporter,
        │                 MicrophoneSource port + ContinuousMicrophone (Milestone 8),
        │                 PcmCapture (AudioRecord setup shared by both capture paths)
        ├── decision      DecisionController — asks whether to speak, speaks it (Milestone 12)
        ├── transcription ListenController — mic → VAD → utterance → backend (Milestone 8),
        │                 TranscriptionService — foreground service, mic type (Milestone 11)
        ├── bluetooth     BluetoothStatusMonitor (adapter state, paired devices)
        ├── glasses       GlassesProviderLoader (reflective factory lookup), GlassesSubsystemReporter
        └── ui            OperatorViewModel, OperatorUiState, OperatorScreen, theme, components
```

Future packages, each behind a `core` interface: `meta` (MetaGlassesManager), `remote`
(OperatorRemoteController), `camera` (CameraContextManager), `usage` (UsageTracker),
`backend` (HTTP/WebSocket client), plus a separate `backend/` service directory.

## Route selection (Milestone 2)

```
INPUT / OUTPUT chips ──▶ AudioLoopbackController.selectInput/selectOutput ──▶ RouteSelection
                                                                                    │
  no selection ─────────────────▶ platform default                                  │
  wired / USB / built-in ───────▶ setPreferredDevice(AudioDeviceInfo)               ▼
  Bluetooth SCO / BLE headset ──▶ CommunicationLink.use(sink) {                AndroidAudioRecorder
                                    MODE_IN_COMMUNICATION                      AndroidAudioPlayer
                                    setCommunicationDevice(sink) + wait ≤4 s        │
                                    capture VOICE_COMMUNICATION /                   ▼
                                    play USAGE_VOICE_COMMUNICATION            routedDevice ──▶ "actual"
                                  } finally clearCommunicationDevice()        RouteEventLog ──▶ panel + logcat
AudioRouteMonitor: device add/remove + OnCommunicationDeviceChangedListener ──▶ AudioRoutes, prunes vanished selections
```

## Data flow (Milestone 1)

```
MainActivity ──permission result──▶ MicrophonePermission ──┐
                                                           ▼
OperatorViewModel ──recordTest()──▶ AudioLoopbackController ──▶ AndroidAudioRecorder (AudioRecord)
                                   │  state: IDLE→RECORDING→RECORDED            │ routedDevice
                                   ├──playTest()────────────▶ AndroidAudioPlayer (AudioTrack)
                                   │  state: RECORDED→PLAYING→RECORDED          │ routedDevice
                                   ▼
                        AudioSubsystemReporter ──▶ OperatorStateManager.updateSubsystem(MIC / OUTPUT)
                                                                   │
                        AudioRouteMonitor (AudioDeviceCallback) ───┘
                                                                   ▼
                        combine(...) ──▶ OperatorUiState ──▶ OperatorScreen (Compose)
```

## Principles encoded in code

- **Silence is default**: `ResponseDecision.silence()`, `SilentDecisionEngine`,
  `OperatorStateManager.commentNow()` refuses while muted/OFF.
- **Mute is absolute**: `OperatorState.status` reports MUTED regardless of mode; the
  ViewModel cancels any playback on `EmergencyMuteEngaged`.
- **Nothing hard-coded**: model IDs, voice IDs, providers are nullable config values.
- **Privacy**: what is heard and seen lives in memory only, never in a file. Lines the phone says itself, reminders among them, are written to its cache while they are made and then deleted, at the next start if it crashed. What is sent to the computer, and from there to be written down, is an utterance in which the phone heard the name, and anything that begins within eight seconds of the name, of a tap to ask or of Operator speaking, whole, up to twenty seconds of it. Everything else stays on the phone, unless Active Operator is on or the phone cannot listen for the name by itself.
- **Testability**: every Android side effect sits behind a `core` port with a fake in tests.
