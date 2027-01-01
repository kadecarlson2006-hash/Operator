# Plan to plug-in day

Written 2026-12-31. The phone cannot be plugged in for two days. Goal: when it is, one install
gives a hands-free Operator: put the glasses on, tap START once, say "Hey Operator", get an answer.

Everything here can be built without the phone. What cannot be proven without it is listed at the
end, so plug-in day is a short checklist rather than a debugging session.

## Gaps found in the code (these decide the order)

1. "Hey Operator, ..." is recognised but not stripped: `WakeWord.stripAddress` only looks at the
   first word. The question goes to search as "Hey Operator, what's the weather", and "hey" also
   forces the slow query rewrite (`QueryNeedsRewrite`).
2. "Hey Operator" + a pause + the question becomes two utterances. Only the last line is checked
   for the name (`AmbientDecider`), so the question is judged as ambient and gets silence.
3. There is no follow-up: every question needs the name again.
4. A direct question waits the same 2.5 s settle delay as room chatter.
5. A question asked while another decision is in flight is dropped (`DecisionController.request`
   returns false and nothing retries).
6. After Operator speaks, listening restarts from scratch and is deaf for the 1 s calibration.
7. Nothing is persisted in the app: mode, Active Operator, glasses mic/speaker all reset.
8. The backend address is compiled into the app, and the PC's address has changed before.
9. The backend has no authentication. Fine on home Wi-Fi, not acceptable anywhere else.
10. Postgres is not running on the PC, so memories vanish when the backend restarts.
11. Phone vibration opens the voice gate; the glasses mic lost the first word of a sentence.
12. The microphone is off while Operator talks, so "Operator, stop" cannot work by voice.

## Phase 1 - "Hey Operator" just works

- Strip the name in any opening form (Hey / OK / Yo Operator). Fixes 1.
- Conversation state in `:core`, fully unit-tested: name heard -> short chime, then the next
  utterance is the question; after an answer, about 8 s of follow-up without the name. Fixes 2, 3.
- Addressed questions skip the 2.5 s settle; ambient keeps it. Fixes 4.
- Hold the newest direct question while busy and run it next. Fixes 5.
- Spoken failure instead of silence when a direct question cannot be answered.

Done when: scripted conversations covering each case pass, and ambient chatter still gets silence.

## Phase 2 - Hears properly

- Keep the learned noise floor across speaking, so there is no deaf second. Fixes 6.
- Longer pre-roll before speech onset for the clipped first word; reject vibration (energy shape
  plus a longer onset). Fixes 11 as far as recordings allow.
- Replay harness: synthetic speech, noise and buzz through the real detector and segmenter on the
  JVM. Synthetic only; no recordings of anyone.
- On-device wake word, investigated first: today every utterance in the room is uploaded just to
  look for the name. If a licensed-for-us engine can spot "operator" reliably in the harness, add
  an "only when I say the name" listening setting that uploads nothing until then. If not, it is
  dropped, not faked. UNKNOWN TO VERIFY.

## Phase 3 - Just works when you open it

- One START button: glasses mic and speaker if connected, listening, Active Operator, ACTIVE mode.
- Remember all of it; reselect the glasses when they reconnect. Listening still starts with a tap:
  Android restricts starting the microphone from the background, and it should be deliberate.
- Backend address editable in the app, plus automatic discovery on home Wi-Fi. Fixes 8.
- Shared token between app and backend. Fixes 9.
- `start-operator.ps1`: starts Postgres and the backend, checks keys, prints the address. Fixes 10.
- CI runs the app on an Android emulator: launch, START, settings survive a restart.

## Phase 4 - Faster, and right at night

- Stream the spoken answer sentence by sentence if the JSON contract allows it; otherwise trim.
- Weather from the US National Weather Service directly, with real dates, rather than web search.
  That removes "tomorrow called today" at the source. Search stays as the fallback.
- Second transcription provider when the first stalls, with a shorter timeout.
- Target: under 4 s from end of question to first word. Not promised; measured.

## Phase 5 - The glasses camera

- "Operator, what am I looking at?" -> photo through `mwdat-camera` -> `/look` -> spoken answer,
  only ever when asked. Built and tested against Meta's MockDeviceKit.
- The existing privacy rules (never identify people, never store the image) get live tests.

## Phase 6 - Freeze

Full tests, live run of the goal sentences 8 times each, version bump, CI green, tag. No feature
work after this point.

Order of sacrifice if something runs long: camera, then on-device wake word, then streaming.
Phases 1-3 are not negotiable.

## Plug-in day (in this order; stop and fix at the first failure)

0. In `.env` on the PC, set `OPERATOR_HOME_LOCATION` to your town and state, such as `Salina, Kansas`, so
   "what's the weather" works with no place in it.

1. Run `start-operator.ps1`, install, open, tap START with the glasses on.
2. "Hey Operator, what's the weather in Salina today" in one breath.
3. "Hey Operator" ... pause ... "who do the Chiefs play next?" Then a follow-up without the name.
4. 30 s of silence: 0 uploads. Buzz the phone: 0 uploads.
5. Compare the first word on the glasses mic over ten sentences.
6. Screen off, phone in pocket, ask again.
7. Take the glasses off and put them back on; ask again without touching the phone.
8. In the glasses panel tap REGISTER WITH META AI, come back, tap ALLOW CAMERA, then ask "what am I
   looking at?" Time it, and check the next question is still heard through the glasses.
9. Say "Operator, remind me in two minutes to stretch", once with the glasses on and once with them off.
   On: a chime and the words in your ear. Off: a notification only. Locked: it says "Reminder" and no more.
   Then "Operator, set an alarm for" a few minutes ahead, screen off: is it loud enough?
10. Take a phone call, then a call in an app such as WhatsApp, with Operator listening. Its notification should say
   "Operator is waiting" and nothing should be heard from it. After hanging up, ask it something.
11. "Operator, what's on my calendar?" It says it is not allowed yet. Open the app, allow it, ask again, and compare with
   your calendar. Then read YOU WAITED in the decision panel after a few questions.
12. One hour of normal use: battery, cost, missed questions, unwanted comments.

## What only the phone and glasses can answer

- Glasses microphone quality over Bluetooth, and whether onset clipping is really fixed.
- Whether Meta AI takes the microphone away.
- Whether Samsung kills long listening with the screen off.
- Voice interruption ("Operator, stop"): needs the mic open while speaking, where Operator would
  hear itself. Stays a button until echo behaviour is measured on the glasses.
- Every camera behaviour beyond the mock.
