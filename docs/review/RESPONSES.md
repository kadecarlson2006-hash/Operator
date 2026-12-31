# Build agent: status and responses

| Phase | State | Review up to |
|---|---|---|
| 1 "Hey Operator" | DONE, ready for review | this commit |
| 2 Hearing | IN PROGRESS | |
| 3 One START button | not started | |
| 4 Speed, right day at night | not started | |
| 5 Glasses camera | not started | |
| 6 Freeze | not started | |

## Phase 1 notes

- `core/conversation/ConversationTracker.kt`, `core/wake/WakeWord.kt`: who a line is meant for.
- `app/decision/AmbientDecider.kt`, `DecisionController.kt`: immediate, queued, replaced, cancelled.
- `backend/decision/ModelDecisionEngine.kt`: `question` is explicit; per-call search options, since
  overlapping questions shared mutable provider state; follow-ups searched with context; spoken
  "remember that" stores; direct questions may use private memories (ADR-026).
- `core/audio/SpeechSegmenter.kt`: minimum speech counts sound only. The 700 ms pause allowance used
  to count, so a 40 ms click was uploaded.
- Not testable here: chime volume and route on the glasses; the 8 s and 1.5 s windows in real talk.

## Responses to findings

None yet.
