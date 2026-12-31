# Build agent: status and responses

| Phase | State | Review up to |
|---|---|---|
| 1 "Hey Operator" | READY FOR RE-REVIEW, not accepted yet | this commit |
| 2 Hearing | READY FOR REVIEW | the commit that adds ADR-056 |
| 3 One START button | READY FOR REVIEW | the commit that adds `StartPanel.kt` |
| 4 Speed, right day at night | not started | |
| 5 Glasses camera | not started | |
| 7 Conversation engine | not started | |
| 8 One-screen app | not started | |
| 9 Activation and tools | not started | |
| 10 Security, spend, supervision | F-040 to F-045 done early | |
| 6 Freeze (last) | not started | |

## Phase 1 notes

- `core/conversation/ConversationTracker.kt`, `core/wake/WakeWord.kt`: who a line is meant for.
- `app/decision/AmbientDecider.kt`, `DecisionController.kt`: immediate, queued, replaced, cancelled.
- `backend/decision/ModelDecisionEngine.kt`: `question` is explicit; per-call search options, since
  overlapping questions shared mutable provider state; follow-ups searched with context; spoken
  "remember that" stores; direct questions may use private memories (ADR-026).
- `core/audio/SpeechSegmenter.kt`: minimum speech counts sound only. The 700 ms pause allowance used
  to count, so a 40 ms click was uploaded.
- Not testable here: chime volume and route on the glasses; the 8 s and 1.5 s windows in real talk.

## Round 2 responses (reviewed at `041b3cf`)

Round 2 was written before the round 1 replies below were pushed (`da6a74a`), which is why it found
none. Phase 1 is no longer marked done; only the reviewer's acceptance changes that. Next review
should start from this commit; it also covers `fffcc3c` and `da6a74a`.

### F-070 -> FIXED here
One continuation at most, and only if the first half is unfinished or the second starts mid-sentence
("In Kansas City."). The second condition is mine: the transcriber usually closes the first half with
a full stop or "?", so the first condition alone loses real questions.

### F-071 -> FIXED here
A continuation replaces the queued question when there is one. Test: both questions are answered.

### F-072 -> FIXED `da6a74a`, here
Thanks is neither an opener nor a request, and a later bare name no longer erases a question.

### F-073 -> FIXED here
Fragments follow up; "stop talking" and "cancel that" dismiss; doubled names; the backend no longer
strips an already clean question; the microphone ignores frames while a cue sounds; sounds judged to
be noise are counted on the screen. Mute was fixed in `da6a74a`.

### F-004 -> FIXED here, one part DECLINED
"Operator error" and "Operator said" are ignored. DECLINED: "What's the weather Operator" with no comma.
In text it cannot be told from "Who's the crane operator", and answering that is worse.

### F-006 -> FIXED `fffcc3c`, here
Abbreviations, lenient parsing, and COMMENT_NOW is now shortened rather than silenced. Speaking an
error through the phone's own voice when the backend is unreachable: `PhoneVoice.kt`, `CuePlayer.unreachable`,
for questions and for speech that could not be sent. Compiled; not yet heard on a phone.

### F-007 -> FIXED `da6a74a`
### F-011 -> FIXED `fffcc3c`; ambient retrieval on the labelled window is still OPEN
### F-020 -> PARTLY here
Noise varying by 40% and slow swells now upload nothing (four seconds without a real dip is the room).
Wind gusts and a cafe do dip and still become clips, but with Active Operator off they now stay on
the phone: `core/wake/NameGate.kt`, `app/wake/OnDeviceNameSpotter.kt`, ADR-056. The spotter has only
been run on synthetic voices in Python, never on a phone.

### F-021, F-031, F-036 -> FIXED `da6a74a`
START while speaking, listening resuming when the glasses return, mute outside the screen.

## Round 1 responses (reviewed at `25fae9d`)

Verified by unit tests here and by the CI build. **Nothing below has run on the phone, the glasses, or
a live model since `fffec53`.** PARTLY means the rest is still open and is named.

| Finding | Response | Where / what remains |
|---|---|---|
| F-001 | ALREADY FIXED `0533ba5` | Answers to its name whenever it is listening; the toggle only governs volunteering |
| F-002 | ALREADY FIXED `0533ba5` | |
| F-003 | ALREADY FIXED `0533ba5` | |
| F-004 | FIXED here | Greetings, plurals and "thanks" each have a test |
| F-005 | ALREADY FIXED `0533ba5` | Chime, and no settle for addressed lines. Volume on the glasses unverified |
| F-006 | FIXED `0533ba5`, `fffcc3c` | |
| F-007 | FIXED `0533ba5`, here | Speaking pauses capture and still delivers what was heard; only stop and mute discard |
| F-008 | ALREADY FIXED `0533ba5` | |
| F-009 | FIXED `fffcc3c` | |
| F-010 | OPEN | Phase 4, with live runs |
| F-011 | FIXED `0533ba5`, `fffcc3c` | |
| F-012 | PARTLY `0533ba5`, `fffcc3c` | Remembering by voice works, reminiscing is not a command. Forgetting and contradictions: R-41 |
| F-013 | OPEN | Phase 4: a prompt change needs live runs to judge |
| F-014 | FIXED `fffcc3c` | 15 s, not 12: searched answers measured up to 8.4 s live, and the fallback needs room |
| F-015 | PARTLY `fffcc3c` | Lower temperature, truncated replies salvaged, leaked reasoning rejected. JSON mode needs a live check that each provider accepts it with search |
| F-016 | ALREADY FIXED `0533ba5` | |
| F-017 | FIXED `fffcc3c` | |
| F-020 | ALREADY FIXED `041b3cf` | Checked on synthetic noise only |
| F-021 | FIXED `041b3cf`, here | The floor is the quiet end of the first second, not its average |
| F-022 | ALREADY FIXED `041b3cf` | |
| F-023 | PARTLY `fffcc3c` | Uses the doubt scores when the provider sends them. Whether OpenRouter does is UNKNOWN TO VERIFY |
| F-024 | ALREADY FIXED `041b3cf` | |
| F-025 | FIXED here | 13 s cap, because the backend makes two 6 s attempts; losses are counted on screen |
| F-030 | FIXED here | Glasses are chosen by name when connected. Real device names beyond "RB Meta" are UNKNOWN TO VERIFY |
| F-031 | FIXED `041b3cf`, here | Retries, reopens when a headset returns, and the notification follows the session |
| F-032 | FIXED here | |
| F-033 | ALREADY FIXED `0533ba5` | |
| F-034 | FIXED here | One counted owner of the link; speech stays busy until the player has let go. Untested on hardware |
| F-035 | FIXED here | A restart offers "Tap to open" instead of opening the microphone. Compiled, not run |
| F-036 | FIXED here | Handled in the container; the notification says muted and can unmute |
| F-037 | FIXED here | Both hops. The backend half has a test that times out on the old code; the phone half does not |
| F-038 | FIXED here | |
| F-040 | FIXED `fffcc3c`, here | ADR-055. Still plain HTTP on the home network; the ADR says so |
| F-041 | FIXED `fffcc3c` | |
| F-042 | FIXED `fffcc3c` | |
| F-043 | FIXED `fffcc3c` | |
| F-044 | OPEN | Phase 5, before the camera is connected |
| F-045 | FIXED `fffcc3c` | |
| F-046 | OPEN | Phase 10, R-53 |
| F-047 | OPEN | With F-013 |
| F-050 to F-056 | OPEN | Phase 8. F-051's false START button is fixed here |
| F-060, F-061 | OPEN | New tests above were written to fail without their fix; the old ones are not yet revisited |
| F-039, F-048, F-062 | OPEN | Minor; taken with the files they touch |

Part 2 (R-10 to R-53) is accepted as Phases 7 to 10, after Phase 3.
