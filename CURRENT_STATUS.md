# CURRENT STATUS — OPERATOR

**January 2027, version 1.0.0-rc1:** Phases 1-9 of [the plan](docs/PLAN_TO_PLUG_IN_DAY.md) are built and under review in `docs/review/`. Nothing since 2026-09-25 has
run on the phone or the glasses; [docs/PLUG_IN_DAY.md](docs/PLUG_IN_DAY.md) is how that is done. What follows was written in September 2026.

**Current milestone:** 16 — Camera context. Milestones 14, 15 and 16 landed on 2026-09-06 and are
green in CI. Two of the three are deliberately partial and say so: Milestone 15 has no ring
hardware to test against (risk 10), and Milestone 16's glasses capture was not wired then (it is since ADR-059, and has never run on the glasses).
Deciding on its own is still off by default: see risk 49.

**`main` contains Milestones 0 through 13.** Milestones 1 and 2 passed on the target Galaxy and
Ray-Ban Meta on 2026-09-06; Milestone 3 still awaits the Meta SDK build. The **first live model call was made on 2026-09-06** and worked, as did memory retrieval
with real embeddings; transcription and TTS have still never run against a real provider. Both gaps are listed below, and the running order
for closing them is in [TESTING.md](TESTING.md).

**Last updated:** 2026-09-06

## What works (verified)

- **Milestone 14: feedback learning.** Four verdicts on anything Operator said - HELPFUL,
  UNWANTED, WRONG, TOO_LATE - stored with the confidence and relevance the comment carried.
  Complaints raise the floors for uninvited comments and approval never lowers them (ADR-045);
  the penalty decays over an hour and is capped, so one bad afternoon does not permanently mute
  Operator. `GET /feedback/summary` reports the mean scores of the comments the user rejected,
  which is the first instrument for risk 44 - the floors have been unmeasurable because they only
  judge a model that wants to speak, and it rarely does. Nothing is measured yet; the instrument
  is new and unused.
- **Milestone 15: a physical button, as gestures.** No ring exists, so what is built is a mapping
  over whatever key codes the platform delivers (ADR-047), not a driver: hold is push-to-talk, a
  tap asks or interrupts, a double tap toggles mute. Foreground only (risk 54). Testable today
  with any Bluetooth headset button.
- **Milestone 16: camera context.** `POST /look` describes an image and drops it - never to disk,
  never stored (ADR-049). Looking happens only when asked, with no ambient path at all, because a
  camera has no cheap local equivalent of the voice-activity gate that makes always-on listening
  defensible (ADR-048). The privacy rules travel with every request. **Glasses capture is not
  wired** (risk 57), so nothing produces an image on the device yet, and no live vision call has
  been made (risk 56).

- **Phone and Bluetooth audio on the target hardware, 2026-09-06.** A 4 s loopback captured
  clearly from the SM-S908U1 built-in microphone at 40% peak and played through the Ray-Ban Meta
  over A2DP. Explicit Ray-Ban SCO capture and `USAGE_VOICE_COMMUNICATION` playback were also
  clear. Samsung confirmed the communication device in about 1 s, and both `AudioRecord` and
  `AudioTrack` reported the glasses as their actual routed device. Disconnecting the glasses
  reset explicit SCO selections to DEFAULT; their immediate reconnect then restored Android's
  normal phone-input/glasses-output default routing. No audio error occurred.

- **Memory changes the decision, 2026-09-06.** The strongest result so far. The disputed-invoice
  conversation stayed silent with NO_CONFIRMED_FACT; with "the payment terms with Halvorsen Supply
  are net thirty" stored first, the *identical* conversation produced
  "I have Halvorsen Supply's payment terms recorded as net thirty" - confidence 0.95, relevance
  0.9. So the earlier silence was want of grounding rather than reticence, and the whole chain
  (memory -> retrieval -> decision -> response) works against live providers. It also labelled the
  memory **as** memory rather than asserting it as fact, which is the ContextAssembler rule
  appearing unprompted in real output. `RECENTLY_SPOKE` then correctly refused the next ambient
  call for free, exercising the comment interval that the first run never reached.

- **The decision model keeps quiet, 2026-09-06.** `scripts/decide-drill.ps1` against
  `openai/gpt-5.6-luna`: **0 of 4** ambient scenarios spoke, six local refusals cost nothing, and
  `DECIDED_RECENTLY` correctly refused an immediate repeat for free. The important part is *why*
  it was silent - `suppressedAfterModel` was false on every row, so the model declined of its own
  accord and the policy floors never fired. Chit-chat returned NOTHING_WORTH_SAYING; a disputed
  invoice figure in WORK mode returned NO_VERIFIED_INFORMATION, declining for want of grounding
  rather than relevance. Both invited triggers answered normally. Ambient decisions took
  1447-1981 ms. Two things this does **not** establish: the confidence and relevance floors are
  still untested, because nothing reached them (risk 44), and four constructed scenarios are not
  a real room (risk 43).

- **Memory works against a real model, 2026-09-06.** The brief's acceptance scenario end to end
  with live embeddings: "Remember that Chris handles the west territory" stored **free**
  (`model: none`, no round trip) and came back `embedded: true`; "Who handles the west?" retrieved
  it at semantic **0.62**, confidence 0.95, `retrievalMillis` 310, and was answered correctly.
  Milestone 7 is real rather than test-green. Caveat worth keeping: one easy query against a store
  holding one memory says nothing about precision with a full store (risk 31).

- **First live model call, 2026-09-06.** `POST /ai/respond` answered on
  `deepseek/deepseek-v4-flash` (OpenRouter, routed upstream to DigitalOcean) in **2019 ms** for
  **$0.0000688**, spending 1004 input tokens on the personality prompt. The request and success
  wire formats inferred from `@openrouter/ai-sdk-provider` 3.0.0 are correct (risk 27); risk 28
  closes and risk 7 has a real number. Two things to carry forward: 2 s is slow for a flash tier
  and adds to the Milestone 13 settle delay (risk 47), and **no live call has failed yet**, so the
  error envelope is still only SDK-derived. At the risk-48 ceiling that cost is about 1 cent per
  hour of ambient deciding.

- Milestone 13: Active Operator. `AmbientDecider` watches the rolling transcript and, once
  switched on, decides on its own after a lull rather than on a button press; Operator's own last
  line is never a trigger. `ConversationPolicy` gains the only limits that hold while Operator
  stays silent — an interval between *asking* and a five-minute budget — enforced on the backend,
  because the previous limits all keyed on speaking and bounded nothing during silence. Off by
  default, not persisted, and turned off by emergency mute. 13 new tests.
- Milestone 12: the decision stage. `ConversationPolicy` refuses locally — on mute, OFF, modes
  that never volunteer, an empty transcript, the comment interval and the five-minute cap —
  before any model is asked, so a refused moment costs nothing. What survives goes to the
  decision model, and what the model returns is reviewed by the same rules: confidence and
  relevance floors for unprompted comments, three sentences maximum, and no repeating itself.
  Every failure is silence. `POST /decide` reports the outcome, whether it was free, and whether
  the model was overruled. COMMENT NOW now actually asks. 42 new tests.
- Milestone 11: rolling transcription. `RollingTranscript` holds the last
  `ROLLING_CONTEXT_SECONDS` of conversation in memory, bounded by age and by entry
  count and pruned on read as well as on write. Transcripts join it as they arrive;
  `POST /ai/respond` accepts the window and puts it in front of the model as conversation, capped
  server-side at 80 lines of 500 characters. `TranscriptionService` is a foreground service with
  `FOREGROUND_SERVICE_MICROPHONE` so listening survives the screen going off, with an ongoing
  notification that says so and stops it in one tap. FORGET WHAT WAS SAID drops the window.
- Milestone 8: the hearing path. `VoiceActivityDetector` gates on RMS against a noise floor it
  calibrates to the room, with onset and hangover hysteresis; `SpeechSegmenter` turns frames into
  whole utterances using bounded in-memory buffers and a pre-roll, discards anything too short to
  be speech, and caps a monologue rather than buffering it; `WavEncoder` containerises in memory.
  On the backend, `OpenAiCompatibleTranscriptionProvider` posts multipart to
  `/audio/transcriptions` at a configurable base URL and `POST /transcribe` takes raw PCM-16.
  On the phone, `ContinuousMicrophone` streams frames and `ListenController` drives
  microphone → detection → utterance → backend → transcript, with a Listen panel that shows the
  level, the status, and the transcripts it is holding in memory. 54 new tests (core 39 to 61,
  backend 73 to 95, app 8 to 18), all green in CI run #14 along with `assembleDebug`.
- Milestone 7: memory-aware answering. `MemoryRetrievalEngine` blends semantic, lexical, and
  entity-linked candidates and applies a relevance floor; `MemoryScopePolicy` decides which
  privacy scopes a mode may read; `MemoryWriteEngine` recognises "remember that…" and stores it
  without a model call; `ContextAssembler` builds the runtime block and labels memories as memory
  rather than live data. 73 backend tests pass, including the brief's acceptance scenario end to
  end over HTTP: storing "Chris handles the west" and then answering "Who handles the west?" with
  that memory in front of the model.

- Milestone 6: OpenRouter provider (wire format verified against OpenRouter's own
  published SDK, see risk 27), `ModelRouter` for the FAST/DEEP/VISION tiers, `PromptLibrary`
  loading versioned personality prompts, `POST /ai/respond`, `GET /usage`, and an in-process
  `UsageTracker`. 45 backend unit tests pass locally, 23 of them new, including the provider
  against a mock HTTP engine (success, error envelope on both 4xx and 200, unknown fields,
  transport failure) and the route (routing, failure mapping, usage counting, no prompt echo).
  On the phone, the Ask Operator panel and its backend client, with 3 unit tests. CI run #6 is
  green on core and backend tests, app unit tests, `assembleDebug`, and the pgvector integration
  job.

- Memory database v1: normalized schema (users, organizations, people, projects, memories,
  memory_embeddings on pgvector, memory_events, conversation_sessions), `MemoryStore` with
  create / get / search / update / delete / disable / mark-incorrect / touch / events /
  embeddings / cosine similarity, REST API, idempotent demo memories. 22 backend unit tests
  pass; the CI integration job runs `backend/scripts/memory_api_smoke.py` against real
  PostgreSQL + pgvector (create, duplicate 409, search filters, patch, embeddings + similarity,
  disable/enable, mark-incorrect, events, delete → 404, demo seed idempotence).
- `:backend` (Ktor 3.5, HikariCP, Flyway, pgvector): `/health` with truthful database and
  provider status, redacted config, `.env` loading; 10 unit tests pass locally and in CI, and the
  CI integration job boots it against `pgvector/pgvector:0.8.6-pg17` and gets `status: ok` with
  the pgvector version reported.
- `:core` compiles and its 39 unit tests pass locally and in CI.
- `:app` and `:glasses-meta` compile (`assembleDebug`, SDK pulled from GitHub Packages with the
  workflow token) and app unit tests pass in GitHub Actions. The APK is no longer attached: it was
  signed with a key of that run and not paired, so it could not be used. Build it on the computer.

## What is implemented but NOT yet exercised for real

- ElevenLabs TTS: backend-only credentials, configurable voice/model IDs, streaming
  `pcm_24000` synthesis through `POST /tts/synthesize`, incremental Android `AudioTrack`
  playback using the selected output route, STOP SPEAKING, emergency-mute cancellation,
  first-audio timing, TTS character accounting, and mock-backed provider, route, and controller
  tests are implemented. Configure `ELEVENLABS_API_KEY`, `OPERATOR_TTS_PROVIDER=elevenlabs`,
  `OPERATOR_ELEVENLABS_VOICE_ID`, and `OPERATOR_ELEVENLABS_MODEL_ID` on the backend, then use
  SPEAK ANSWER in the app. Audio streams as raw signed 16-bit little-endian mono PCM at 24 kHz;
  the API key never enters the APK.
- Milestone 8 end to end: no live transcription call has ever been made. Every test uses a mock
  HTTP engine or a fake provider. To try it for real, put `TRANSCRIPTION_API_KEY` and
  `OPERATOR_TRANSCRIPTION_MODEL_ID` in the backend `.env` (optionally
  `OPERATOR_TRANSCRIPTION_BASE_URL` to point at another vendor or a self-hosted Whisper), then
  use the Listen panel. Risks 34 and 35.
- Voice-activity thresholds have never been measured on a real microphone; they were chosen to be
  testable. Risk 33. Speech recognition over a narrowband Bluetooth SCO link is also unmeasured
  (risk 36).
- Semantic retrieval has never run against a real embedding model. Set
  `OPERATOR_EMBEDDING_MODEL_ID` alongside the OpenRouter key to enable it; without it retrieval is
  lexical and structured only, which is a supported mode rather than a failure. Risks 30 to 32.

## What is implemented but NOT yet verified on a device

- Milestone 10: `GlassesAudioCoordinator` enforces half-duplex use of the shared Bluetooth
  communication route. If listening was active, speech pauses the microphone and resumes it after
  playback; explicit stop/mute revokes pending resume. The Glasses Audio panel shows selected and
  actual hearing/voice routes and whether Bluetooth endpoints are ready for the device check.
  This cannot establish Ray-Ban route reliability, Meta AI coexistence, or battery impact without
  the target phone and glasses.
- Milestone 3: `:glasses-meta` wraps the Meta Wearables Device Access Toolkit 0.9.0 behind
  `GlassesProvider`: SDK initialisation, registration with the Meta AI app, linked-device list
  with metadata, device session start/stop, camera-permission check, firmware-update link, and
  MockDeviceKit developer actions. Glasses panel + GLASSES subsystem indicator. Capability
  findings are in `docs/META_GLASSES.md`.

## Key finding

The Meta toolkit exposes **no microphone or speaker API** (0.9.0). Glasses audio stays on the
standard Bluetooth path built in Milestone 2. The SDK contributes camera, device state,
registration, and mock testing.

## Build notes

- The SDK lives on GitHub Packages and needs a token with `read:packages`. With
  `github_token` in `local.properties` (or `GITHUB_TOKEN` in the environment) the
  `:glasses-meta` module is included; without it the app still builds and the Glasses panel
  says "not compiled in". CI passes `GITHUB_TOKEN` and forces `-Poperator.metaSdk=true`.
- minSdk is now 31 (Android 12), matching Meta's samples and the communication-device API.

## What does not work / not started

- Transcription does not feed the model: `POST /transcribe` returns a transcript and stops there.
  Turning speech into an answer needs the decision engine and rolling context (Milestones 11-12).
- Listening is still started by hand: the user presses START LISTENING. It now continues in the
  background until stopped, but Operator never decides on its own to start.
- Operator's own replies never reach the rolling window: nothing speaks yet (Milestone 9).
- Active Operator exists but is off by default, and nobody has run it against a real model. The
  thresholds, the settle delay, and the decision budget are all estimates (risks 43-44, 47-49).
- No authentication (single default user, ADR-021).
- Camera streaming/photo (Milestone 16), rolling context, decision
  engine, BLE ring, integrations.
- No launcher icon.

## Current blockers

- Human verification on hardware. Milestone 3 additionally needs: the Meta AI app with
  Developer Mode enabled, the glasses paired to it, and a GitHub token for the build.
- In this authoring sandbox, Gradle 9.6 cannot close/read its distribution JARs and fails before
  project configuration with `AccessDeniedException`. Fresh Gradle homes and JDK 17/21 produced
  the same result, so the combined M8/M9 tests need a normal local or CI run.

## Next tests

The running order across all of them — setup, keys per stage, what to record, and what to do
when something is wrong — is in [TESTING.md](TESTING.md). The per-milestone detail below is
what each stage of that plan expands into.

Milestone 9 (voice): run the mock test suites in CI, configure a test ElevenLabs voice/model,
ask a typed question, tap SPEAK ANSWER, verify audio begins incrementally on the selected route,
then verify STOP SPEAKING and emergency mute stop it immediately. Record first-audio latency.

Milestone 10 (glasses audio): select the Ray-Ban Bluetooth input and output, start listening,
then speak an answer. Confirm the hearing route is the glasses mic, listening pauses during
speech, the voice route is the glasses speaker, and listening resumes afterward. Repeat while
music and Meta AI are active, disconnect/reconnect once, and record route changes and battery
impact over a one-hour session.

Milestone 1 (phone audio): launch → GRANT MICROPHONE → RECORD TEST → PLAY TEST → speech
understandable → actual devices correct.

Milestone 2 (Bluetooth): GRANT BLUETOOTH → paired list shows headset/glasses → OUTPUT=A2DP
PLAY TEST → INPUT=SCO RECORD TEST with route-log "Communication device active" → OUTPUT=SCO
PLAY TEST → disconnect falls back to DEFAULT → note SCO bring-up time.

Milestone 8 (hearing): configure `TRANSCRIPTION_API_KEY` + `OPERATOR_TRANSCRIPTION_MODEL_ID` on
the backend → GRANT MICROPHONE → START LISTENING → the status should read "Learning the room",
then "Listening" → stay silent for 30 s and confirm the utterance count stays at 0 and nothing
reaches the backend → speak one sentence → status goes to "Capturing speech" then "Transcribing"
and the transcript appears → note the round trip → STOP LISTENING mid-sentence and confirm no
transcript arrives afterwards → repeat with INPUT set to the glasses/headset (SCO) and compare
accuracy against the phone's own microphone (risk 36) → repeat in a noisy room and confirm the
gate does not latch open (risk 33).

Milestone 11 (rolling transcription): START LISTENING → confirm the "Operator is listening"
notification appears → lock the screen, talk, unlock, and confirm the lines are in the Rolling
conversation panel (risk 38) → tap STOP on the notification and confirm the microphone closes →
ask a question in the Ask Operator panel and check "Conversation sent" reports the lines →
FORGET WHAT WAS SAID empties the panel and the next question sends 0 lines → leave it running an
hour and note battery drain and the `GET /usage` transcription spend (risks 39-41).

Milestone 12 (deciding): configure `OPERATOR_DECISION_MODEL_ID` → talk for a minute with
listening on → ANYTHING TO SAY? → expect SILENT far more often than SPOKE, and check the REASON
and whether it was free or a model call → press it twice quickly and confirm the second is
refused as RECENTLY_SPOKE → set mode to QUIET and confirm it is refused free, without a model
call → mute and confirm COMMENT NOW is refused → the real question is whether the model stays
quiet in an ordinary conversation (risk 43); if it chatters, the prompt and the floors need work
before ambient deciding is wired up.

Milestone 13 (active): with listening on and a decision model configured, switch ACTIVE OPERATOR
on → talk normally for ten minutes → the question is whether it stays quiet; count how often it
speaks and whether any of it was worth hearing → check `GET /usage` for what the decisions cost
and compare against the budget → confirm it waits for a pause rather than cutting in → confirm it
never reacts to its own last line → mute and confirm it switches itself off (risks 47-49).

Milestone 3 (Meta SDK): follow the device test plan in `docs/META_GLASSES.md` (register,
device list, session start/stop, camera permission, mock kit) and record the glasses' reported
device type string.
