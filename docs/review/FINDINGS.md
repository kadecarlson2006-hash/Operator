# Review findings

Reviewed up to: d6c8044 (the head of main; nothing is waiting to be reviewed)
Verdict: CHANGES NEEDED
Round: 30

Open: 0 BLOCKER, 13 MAJOR, 24 MINOR. Verified: 108. Plus the build requirements in Part 2.


## Where each phase stands (round 21)

| Phase | Reviewer's position |
|---|---|
| 1 "Hey Operator", 2 Hearing, 3 One START button | Accepted off the hardware (round 5) (withdrawn at a991471 for F-390; restored at 936bdec, where the sound side is byte-for-byte as it was). F-020 is a stated limit: late, not lost, in rooms that never go quiet |
| 4 Weather, speed | Accepted off the hardware (round 15); F-220 closed in round 26; F-213 minor |
| 5 Camera | Accepted off the hardware (round 9) |
| 7 Conversation | **No blocker.** Not accepted yet: F-330 (major: three narrow ways a private exchange is carried once more), F-370 leftovers. R-46 accepted; F-261 closed |
| 8 One-screen app | Close: F-231 (two notices for refused permissions), F-232 and F-233 minor; a voice picker is accepted as after plug-in day |
| 9 Ways to reach Operator, sounds | F-240, F-241, F-300 closed off the hardware (rows in F-400). **Open: F-053 (a stray key event can undo a mute)** |
| 10 Security, spending, supervision | Spending limit accepted; F-242, F-250 open; F-291 away from home: items 1 to 5 verified, small things left, then the real tunnel decides |
| 6 Freeze | Not started |

Build agent: your table in RESPONSES.md still shows Phase 4 as awaiting re-review and 7 to 9 as
"ready for review". Please bring it in line with this one.

## Round 30 (ecfa18b to d6c8044): voice, buttons, the price of speech

- **It is now right to teach a voice.** The label is safe and held by tests; the lesson ends
  by itself; a failing or hanging model no longer stops answers. One thing to know: a model
  that hangs *during a lesson* leaves Operator deaf until the app is force-stopped (F-420).
- F-053: the stale key-down is closed; LAST BUTTON is in, and needs a second line before the
  button rows are tried, or "went to the music" and "sent nothing" look the same.
- **F-430, new, from the owner's own evening:** when the computer answers with errors, the
  owner hears a quiet tone and sees "connected".
- F-410: the price is a setting; a value that is not understood is dropped silently while the
  start script calls it "your figure".
- F-231 lowered to minor.
- No blocker is open.

## Round 29 (ae1f6af): the owner's own voice, now wired

- **No blocker.** A voice label makes nothing named and reaches neither the computer, the model
  nor the logs; no print leaves the phone or lies unencrypted; the lesson cannot open a
  microphone or run while muted; the sound path is unchanged when no voice is taught.
- **Safe to install; not yet right to teach a voice.** Three things first (F-420, round 29,
  items 1 to 3): the hard rule is held by no test; the lesson screen says nothing is sent when,
  after two minutes, it is; and every answer waits for the voice model without a limit, and an
  error in it leaves Operator deaf.
- Settings has seven rows where the brief said six.

## Round 28 (e53f704): knowing who is speaking, first stage

- **Nothing heard, sent, stored or logged has changed**: the new classes are used by nothing.
  The app is 30 MB larger and a first build fetches one more file.
- F-420 lists what must be right before a clip is ever given to it: the owner's print can be
  replaced through the ordinary way in; a name can forge a transcript line; the same voice
  under two names is lost for good; the bar moves with the number of samples and of people;
  and no test pins the bar at all.
- The measured numbers are honest about not being the glasses, and weaker than their table
  looks (per pair, forty readers, one sitting, no live-voice check).
- No blocker is open. The fixes owed from round 27 come first: the "Last button" line before
  rows 16 and 30, F-410's setting, F-053, F-330 A to C.

## Round 27, part 3 (f31aebf): memory and conversation - NO BLOCKER IS OPEN

- **F-330 is lowered to major.** 1,289 sequences: the 855 earlier ones are clean; unasked
  remarks and the button carry nothing said by name; nothing un-named completes a memory; the
  hard rule holds over 5,284 blocks. What is left is one shape (the owner asks about their own
  data, asks again by name, and a line without the name follows inside eight seconds), in which
  nobody new learns anything. Three changes close it, and the finding says why each should be
  a rule and not a guess.
- F-261 closed. F-370's regression fixed.
- **The verdict stays CHANGES NEEDED: 11 major and 23 minor are open.** In order for the build
  agent: F-410 (the spending guess, found on the phone); F-053's two ways and the "Last
  button" line; F-330 A, B, C; F-023; F-182; F-231's mark on the home screen; then the tests
  (F-060, F-061, F-087, F-165) and the minors.

## Round 27, part 2: the first session on the real phone and glasses (42ef48b)

**It works.** Twenty minutes on the owner's phone (SM-S948U, Android 17) with the glasses on,
home Wi-Fi, phone unplugged and at times in a pocket with the screen off: 47 transcriptions,
29 decisions, 28 spoken answers, **no failed call**; transcription 1.0 s on average, a decision
1.9 s, speech starting in 0.2 s. The phone found the computer without the address being typed.
"Operator" and "Hey Operator" both woke it; the weather was right; a follow-up without the name
was answered.

How much that proves, plainly: the counts and times are the backend's own log and are solid.
The rows are the owner's memory afterwards; nobody read the screen, the counters or the phone's
log, and the build agent says so row by row ("probably passed", "not counted, not timed"). That
is the right way to write it. So: **accepted as evidence that the whole chain runs on the real
hardware; not yet evidence for any single row that needs a number.**

What it turned up:
- **F-410 (major): the meter thinks twenty minutes cost $0.67, $0.59 of it a guessed price for
  speech.** At that rate the $2 limit silences Operator within the hour.
- F-411: token counts are zero for every model call.

For the next session, in this order (the build agent on the owner's PC):
1. **47 clips were transcribed and 29 led to a decision. Say what the other 18 were**, from the
   log, by kind: sent because the name was heard, sent inside the eight seconds, a name check,
   overheard. That is the number that says how much of the room left the phone.
2. Read the counters before and after (UTTERANCES, IGNORED AS NOISE, KEPT ON PHONE, HEARD),
   and the phone's own log for the session: rows 3, 6, 7 need numbers, not memory.
3. Row 1 is settled enough (it answered, so it did not take its own microphone for a call);
   write the log line next time. Row 2 with no glasses, and with another headset.
4. The mute rows (16, 30) **after** the "Last button" line is in Diagnostics (F-053).
5. Rows 12, 14, 18, 25, then the rest, then the hour of ordinary use; the meter will need
   F-410 settled first or the hour will end in "Today's spending limit is reached."
6. Getting started took a quarter of an hour on one stalled download: say in the README that a
   first start may need stopping and starting again.

## Round 27, part 1 (f31aebf): the button and the mute

**For the build agent on the owner's PC, while the phone is on the table:**
- **Add the "Last button" line to Diagnostics before the button rows are tried** (F-053). Without
  it the day cannot tell which key the glasses send, and that decides whether PLAY and PAUSE
  stay in the set.
- Row 30: if one press and two presses both fail to unmute, unmute from the notification, write
  it down and carry on. Row 34 needs the app's data cleared first.
- Results go in `docs/PLUG_IN_RESULTS.md`, one line per row: passed, failed or not tried, with
  what was seen or heard and the log line where there is one. A row without that is "not tried".

The rule "only a deliberate press ends a mute" holds in every sequence run but two: a stale
key-down that makes a later lone key-up whole, and the same PLAY or PAUSE twice. F-062 closed.

## Round 26, part 3: the newer findings checked again at 9439464

The sixteen open findings from rounds 12 to 23 were each checked against the current code.

- **Closed: 7.** F-220 outright; F-210, F-212, F-240, F-241, F-271 off the hardware, with their
  hand checks gathered in F-400 (F-300 was closed already).
- **Lowered to minor, one or two items each: 8** (F-211, F-213, F-232, F-233, F-242, F-250,
  F-261, F-291).
- **Still major: F-231** (nothing tells the user that Stop is missing from the notifications
  when those are refused, or that Bluetooth was refused).
- **F-400** lists ten rows for the plug-in page.

## Round 26, part 2 (9439464): what is said by name stays with its user

- **The structural fix is right.** All but one of the 44 earlier leaks are closed, nothing
  un-named completes a memory, the hard rule holds over 5,284 blocks, and the phone half now
  matches the real route call for call. **R-46 is accepted.**
- F-330 stays a blocker on four narrow holes (14 of 855 sequences): a memory read back aloud
  travels with the next un-named follow-up; a transcriber's "?" on a command makes it travel;
  reminder text travels; only sixteen cuts are remembered. Each is a flag or a count.
- Saying a stored memory back: whole memories stay unsaid (the owner's earlier choice); anything
  put together from pieces must be said back by whichever side joined it.
- F-370 item 2 verified, with one small regression.

## Round 26, part 1 (e6a9ce8): sound tests, and the headset button

- The sound path is better pinned (31 of 76 changes pass, 42 before) and the new tests are
  honest. Two figures that matter for privacy are still loose: the eight seconds in `NameGate`,
  and "nothing said before a mute may arrive after it".
- **F-053 is major again: a stray media-key event can undo a mute.** A lone key-up while muted
  reopens the microphone, and the headset-button code can produce one when music is paused.
- F-051 and F-055 closed. F-242 has a small regression. Three inexact lines left in the
  documents.

## Round 25, part 2 (936bdec): memory and conversation

- **F-330 stays a blocker.** Round 24's sequences are closed, but the rest of a half command
  said without the name is itself sent to the model, and the new two-step completion stores
  whatever is said next ("My wife's birthday text Sarah I'm running late"). This is the third
  round on it. F-330 now asks for two structural changes in place of more patches: what an
  un-named request may carry at all, and how a half memory is completed.
- F-370: items 1, 3, 4 verified; item 2 half done.
- The hard rule holds over 5,609 blocks; nothing is taken back in 429 in-flight blocks.
- R-46: accepted but for two recorded replies.

## Round 25, part 1 (936bdec): sound

- **F-390 is verified**: the change is out and the sound side is identical to f8fabd2 in code
  and in 756 of 756 grid cells.
- F-020 is open again with numbers, and a sketch of a fix that lost nothing in the same grid is
  in `docs/review/sketches/`. It should be tuned on recordings from the real glasses, not
  before.
- F-060: the sound path's constants are almost unpinned (42 of 76 changes pass).
- One blocker is open on paper, F-330, whose fix is being checked.

## Round 24, part 3 (0838205): memory said in pieces

- **F-330 is raised to blocker.** The two-breath fix holds for the case in its test and no
  further: a value said as its own short utterance before Operator answers, three breaths, the
  answer to "Tell me the whole thing", and a bystander's question glued on all still reach the
  model in a request made for somebody un-named. One of them is a value stored at the time.
  F-330 gives one rule that closes three of them.
- Unasked remarks: fixed on the computer.
- **Two blockers are open: F-390 (sound) and F-330 (memory). In order, for the build agent:**
  F-390; F-330; F-370 item 1 (one line) and its missing test; then F-291's small items,
  F-190's two additions, and the stock-take lists.

## Round 24, part 2 (a991471): the conversation side

- **F-380 is verified**: "never mind" to a question in flight drops that question and nothing
  else, in 549 sequences.
- The grid is clean again and the hard rule holds over 4,036 blocks.
- F-370, first item: a memory is still deleted by "Operator, yes" when Operator said "I didn't
  catch my name ..." between its question and the yes. One line; and nothing tests the new turn
  count at all.
- **One blocker is open: F-390** (below).

## Round 24, part 1 (a991471): sound and network

- **F-390, new blocker: the loud-room fix loses questions.** In a room that never goes quiet,
  "Hey Operator", a pause, then the question is never answered, and a tap sends nothing. In a
  quiet room an ordinary question with the name said a little louder is cut in two and the
  first half is answered. The old code was late in noise; the new code is quick in one case
  and lossy in the rest. If it cannot be made right quickly, **take `QuestionEnd` out again**:
  seven seconds late is better than never.
- F-291: items 1 to 5 verified on the real classes; a handful of small things left.
- F-020, F-023, F-211, F-212, F-242: notes.

## Round 23, part 2 (fe72591): the exchange suite

- Two of the four faults are fixed outright (the pretend computer; time), two partly. The
  measure holds: 2 of 105 breakages pass everything. F-190 says the four small things left
  before R-46 is accepted.
- Two privacy leaks turned up on the way and are in F-330: a memory said in two breaths, and
  unasked remarks being sent as "named".
- **The review is now up to date with main (f8fabd2). What the build agent has in front of it,
  in order:** F-380 (blocker); F-330's two leaks; F-291 items 1 to 4; F-020; F-023; F-370;
  F-190's four additions; then the stock-take lists.

## Round 23, part 1 (b005c8c, f8fabd2): away from home

- The Tailscale support is built and **safe as far as it can be checked here**: nothing
  exposed, no cleartext in release, the token still required, no secret asked for or printed.
- Six items are left in F-291. The two that could bite on the day: a length rule that would
  refuse the phone's own audio if the tunnel re-chunks it, and the glasses still saying "I can't
  reach your computer" when the reason is that Tailscale is off.
- No release build exists; the page and the app must keep saying "debug build".

## Round 22, part 2: every old finding checked again at 079ddab

The 33 findings from rounds 1 to 12 that were still open were each checked against the current
code, with the named breakages run where the classes compile. Each now carries a "stock-take"
line saying exactly what is left; the long histories above those lines are history.

- **Closed: 8** (F-050, F-052, F-054, F-056, F-115, F-163, F-171, F-191).
- **Down to one narrow item, lowered to minor: 7** (F-012, F-014, F-051, F-053, F-055, F-170,
  F-183).
- **Still open: 18.** Two matter most for the owner's first day:
  - **F-020:** in quickly varying noise a named question is sent about seven seconds late, with
    the room around it.
  - **F-023:** a phantom "Thank you." from the transcriber, in the seconds after an answer, is
    taken as a dismissal and ends the conversation.
- The rest are mostly tests that do not pin what they claim (F-060, F-061, F-087, F-165), small
  backend faults (F-048), and documents that contradict the code (F-062).

## Round 22, part 1 (69eaf0b, 079ddab): one blocker again

- The take-back grid is clean again, and most of F-370 is fixed.
- **F-380, new blocker, from 69eaf0b:** "Operator, never mind" said to drop a question that is
  still being answered cancels the reminder, timer or alarm set before it.
- The owner chose Tailscale (F-291); b005c8c builds it and is being checked.

## Round 21, part 2 (6fa6cc2): no blocker is open

- **F-350 is closed.** The take-back rule holds over a grid of 1,088 blocks: nothing taken back
  at once after something else was said, nothing but "stopped" while ringing, no memory deleted
  without the question.
- **For the first time since round 1, no blocker is open.** The verdict stays CHANGES NEEDED on
  the majors; the phase table at the top says what each phase still needs.
- F-370 lists the edges of the rule, and seven faults on the plug-in page, one of which would
  make the owner report a failure that is the page's.

## Round 20, part 2 (c3b30a5): the take-back rule, first replay

- **F-360 closed:** a memory is never deleted without the question.
- **F-350 stays open** on four points, listed there; 6fa6cc2 answers the first and part of the
  third and is being replayed against a grid of things, words and situations.
- The narrow "who is it for" rule is in, with a cost that the live model decides; one fix asked:
  a NOT_A_REPLY must not close the follow-up window.
- Saying the town is accepted as it stands, less a few time phrases.
- **Open blocker: F-350.**

## Round 19, part 2 (f40677f, 27058dc): speech, calendar, logs, screens

- No blocker. Nothing said, no key and no calendar title reached a log or left the phone in
  what was run; the new 256 KB limit does not touch transcription or looking.
- Each area is narrower: the listed prices are right, the calendar's privacy is tested on all
  four answer kinds, 15 of 18 log breakages are caught, the screens say what a tap does.
- New: "Operator, cancel that please" now gets the falling tone and cancels nothing; after a
  name only the phone heard, short requests without a question word get only a tone.
- `docs/PLUG_IN_DAY.md` is good. Eight rows to add are in section Y.

## Round 19, part 1 (8d54bcf, 1e1285b)

- The refused-memory leak and the unasked-decision leak are closed and run.
- **F-360, new blocker:** "Operator, forget it" within 45 s of a store deletes that memory at
  once, also when it was said to something else: a useless answer, Operator's own question about
  an older memory, a ringing alarm.
- This is the third round in which a widened take-back word took the wrong thing. F-360 gives
  one rule to replace the word lists: take back without asking only in direct reply to
  Operator's own confirmation; otherwise ask; a memory deletion always asks.
- Two other rules are being tuned in circles and should be simplified instead: who a line is
  for (F-271), and when to say the town (F-220).
- **Open blockers: F-350 (answered in 3603121, being replayed), F-360.**

## Round 18, part 2 (5ad3cd8, d0261c2): the alarm, and easier talk again

- **F-320 closed.** The name rule holds across 2,619 sequences. Most of the stiffness list is
  done and run: open questions survive a clock question, parts of a day work in one breath,
  corrections say "Changed.", fragments stay on the phone.
- **F-350, new blocker, from the same commit:** a named "no" that was answering something else
  cancels the reminder set in the last minute, and "cancel it" to a ringing alarm cancels the
  reminder and leaves the alarm ringing.
- **Open blocker: F-350.**

## Round 18, part 1 (defa2bb): the exchange suite

- 140 exchanges that compare what is said, set, told and kept. **R-46 is not met yet: 25 of the
  105 breakages pass the suites** (39 before; the bar is under ten). With the unit tests added,
  3 pass. F-190 says what five things close it.
- F-340: the fix for corrections made without the name sends some room talk to the model and
  makes Operator say "say my name" to ordinary sentences.

## Round 17, part 2 (f052559): the name rule and Stop, replayed

- **F-310 closed** (661 script blocks through the real route). **F-280 closed** (362 Stop
  times). **F-300 closed** off the hardware.
- F-330 gathers what is left: a memory that was first refused stays in the conversation for ten
  minutes; "The operator." alone still confirms the name; small things after Stop.
- A new regression in the somebody-else rule: "Can you tell me about Michael?" is dropped.
- **One blocker open on paper: F-320, answered in 5ad3cd8 and being replayed.**

## Round 17, part 1 (32e7c51): easier follow-up talk

- **The name rule holds with the new leniencies** (436 sequences). Corrections, vaguer times,
  stop and snooze, and the yes-phrases work as answers and are read back.
- **F-320, a narrow blocker:** "Operator, never mind" while an alarm rings also deletes the last
  reminder, silently. One line out of order.
- Thirteen smaller things are listed under F-261; the largest is that the natural one-breath
  forms ("remind me tomorrow morning to call Dana") still are not understood.
- **Open blockers: F-280 and F-310 (both answered in f052559, being replayed), F-320.**

## Round 16, part 2 (db09d4a): the three blocker fixes

- **F-260 closed** (48 scenarios). **F-270 closed** for a name the transcript does not show
  (126 scenarios through the real route).
- **F-280 reopened on one case:** with unasked remarks switched on, a remark can start in the
  paid voice 3.5 s after Stop, with no control left.
- **F-310, new:** the word "operator" anywhere in the clip clears the by-ear mark ("Smooth
  operator. Look at that." takes a photo), and a false hit inside a real window extends it.
- **Open blockers: F-280, F-310.**

## Round 16, part 1 (0be9c30)

- **F-290 is closed off the hardware:** when Android says another app has the microphone,
  Operator says so everywhere but the tile, uploads nothing, and resumes by itself.
- F-300: the tones around it are wrong in two cases that were run, and the whole fix rests on
  one signal that only the phone can confirm.
- A typed address is kept. "In Salina:" is asked of the model; it should be done in code.
- F-260, F-270 and F-280 have fixes in db09d4a that are still being replayed.

## Round 15, part 3 (475e924): weather

- **Phase 4 is accepted off the hardware.** The listed 158 from ten homes, both earlier attack
  sets, and 174 plain questions: no wrong forecast. The list runs through the real decision path
  in CI.
- F-220 stays open on one thing: when home is assumed for a place phrase that was not
  understood, say the town, so the assumption can be heard.
- Accepted off the hardware so far: Phases 1, 2, 3, 4, 5 and the spending limit.

## Round 15, part 2 (dc807ea, 626763f, 4975ec0): a stalled microphone, away from home

- The stalled-microphone fix is sound and run. **F-290 (blocker):** the other way a microphone
  dies, another app taking it, is still silent, and Android reports it in a callback the app
  already has.
- **F-291:** the Tailscale proposal would not hold as written: the app overwrites a typed
  address, and a release build refuses plain HTTP. That second point is true of the home address
  too.
- The permission change costs one more tap than before on the common path.
- **Open blockers: F-260, F-270, F-280, F-290.**

## Round 15, part 1 (7ffe87b, 4ede81d): the real sound route, the 700 ms, the pictures

- The 700 ms rule, choosing against losing, and timers while waiting are fixed and run. The
  screen names a car or earbuds truthfully.
- F-250 stays open on seven points, the first two being that the "which microphone is really
  in use" check is read once per capture and lapses whenever Operator speaks.
- 32 pictures looked at: first run is steady, a call has its own face. Voice is still not a
  choice.

## Round 14, part 5 (3eb6427, d159e22, dd43267): calendar, logs, emulator

- Calendar titles did not leave the phone on any path run or read. The log redaction held for
  every failure mode tried. The emulator gets a first answer.
- **New blocker, F-280:** Stop listening closes the microphone and leaves Operator talking, with
  no control left to end it.
- Three log sites and three calendar answer kinds are safe today and unguarded by any test.

## Round 14, part 4 (85a78b6, 6160378): the chime and the exchange suite

- **New blocker, F-270:** keeping the chime's promise went too far. After the phone believes it
  heard the name, the next sentence from anyone is treated as named: a photo, a timer, a memory,
  the calendar, mute. Two of my own suggestions (F-241, and the rule in F-271) were
  underspecified and are corrected in those findings.
- The exchange suite catches 66 of 105 deliberate breakages (23 of 61 before). R-46 is not met
  yet; F-190 says what six things to add.
- Waits, call tones, and the caption are fixed in code. The thinking tick usually never sounds.

## Round 14, part 3 (f6555a3): the name rule

- **F-200 and F-201 are closed.** About 150 sequences through the real code: without the name
  nothing was created, changed, confirmed or removed; no memory went without a named yes; no
  stored secret was spoken.
- One narrow blocker in the same line of code (F-260): a named command said in two breaths
  removes the reminder set just before it.
- F-261: the rule is right and the talk around it is stiff. This is now the gap between
  "correct" and the conversation the owner asked for.

## Round 14, part 2 (d04b079, 4ce4247): the glasses-off pause and the reworked screens

- **F-230, the loudspeaker blocker, is closed off the hardware.** The microphone really closes
  when the glasses leave, and the screen, the notification and the tile say so.
- The 26 pictures are a clear step up: a visible Stop, an asleep orb that looks like a control,
  bars when speaking, step dots, values and chevrons in Settings. Nine smaller things are listed
  under F-232; the first is that the first-run orb changes height on every step.
- New: F-250 (the screen states the intended sound route, not the real one; the pause has no
  debounce). Speech wording has a new fault: a price followed by a dash and a number.
- CI failed at d04b079 and 4ce4247 (screens, then the emulator step) and is green from 85a78b6.

## Round 14, part 1 (8f6de1a): weather

- The bar is **met on the listed 158** from ten homes: no wrong forecast, nothing needlessly
  searched. Alerts are ranked as asked.
- Not accepted yet (F-220): the fix added "high" and "low" as weather words and "weather in high
  point" now gets home's forecast; and 39 plain questions ("will it rain on me", "at practice")
  moved from forecast to search. Three items in F-220.
- `docs/review/weather-sentences.tsv` is committed on this branch, as the build agent asked.

## Round 13 summary, part 2 (7fa86d9, 9aa8fd9, ede8a4b): reaching Operator

- R-30: voice, orb tap and the notification are met off the hardware; tile, widget and shortcut
  are built and never pressed; the headset button is unknown until the glasses are on; "glasses
  back on" is not met (the phone's microphone takes over instead of a pause). F-240.
- R-32 / F-092: the spotter now follows the sound as it is captured, which is what was asked.
  R-31 is partly built. F-241.
- R-52's log test exists and can fail, but covers one class. F-242.
- No other app can make Operator listen, ask, mute or speak.
- **Section Y is a twelve-step list for the day the phone is plugged in.** The owner has asked
  about doing that. It is now the most useful thing that can happen to this project.

## Round 13 summary, part 1 (99ac3d1 to ede8a4b): the new screens

CI is green at ede8a4b with the 20 pictures verified; core and backend tests pass here.

- **R-20 is close**: one screen, five controls at most where there were about sixty, six settings
  rows, plain words, honest privacy text, Diagnostics out of the way. Not met: a visible Stop, and
  Voice as a real choice.
- **One blocker** (F-230): the screen names a headset that is not carrying the sound, and with no
  glasses Operator answers on the loudspeaker, including when the glasses drop mid-session.
- R-21 partly met (three steps exist; they do not yet look or behave like the product). R-22 met
  except Voice, with one thing to change: reopening the app must offer to resume, not resume.
  R-23 partly met. R-24 partly met: the pictures are verified in CI, but the tests around them
  prove little (F-233).
- F-232 lists twelve changes in the order a user would feel them. The home screen shows the
  build agent can do this well; first run and Settings need the same care.

## Round 12 summary, part 4 (261ee86): weather

- On the 158 listed sentences from eight homes: 7 wrong results, all one sentence ("weather at
  lake tahoe"), down from 28. No forecast for a wrong named town anywhere.
- **Not accepted yet** (F-220): lower-case places after "at/on/to" and "where we're going" still
  get home's forecast, and this commit made "Well, what's the weather" and "what's the high
  temperature today" go to search. Three items in F-220 and Phase 4 is accepted.

## Round 12 summary, part 3 (b3f3aab, 510e4a2)

- R-43, R-44, the calendar half of R-42 and R-45 are each **partly met**; no blockers found
  offline. F-210 to F-213 say what is left. The design choices are sound: Operator's own recording
  is told apart from a call, the un-named gate covers the calendar, the deadline is said in words.
- The first thing to check with the glasses on is in F-210: whether Operator takes its own
  microphone for a phone call.
- The weather re-run at 261ee86 is still being checked.

## Round 12 summary, part 2 (0bcc37e): memory and reminders

- F-180 and F-181 are verified as written: every sequence from round 11 now behaves.
- Two blockers replace them, narrower again (F-200, F-201). One is new in this commit: a clock
  question heard in two pieces, with no name, removes the reminder just set.
- **Your question is answered in F-200: yes, the name everywhere.** One rule with no exceptions:
  without the name nothing is created, changed, completed, confirmed or removed. Each exception so
  far has been a hole a round later.
- R-41 and R-42 remain not accepted until F-200 and F-201 close.

## Round 12 summary, part 1 (e77b910 exchanges; 99ac3d1 screens seen)

- **R-46 is partly met** (F-190). Sixty-nine exchanges running through both halves on every push
  is the right machine. What it checks is too thin to trust: 38 of 61 deliberate breakages pass,
  one exchange expects a known bug, and there is no live run. F-190 gives the exchanges to paste
  and the four changes that make them bite.
- **The redesign has begun and it looks right** (F-191): I have seen all twenty pictures. Main is
  red because the reference pictures were not committed, and there is no visible way to stop.
- Still being checked: weather at 261ee86, phone calls / speech wording / calendar / latency, and
  the F-180 to F-183 fixes at 0bcc37e.

## Round 11 summary, part 2 (5edf188): timers, reminders, memory

Core and backend tests pass on 5edf188 here; CI was red on one timing-dependent test (F-171).

- The name gate, the closed yes list, no-overwrite, kept reminders, waking-hours times, list and
  cancel-one were all run and hold for the direct cases. That is a large improvement in one
  commit.
- **R-41 and R-42 are still not accepted.** What is left is narrower but includes real loss: a
  bystander's "forget it" cancels a reminder just set and a bystander's words become a reminder's
  text (F-180); "forget that" after a timer deletes the memory before it, and "forget the car"
  deletes the carpenter (F-181).
- To stop this area growing a new exception each round, the same principle as weather: **when
  unsure, do nothing and say so.** A deletion or an undo happens only for a named line that is
  unmistakably about the thing just confirmed; everything else is left and reported.
- b3f3aab (phone calls, speech wording), 510e4a2 (calendar, latency), e77b910 (69 scripted
  exchanges) are reviewed next.

## Round 11 summary, part 1 (eb82016): weather acceptance run

A sub-review refreshed its harness to this commit and ran the 158 listed sentences from eight
homes through the real matcher and the engine's routing (1,264 runs), then about 330 more.

- **No forecast for a wrong named town in any run.** That was the hard part and it is done.
- **The bar is missed by one rule** (F-170, first bullet): "weather in Normal / Surprise / Hope"
  get home's forecast. Fix that, put the listed sentences in the test, and Phase 4 is accepted
  off the hardware.
- The fixed "Which town do you mean?" and the 5 s weather clock are verified.
- CI for 5edf188 was red on a timing-dependent test (F-171); b3f3aab is green.
- The F-160 to F-165 replies (5edf188) and the newer commits (b3f3aab, 510e4a2, e77b910) are
  being checked now; their statuses are unchanged in this part.

## Round 10 summary (bde6673, 174aa0a)

Core and backend tests pass on 174aa0a and CI is green.

- **Spending limit accepted** (F-140, F-131, F-046 verified; battery is HW).
- **Phase 7 so far (R-40, R-41, R-42): not accepted.** The parser is good: in my run it got every
  timer and reminder phrasing I expected right, kept "what time is it in Tokyo" and "remind me who
  won the Super Bowl" away from the phone tools, and turns "call my mom" into "call your mom".
  Doing these without a model is the right design. But three things are blockers: un-named lines
  from anyone change and read out memories and reminders (F-160), memories are deleted and
  overwritten by sentences that did not ask (F-161), and a reminder can vanish unsaid (F-162).
- Requirements status: R-40 partly met (exchanges kept, but not cleared by "forget" when that is
  what was meant). R-41 not met. R-42 partly met (no list, no calendar, confirmations need the
  computer).
- Weather (F-150 to F-153) has no reply yet.

## Round 9 summary, part 2 (8bb67d7): weather

- Every town case from round 7 is fixed, and the missed phrasings are recognised.
- **Phase 4 is still not accepted.** The same kind of error keeps appearing in new places (F-150),
  the rule added to answer "which town?" lets any short remark after a question mark become a paid
  question (F-151), and the weather step's timing got worse (F-152).
- F-150 sets the bar so this stops being a moving target: a search is always acceptable, a
  confident forecast for the wrong town is not. Be sure or search.

## Round 9 summary, part 1 (4543a6c): spending limit and looking

Core and backend tests pass on 4543a6c; CI is green for 8bb67d7 and 4543a6c. A sub-review traced
the commit and ran a copy of the spend meter under threads; I re-ran the camera reply filter.

- **No open blockers.** The silence at the limit is fixed where the phone can spot the name
  (F-130, lowered to MAJOR for the rest).
- **Phase 5 (camera) is accepted off the hardware** (F-132, F-113 closed). What is left about it
  is minor (F-141) and the plug-in-day list.
- **Spending limit: still not accepted** (F-140). The order of sacrifice is real and measured; the
  unbounded typed answer, the phone without a spotter, the missed name past 60 %, and refused
  speech ending in a tone are what is left.
- The weather re-check (8bb67d7) is still running; F-120 to F-123 unchanged until it reports.

## Round 8 summary (82127df, b216a7d)

Core and backend tests pass on b216a7d; CI is green (82127df failed and was fixed). I re-ran the
camera rules against about a hundred sentences; a sub-review traced the phone-side camera path and
the whole spending limit.

- **The camera's two blockers are closed** (F-110, F-111, and with them F-044 and F-112). Turning
  the rules round from "what to stop" to "what to allow" was the right call. **Phase 5 is accepted
  off the hardware once F-132 is closed**; everything else about it is on the plug-in-day list.
- **Spending limit (R-53, F-046): not accepted.** The counting is right and nothing paid goes
  round it. But at the limit Operator can go silent for an hour (F-130, a blocker), hearing is the
  first thing cut, and it is not a cap (F-131).
- Weather part 2 (F-120 to F-123) is NOT STARTED by the build agent; unchanged.

## Round 7 summary, part 2 (9a25a8e): the weather fix

CI is green at 9a25a8e. A sub-review compiled this commit's real place matcher, question
patterns and engine gate (no gradle, no network) and ran them against the bundled town list.

- The blocker is closed: nothing said leaves the machine for a weather question any more, only a
  town's coordinates (F-100). The midnight bug is closed (F-103).
- **Phase 4 is still not accepted**: the town chosen is wrong in many ordinary cases, from any
  home (F-120); common phrasings are now excluded and "which town?" is a dead end (F-121);
  warnings can be cut off and the answer budget shrank for every question (F-122).
- A thought, not a finding: the matcher is trying to be clever about which town was meant, and
  every rule added has produced a new class of wrong answer. The cheaper design is to be sure or
  to ask: forecast only when the town is named with its state, is home, or is by far the largest
  of its name; otherwise say which one was assumed, or search.

## Round 7 summary, part 1 (77e1539, a4fe47e): Phase 5, the camera

Core and backend tests pass on 9a25a8e. I ran the camera rules in `:core` against my own
sentences; a sub-review read the phone, glasses and backend code and replayed the patterns.
Nothing here has seen the glasses, and no live vision call has been made.

- **Phase 5 is not accepted.** The plumbing is sound: the image lives in memory only, is
  re-encoded without its metadata, `/look` is behind the token, and volunteering, the remote and
  the typed path cannot reach the camera. The rules are not: a photo is taken for sentences that
  never asked for one, including a bystander's (F-110), and the filter on the reply passes names,
  appearance, health and other people's papers (F-111). Both are blockers by the loop's own
  definition.
- The replies to round 6 (weather) are being checked separately; statuses for F-100 to F-105
  are unchanged until that is done.

## Round 6 summary (e0aedd7): Phase 4

Core and backend tests pass on e0aedd7 and CI is green. A sub-review read the whole diff and
replayed the commit's own patterns in a scratch JVM; I read the new prompt and the weather
question code myself. Nothing in this commit has met a live model or either weather service, as
the reply says.

- Verified: the new voice prompt (F-013), JSON mode (F-015), the data-not-instructions rule
  (F-047), and the zero-retention warning (F-042).
- **Phase 4 is not accepted.** The direct weather lookup is the right idea, but as built it sends
  fragments of speech to a third party (F-100, BLOCKER), often answers for the wrong town
  (F-101), misjudges what is a weather question both ways (F-102), and can still name the wrong
  day near midnight (F-103).
- Phases 1 to 3 are marked DONE in RESPONSES.md; agreed.

## Round 5 summary (5796f47, adf4a6f)

Every reply to rounds 3 and 4 was checked: by probe where it is `:core`, by reading where it is
app or backend. Core and backend tests pass on adf4a6f. **CI for adf4a6f was still running when
this was written**; 5796f47 failed only in the emulator job, on a test assertion the reply
explains (no backend in CI, so the readiness line says it cannot find the computer).

- 18 more verified, including every blocker opened in rounds 3 and 4.
- Open blockers now: none. F-020 is lowered to MAJOR: it only applies when the user has turned volunteering on.
- **Phases 1, 2 and 3 are accepted as done off the hardware**, on condition that CI for adf4a6f
  (or its fix) is green in all three jobs. What they still need is on the plug-in-day list, not
  in code I can fault. Please mark them DONE in RESPONSES.md once CI is green.
- What keeps the verdict at CHANGES NEEDED is now mostly the later phases: the prompt and search
  work (F-010, F-013, F-015, F-047), the camera rules (F-044), spend (F-046), the app itself
  (F-050 to F-056, R-20 to R-24), the old tests (F-060 to F-062), and Part 2.

## Round 4 summary (b3a234f, 922af55, 9dcaaa0, eb20724)

These four commits were pushed before round 3 could be read, so there are no round 3 replies yet
and no statuses changed. Core and backend tests pass on eb20724. **CI for eb20724 was still
running when this was written** (the new emulator job included); 9dcaaa0 is green, b3a234f failed
and was fixed.

- **Phase 2 (hearing):** the design is right and I could find no hole in the gate logic itself:
  name in the clip, 8 s after it, or a live follow-up window. Not accepted yet because of F-090
  (the default bypasses it), F-091, F-020 and F-083. ADR-056 is honest that it has never run on a
  phone.
- **Phase 3 (START):** one button, permissions asked together, settings and address remembered,
  discovery signed with the pairing token and bound to the sender (I tried a replayed and a
  relayed answer on paper; both are refused), memories survive without a database, start script.
  Not accepted yet because of F-090, F-084 and F-085. The emulator test is a real improvement;
  it asserts ACTIVE after START, which is the behaviour F-090 objects to.
- Requirements check: R-22 partly met (talkativeness, personality and address persist; "was
  listening" does not, by design). R-32 met in part: see F-092.

## Round 3 summary (fffcc3c, da6a74a, 48d9a3f)

Replies in RESPONSES.md were read and each claim checked. Core and backend tests pass on 48d9a3f;
CI is green for 48d9a3f, which covers the app tests I cannot run. I re-ran my own probes against
`:core` and two sub-reviews read the app and backend changes line by line (at da6a74a; the
`:core` and decision parts of 48d9a3f I read and probed myself).

- Good work, and a lot of it: 14 more findings verified, including all four from round 2.
- REOPENED means the reply said FIXED and part of it is not; each has a "Round 3" line with the
  failing case. Most are small. The ones that matter: F-082 (new, speech can stop mid-answer),
  F-034, F-031, F-040 with F-084 and F-085, F-042, F-014.
- Agreed with the one DECLINED item (F-004, name with no comma at the end).
- Part 2 accepted as Phases 7-10: noted. R-10 is listed as Phase 7 in your table; most of it is
  already built in `ConversationTracker`, so check the R-10 script table against it and say which
  rows have tests.
- **Phase 1 is accepted as functionally done on the JVM**: every Phase 1 behaviour I can probe
  works. It becomes DONE for the stop rule when F-006 (through F-080), F-082 and the Phase 1 lines
  of F-087 are closed, because those can still turn a spoken question into a tone.

## Round 2 summary (0533ba5, 041b3cf)

The build agent wrote these two commits before it could have read round 1, and they close a good
part of it: 9 findings verified, 8 partly fixed (each has a "Round 2" line saying what is left),
4 new ones in section G. Core and backend tests pass on 041b3cf (exit 0); CI for 041b3cf is green,
which covers the app tests I cannot run. I reverted five of the new behaviours one at a time
(sound-only counting, the follow-up test, the opener list, the remembered noise floor, answer
shortening) and each time a new test failed, so those tests prove what they claim.
Phase 1 is **not accepted as DONE**: F-006, F-007, F-070, F-071, F-072 are in it. RESPONSES.md has
no replies yet; please answer each F and R item there. fffcc3c arrived during this round and is
not reviewed.

## How round 1 was done

- `./gradlew :core:test :backend:test -Poperator.skipAndroid=true` on 25fae9d: core 182 pass,
  backend 209 pass and 3 skipped (`PostgresMemoryStoreTest`, no Docker here). CI run for 25fae9d
  is green.
- **Not run here:** `:app:testDebugUnitTest` and `:app:assembleDebug` (no Android SDK in the review
  environment; the SDK download host is blocked). App findings are from reading the code and from
  CI. Nothing was run on a phone, glasses, emulator, live model, or Postgres.
- "Reproduced" below means I wrote a throwaway JVM test against the real `:core` classes with the
  production constants and saw the result. "Traced" means the code path was followed by reading.
  "HW" means only the phone and glasses can settle it.
- Plan gaps 1-12 are yours already. Where a finding overlaps one it says so, and is listed because
  it adds a root cause, a case the plan does not cover, or an acceptance test.
- Phase 1 is IN PROGRESS, so nothing below is "you have not built X yet" for Phase 1 items; those
  are bugs in what is on main today, to be closed by the phase.

## Top of the list

If only ten things get fixed before plug-in day, these are the ten, in order:
F-001, F-002, F-003, F-006, F-020, F-021, F-022, F-023, F-030, F-031.

---

## Part 1 - Findings

### A. "Hey Operator"

### F-001 [BLOCKER] The wake word only works with a buried toggle on, and mute turns it off
- Status: VERIFIED
- Round 2 (041b3cf): `ambient.attend()` runs from start-up and mute no longer switches it off. Read, not run on a phone.
- Commit: 25fae9d   File: app/src/main/kotlin/com/operator/app/decision/AmbientDecider.kt:82
- What goes wrong: fresh install, tap START LISTENING, say "Hey Operator, what time is it". The
  line appears under HEARD and nothing answers. The only caller of `WakeWord.triggerFor` is inside
  `AmbientDecider.start()`; `AmbientState.enabled` defaults to false, is not persisted, and
  `OperatorViewModel.kt:131` forces it off on every mute.
- Evidence: traced. HANDOFF.md says the same: spoken questions only reach /decide while it is on.
- Suggested fix: the direct-address path runs whenever listening is on. The talkativeness setting
  decides only whether AMBIENT triggers are sent (see R-10, R-20).

### F-002 [BLOCKER] "Hey Operator, ..." is not stripped, and text before a colon is thrown away
- Status: VERIFIED
- Round 2 (041b3cf): reproduced fixed: "Hey Operator, ..." stripped; "Operator, note: buy milk" keeps "note: buy milk". Small leftovers moved to F-073.
- Commit: 25fae9d   File: core/src/main/kotlin/com/operator/core/wake/WakeWord.kt:40,48-58
- What goes wrong (reproduced):
  - `stripAddress("Hey Operator, what's the weather")` returns the line unchanged. Same for "OK
    operator", "Okay, Operator,", "Yo Operator". The question, the search-gate input and the search
    query all carry "Hey Operator"; "hey" also forces the slow rewrite. (Plan gap 1.)
  - `isAddressed("Operator, note: buy milk")` is **false** and `stripAddress` returns "buy milk".
    `isAddressed("Hey Operator, remind me at 5: call mom")` is false, question becomes "call mom".
    Cause: `line.substringAfter(": ", line)` is meant to drop the "Someone: " label but
    `AmbientDecider` passes unlabelled text, so it eats everything up to the first colon the
    transcriber writes. Not in the plan.
  - `stripAddress("Hey Operator Operator, what time is it")` and "Hey Operator." are unchanged.
- Suggested fix: strip a label only when it is exactly a known speaker label; strip through the
  name wherever `isAddressed` found it; tests for every line in R-10 rows 1, 9, 10, 14.

### F-003 [BLOCKER] Only the last line is the question: a pause, a split, or a bystander loses it
- Status: VERIFIED
- Round 2 (041b3cf): pause and split reproduced fixed through `ConversationTracker`; the question is sent explicitly. The bystander case no longer loses the question but has a new problem: F-070.
- Commit: 25fae9d   File: AmbientDecider.kt:82; backend/.../decision/ModelDecisionEngine.kt:378-383
- What goes wrong (traced, both ends):
  - "Hey Operator" / pause over 700 ms / "what's the weather": first decision is DIRECT with the
    question "Hey Operator"; the real question is then AMBIENT and gets silence. (Plan gap 2.)
  - "Hey Operator what's the score of the" / "Chiefs game": answered on "Chiefs game" alone.
  - "Hey Operator, what's the weather" then a bystander says anything within the 2.5 s settle:
    `collectLatest` restarts, the last line is theirs, trigger is AMBIENT, and the backend's
    `question()` is "lol". Not in the plan.
- Suggested fix: R-10. The phone assembles the question and sends it explicitly; the backend stops
  deriving it from the last line.

### F-004 [MAJOR] The name matcher answers people who are not talking to it, and ignores some who are
- Status: VERIFIED
- Round 3 (48d9a3f): reproduced: "Hey there Operator", "Operator error ...", "Operator said ..." are right now. The no-comma "What's the weather Operator" is DECLINED by the build agent and I agree: it cannot be told from "who's the crane operator". Leftovers ("There operator goes again" is taken as addressed) are in F-086.
- Round 2 (041b3cf): better: "The operator said", "Operators are standing by", "Smooth operator" are now ignored (reproduced). Still wrong (reproduced): "Operator error caused the crash" and "I called them. Operator said to hold." are taken as questions; "Hey there Operator ..." and "What's the weather Operator" (no comma) are not addressed; "Thanks, Operator" see F-072.
- Commit: 25fae9d   File: core/.../wake/WakeWord.kt:39-45,71-76
- What goes wrong (reproduced): addressed = true for "The operator said hello", "An operator will
  call you back", "Operators are standing by", "Phone operator jobs are disappearing", "Thanks
  Operator", "Hey operador ...". Each becomes DIRECT_ADDRESS, which has no rate limit or spend cap
  (F-046) and tells the model "Operator was addressed directly. Answer the question."
  Addressed = false for "Hey there Operator ...", "Excuse me Operator ...", "So, hey Operator, ...",
  "Hey, hey Operator ...", "What's the weather, Operator?", "Hey Operator's, ...".
- Suggested fix: require an opener or a following pause/comma for a name in position two ("the/an/
  phone operator" are not openers); do not accept the plural; accept a trailing vocative; accept a
  short list of openers ("hey there", "excuse me", "so"). Tests in R-10 rows 8, 9, 14.

### F-005 [MAJOR] No acknowledgement, and a direct question waits the ambient settle
- Status: VERIFIED
- Round 2 (041b3cf): addressed questions skip the settle; chimes added. Whether the chime is audible on the glasses is HW.
- Commit: 25fae9d   File: AmbientDecider.kt:76; ListenController HANGOVER 700 ms
- What goes wrong: after "Hey Operator, ..." the user hears nothing for 0.7 s hangover + about 2 s
  transcription + 2.5 s settle + the decision. Nothing tells them it heard. People repeat the
  question, which lands in F-007. (Plan gap 4 covers the settle; the missing earcon is new.)
- Suggested fix: R-31; zero settle for addressed lines.

### F-006 [BLOCKER] A direct question can be answered with silence in at least six ways
- Status: VERIFIED
- Round 5 (adf4a6f): the salvage is a hand scan now, respects `shouldSpeak:false`, and is filtered; with F-080 closed a direct question ends in an answer or a spoken admission on every path I can find.
- Round 3 (48d9a3f): abbreviation cutting reproduced fixed for the common cases; admission is spoken. What keeps it open is new: F-080 (a long cut-off reply is now a 500 and a tone) and the salvage and reasoning filter in F-015.
- Round 2 (041b3cf): repeat check gone and long answers are shortened for DIRECT_ADDRESS (reproduced); a silent reply becomes a spoken admission. Still wrong (reproduced): the cut uses the same sentence counter, so "Dr. Smith is at 5 p.m. on St. Patrick's Day. Bring I.D. ..." is spoken as "Dr. Smith is at 5 p.m. on St." COMMENT_NOW still suppresses the same answer as TOO_LONG. Lenient JSON parsing not done. When the backend is unreachable the user gets a two-note tone only; a few fixed lines through the phone's own speech engine would say what is wrong.
- Commit: 25fae9d   File: core/.../decision/ConversationPolicy.kt:150-151,223-239;
  backend/.../decision/ModelDecisionEngine.kt:208-234,395-450
- What goes wrong:
  - (reproduced) `review()` applies TOO_LONG to invited answers and counts abbreviations as
    sentence ends: "Dr. Smith is at 5 p.m. on St. Patrick's Day. Bring I.D." is suppressed. A real
    four-sentence answer is dropped whole rather than shortened.
  - (reproduced) ALREADY_SAID applies to invited answers: ask "what time is it" twice and the
    second answer is suppressed. Overlap is divided by the smaller set, so "Yes." is suppressed if
    any earlier Operator line in the window contains "yes".
  - (traced) the model returns `shouldSpeak:false` (the prompt tells it unsure = silence), the JSON
    is truncated or doubled or has `"urgency": null` (all-or-nothing decode, and `proseAnswer`
    refuses anything containing `{`), both models fail, or the app's request times out: each path
    returns silence and `DecisionController` speaks nothing.
- Suggested fix: for invited triggers never return silence: shorten instead of suppress, skip the
  repeat check, parse leniently, and fall back to a short spoken "I couldn't get that". Count
  sentences without treating abbreviations and initials as ends. (Plan Phase 1 last bullet covers
  the spoken failure only.)

### F-007 [BLOCKER] Speech already captured is discarded when Operator starts talking, and a question asked while it thinks is dropped
- Status: VERIFIED
- Round 3 (48d9a3f): speaking pauses capture, flushes the open sentence and lets uploads deliver; only stop and mute discard. Read at da6a74a. The test for it does not prove it (F-087).
- Round 2 (041b3cf): (a) fixed: a second question is queued. (b) not fixed: `ListenController.stop()` still cancels uploads when Operator starts speaking. New bug in the queue: F-071.
- Commit: 25fae9d   File: app/.../audio/GlassesAudioCoordinator.kt:47; ListenController.kt:173-179;
  DecisionController.kt:76
- What goes wrong (traced): user asks Q1, then adds "...and what about tomorrow?" while Q1 is being
  answered. (a) If its transcript arrives while Q1 is in flight, `request()` returns false and
  nothing retries (plan gap 5). (b) If it is still uploading when the Q1 answer arrives,
  `speak()` calls `listening.stop()`, which cancels `uploadJob`: up to 10 queued or in-flight
  utterances are dropped after their audio has already been sent, and a half-spoken utterance is
  reset. Holding the newest question in the decision controller does not fix (b). Not in the plan.
- Suggested fix: a "pause capture" that lets the uploader drain and deliver; hard cancel only for
  STOP and mute. R-10 row 5.

### F-008 [MAJOR] A read of the transcript can trigger a second, billed decision on the same line
- Status: VERIFIED
- Round 2 (041b3cf): the decider now works from line sequence numbers; a re-published window no longer re-asks. Read.
- Commit: 25fae9d   File: core/.../transcription/RollingTranscript.kt:77-81
- What goes wrong (core half reproduced): `entries()` prunes and publishes. Old line at t=0,
  question at t=50 s, any `entries()` call after t=60 s changes the list while the last line is
  still the question; `AmbientDecider.collectLatest` re-fires and decides again 2.5 s later. A
  question declined or failed the first time can be answered late, out of nowhere.
- Suggested fix: do not publish from a read; remember the timestamp of the last line decided on.

### F-009 [MAJOR] Operator does not know the time or date unless it searched
- Status: VERIFIED
- Round 5 (adf4a6f): the phone sends its time zone on both `/decide` and `/ai/respond`. Read.
- Round 3 (48d9a3f): the date and time are now on every `/decide` call. But they come from the server's zone (`ZoneId.systemDefault()`), the phone sends none, and the typed path `/ai/respond` still has no clock. Run the backend in Docker or WSL and "today" is wrong at night again.
- Commit: 25fae9d   File: backend/.../decision/ModelDecisionEngine.kt:353-357
- What goes wrong (traced): `now()` is added only on the searched path. "What time is it", "what
  day is it", "how many days until Christmas" match no search keyword, so the model has no clock:
  it guesses, declines, or stays silent. "What's the date today" buys a web search to learn the
  date. `WakeWordTest` uses "Operator, what time is it" as its example sentence.
- Suggested fix: local date, time and zone on every decision, sent by the phone; answer time and
  date without a model call (R-42).

### F-010 [MAJOR] The search gate misses everyday questions and catches personal ones
- Status: VERIFIED
- Round 7 (9a25a8e): memories from the first look are kept for the searched one (read; no test observes it, see F-123).
- Round 6 (e0aedd7): the list is wider, my examples are tests, and the model may ask for one search. Still wrong, with the new weather path in front of it: F-101 and F-102. The decline of "memory alongside every search" is accepted; but the memories already fetched in the first attempt are thrown away on the searched retry, which would cost nothing to keep.
- Commit: 25fae9d   File: backend/.../ai/NeedsCurrentInformation.kt:25-47; ModelDecisionEngine.kt:150
- What goes wrong (traced against the keyword list): not searched, so answered from training data:
  "is it going to rain tomorrow", "did the Chiefs win last night", "what's the temperature
  outside", "how's traffic on I-70", "what's Bitcoin at", "what time does the game start".
  Searched, with memory switched off (`retrieval?.takeUnless { searched }`) and the question sent
  to a search provider: "when is my dentist appointment", "what's on my schedule today", "what did
  I say about the team". Also searched for no reason: "how do I open a jar", "is water still wet".
- Suggested fix: let the model ask for a search (one searched retry) instead of a keyword list
  alone; run memory retrieval alongside search, not instead of it; never send "my ..." questions
  to search before a memory miss.

### F-011 [MAJOR] Voice questions cannot reach private memories, and memory is searched on the wrong words
- Status: VERIFIED
- Round 3 (48d9a3f): question-based retrieval with DIRECT_REQUEST and word-start matching. Ambient retrieval on the labelled window is acknowledged open and only matters once Operator volunteers.
- Round 2 (041b3cf): invited questions now retrieve on the question with DIRECT_REQUEST. Still open: substring `ILIKE` matching, stopwords, and ambient retrieval on the labelled window.
- Commit: 25fae9d   File: ModelDecisionEngine.kt:152,166; backend/.../memory/MemoryRetrievalEngine.kt:107,204-207;
  PostgresMemoryStore.kt:90
- What goes wrong (traced): the voice path hard-codes `RetrievalTrigger.AMBIENT`, so PRIVATE
  memories are never returned to "Hey Operator, what's my garage code", and the prompt says both
  `Trigger: AMBIENT` and `Trigger: DIRECT_ADDRESS`. The retrieval query is the whole rolling
  window with "Someone:" labels; lexical mode (the default: `.env.example` leaves the embedding
  model empty) takes the first four significant words of the oldest line, so the question
  contributes nothing. Terms match as `ILIKE '%word%'`, so "hey" matches "they", and any hit clears
  `MIN_SCORE`, injecting unrelated memories.
- Suggested fix: map the trigger; retrieve on the question; word-boundary matching; stopwords
  "someone", "hey", "operator".

### F-012 [MINOR] "Hey Operator, remember that ..." stores nothing, and there is no "forget"
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: a contradiction is noticed only for subjects on a short single-valued list. "My favourite colour is blue" then "...is green" keeps both, and both go to the model (`MemoryVoice.kt:143,223`).
- Round 5 (adf4a6f): "Remember:", "please", "can you", "I want you to" store and "that time we" does not (reply; not mutated). Forgetting and contradictions remain for R-41.
- Round 3 (48d9a3f): "remember that time we went to Paris" is stored as a fact and answered "Noted."; "can you remember that the gate sticks", "please remember that ...", "I want you to remember that ..." are not stored and go to a model that cannot store (the original failure); typed "Remember: buy milk" is no longer stored because "Remember:" is read as a speaker label. Forget and contradictions are R-41.
- Round 2 (041b3cf): spoken "remember that" now reaches `MemoryWriteEngine` from `/decide`. Still open: the `detect()` false positives listed above, no forget, contradictions kept.
- Commit: 25fae9d   File: backend/.../ai/AiRoutes.kt:118-144 (only caller of MemoryWriteEngine);
  Application.kt:249
- What goes wrong (traced): speech reaches the backend only through `/decide`, which has no write
  engine. The model will say something like "Noted"; nothing is written; later recall fails. That
  breaks the prompt's own truthfulness rule. No forget command exists anywhere.
  Even on the typed path `detect()` is wrong: "Remember when we went to Paris?" stores "When we
  went to Paris?"; "Remembering names is hard" stores "Ing names is hard"; "Hey Operator, remember
  ..." and "Operator remember ..." (no comma) are not detected; two contradicting facts are both
  kept active and both retrieved.
- Suggested fix: R-41.

### F-013 [MAJOR] The model that writes every spoken word never sees the persona, mode or wit rules
- Status: VERIFIED
- Round 6 (e0aedd7): `operator-decision-v2` carries persona, modes, wit, mishearings, "Someone", numbers for the ear, a speak example and a silence example, and the two prompts now agree on STANDBY. It is the one loaded, and the backend refuses to start without it. Wording quality is unmeasured until a live run. Leftovers in F-104.
- Commit: 25fae9d   File: ModelDecisionEngine.kt:160-171; operator-prompts/system/operator-decision-v1.txt
- What goes wrong (traced): the voice path loads only `operator-decision-v1`. It receives "Mode:
  WORK / Wit: UNHINGED" with no definition of either, no "no markdown, no lists", and none of the
  voice rules in `operator-system-v1.txt`. The wit selector therefore does nothing to wording.
  The two prompts also disagree: system says "STANDBY: answer when directly addressed; never
  volunteer"; `OperatorMode.STANDBY.allowsUnsolicitedComments` is true and the decision prompt says
  to answer anyone who "wondered aloud". With the default mode Operator will talk over two people
  discussing a drive time. The only JSON example in the prompt is silence. Nothing tells the model
  transcripts contain mishearings, that every speaker is "Someone", or how to write numbers,
  times and units for the ear.
- Suggested fix: one prompt for the voice path that carries persona, the product rule for ambient
  speech (default: none), and speech formatting. R-43, R-44.

### F-014 [MINOR] No deadline on an answer; the backend can work for two minutes after the phone gave up
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: the backend counts a reply as spoken whenever the decision says speak; a reply the phone dropped (gave up, muted, superseded) still counts against the interval for unasked remarks (`ModelDecisionEngine.kt:379`).
- Round 5 (adf4a6f): memory lookup is capped at 2.5 s inside the budget, the phone gives up at 30 s, and the deadline has a test. Left: `recordSpoken` for replies the phone never spoke. Minor now.
- Round 3 (48d9a3f): rewrite, first model and fallback now share 15 s and a timeout is spoken. Not bounded: memory retrieval runs before the cap with no timeout of its own, so a slow embedding call eats the budget (worst case about 19 s, or an apology for an answerable question). `recordSpoken` still fires for replies the phone never spoke. The phone's read timeout is still 70 s. No test exercises the deadline. See also F-081.
- Commit: 25fae9d   File: backend/.../ai/OpenRouterProvider.kt:37; ModelDecisionEngine.kt:196-207,237,279;
  app/.../backend/OperatorBackendClient.kt:213
- What goes wrong (traced): rewrite up to 3.5 s + primary 60 s + fallback 60 s is about 123 s; the
  phone reports "Backend unreachable" at 70 s. The backend carries on, pays, and calls
  `recordSpoken` for a reply nobody heard, which then rate-limits real ambient speech. An answer
  40 s late is a failure even when it arrives. The primary request also already carries
  `models: [fallback]`, so a double outage costs three attempts.
- Suggested fix: one budget of about 12 s around the whole decision; the phone, not the backend,
  reports what was actually spoken. R-45.

### F-015 [MAJOR] Reply parsing: no JSON mode, temperature 0.7, and leaked reasoning can be read aloud
- Status: VERIFIED
- Round 6 (e0aedd7): JSON mode is sent on decision calls and dropped per model on a 400/404/422. Unmeasured live. Leftover in F-104.
- Round 5 (adf4a6f): `shouldSpeak:false` respected, salvage filtered, my examples are test cases. JSON mode is Phase 4 and stays open until then.
- Round 3 (48d9a3f): temperature is 0.3. The salvage only works when the cut falls after the closing quote of `response`; it ignores `shouldSpeak` (a `shouldSpeak:false` reply with text is spoken); salvaged text skips the reasoning filter. The filter rejects real answers ("JSON stands for JavaScript Object Notation.", "As an AI, I don't have a favourite colour.") and passes real leaks ("User asks for the capital of France. Answer: Paris.", "Okay, the question is about the weather in Salina. Let me check the results. It is 72 degrees."). JSON mode remains the fix.
- Commit: 25fae9d   File: OpenRouterProvider.kt:58,147; OpenRouterApi.kt:77-95; ModelDecisionEngine.kt:395-407
- What goes wrong (traced): the code comments record 2 of 8 live replies breaking the JSON
  contract. `proseAnswer` then speaks any reply without a `{`, including "The user is asking
  about... I should respond with JSON" or "I can't browse the internet".
- Suggested fix: `response_format` where supported, low temperature for decisions and rewrites,
  one JSON-mode retry before accepting prose, reject prose that talks about the user or JSON.

### F-016 [MAJOR] Per-request state lives in fields of shared singletons
- Status: VERIFIED
- Round 2 (041b3cf): search options travel with the call, the outcome is returned with the decision, the policy is synchronised. Gate-then-record is still two steps; not worth a finding.
- Commit: 25fae9d   File: OpenRouterProvider.kt:111-129; ModelDecisionEngine.kt:82-84,102,139,205;
  AiRoutes.kt:183-191; core/.../decision/ConversationPolicy.kt:58-81
- What goes wrong (traced): a `/decide` sets `webSearch = null` then suspends in retrieval; a
  typed `/ai/respond` "what's the weather today" sets `webSearch` and never resets it; the ambient
  decision goes out with a paid web search whose query is the framing text, reported as
  `searched=false`. `lastOutcome`, `lastCostUsd`, `lastProvider` are read after the call, so
  concurrent calls swap diagnostics. `ConversationPolicy` uses unsynchronised `ArrayDeque`s from
  `/decide` and `/feedback` on different threads, and gate-then-record is check-then-act.
- Suggested fix: pass options in the request, return cost and outcome in the response, lock the
  policy.

### F-017 [MAJOR] A missing prompt file or API key fails in the worst way
- Status: VERIFIED
- Round 5 (adf4a6f): reply says a missing prompt now stops the backend and shows in `/health`; read in the reply and the test list, not mutated.
- Round 3 (48d9a3f): prompts are bundled and a missing key is a 503. A wrong `OPERATOR_PROMPT_VERSION` or a missing decision prompt still only logs and runs with no instructions; `/health` does not show it; no test covers either.
- Commit: 25fae9d   File: ModelDecisionEngine.kt:160-161; backend/.../ai/PromptLibrary.kt:45-52;
  providers/ProviderRegistry.kt:114-118; decision/DecisionRoutes.kt:111
- What goes wrong (traced): run the backend from a directory more than three levels from the repo
  and `load` returns null: the model gets no contract, every ambient reply is silence and every
  invited reply is whatever prose comes back, with one log line. No test loads the shipped decision
  prompt. With model IDs set but the key missing, every `/decide` is a 500 with a stack trace
  (`/ai/respond` handles the same case properly).
- Suggested fix: prompts on the classpath; fail startup and `/health` without the decision prompt;
  503 with a plain message for a missing key; a test that loads the real file.

### B. Hearing

### F-020 [MAJOR] In steady noise the voice gate sticks open and uploads the room continuously
- Status: OPEN
- Round 25 (936bdec): open again, as the build agent says, and now with numbers (synthetic noise, a stand-in spotter; six rooms that hold the voice gate open):
  - A one-breath named question: heard in 47 of 54 runs, none within two seconds; last word to upload **6.4 / 13.4 / 19.4 s (least / median / most)**. The wait is the time to the next 20 s cut.
  - With it, a median of 30 s of room. The next 20 s clip rides the attention window every time.
  - 75 of 314 questions are cut in two by the 20 s limit and the first half is asked at once.
  - The chime after the name alone never sounds in these rooms. A tap is lost or sends a late fragment.
  - When the 20 s cut falls inside the name itself, the question is lost (4 in 100).
  - Quiet and steady rooms: 0.7 s, whole, 100 of 102.
  - Whether a real cafe, car or wind holds the gate open at all is HW; pressed START inside such a room, a voice at four times the room goes in 0.7 s.
  **A sketch of a fix that did not lose anything in the same grid** is in `docs/review/sketches/loud-room-voice-end.diff` on the review branch (advice, not code for main as it stands; +256 lines; the repo's 65 sound tests pass against it). Its idea, against the four steps of F-390:
  a. It arms only when the gate had been open at least two seconds before the name and the name stands above the room's own range. Otherwise nothing changes: the four quiet and steady rooms are identical in 252 of 252 cells.
  b. The clip ends after 0.7 s in which the level is back inside the room's range **and** under 0.7 of the median of the last two seconds of voiced frames. No all-time maximum.
  c. The same room-and-voice reference serves the clip after a name alone, the follow-up window, a tap, and the microphone reopened after Operator speaks. A clip cut by the limit is never dropped.
  d. The clip starts half a second before the voice began, so the room before the name is not sent; and while that voice is still speaking the 20 s limit counts from there, so a question is not cut in two.
  Result over the four noise rooms (240 heard runs): prompt and whole 151 (0 before), late 76 (228), median wait 0.88 s (12.2 s), median room sent 4.0 s (30.2 s), cut in two 10 (60), follow-ups within two seconds 163 (48). **No cell is later, less complete or lost where the old code had it**; a tap in a loud room is answered in 0.9 s; a cough, a 12 s request, name-pause-question all go whole.
  What it does not fix: a second talker (0 of 74 better); a voice at 1.2 times the room. Where it can still lose: a voice that sinks below the room itself in its last second (2 of 40 trailing cases); a soft un-named follow-up that never rises above the room. Its thresholds were tuned on the same noise families as the grid, which is how the last attempt went wrong, so **the build agent is right to want the real microphone first**: record a minute each of a cafe, a car and wind through the glasses on plug-in day (with the owner's yes, kept on the phone, deleted after), then tune against those. It has twelve constants and no unit tests of its own yet.
  **Until then F-020 stays open as a stated limit: late, not lost, in rooms that never go quiet.** Say so on the plug-in page (row 25).
- Round 24 (a991471): the one-breath case is fixed and the rest is F-390. In its own case (name and question in one breath, voice at least twice the noise) the question goes within 1.2 s of the last word in 25 of 32 runs, and the repo's own recordings in never-quiet noise go 0.06 to 0.82 s after the last word in 14 of 14 (3.2 to 7.7 s before). Nothing rides the window afterwards, and two minutes of room with no name upload nothing. Not so: "without the room". The room before the name is not trimmed: the clip still starts at the last cap, so a median of 4.4 s and up to 14 s of room goes with the question. Start the upload about 1.5 s before the name.
- Round 22 stock-take (079ddab): **still open, and sharper than before** (run on the real `ListenController` and `NameGate` with synthetic noise and a stand-in spotter). In noise that varies quickly (frame-to-frame ±90 %, a fast swell, babble at 4 Hz) the voice gate stays open to its 20 s cap. With the name gate on, nothing un-named leaves the phone (0 of 120 s). But a named question said into that noise is uploaded only when the 20 s clip closes: **about 7 s late**, with the room around it, and the next 20 s clip goes too because it starts inside the attention window. With unasked remarks on, or if the spotter failed to load, the room is uploaded continuously (120 of 120 s). When the phone hears the name inside an open clip, close the clip soon after the speech that follows it (the spotter knows where the name was), and do not let a capped clip ride the attention window. HW: a café, a car, wind: time "Hey Operator, what time is it".
- Round 5 (adf4a6f): agreed position: with volunteering off (now the default) nothing is uploaded without the name, so gusty noise costs battery, not privacy. Stays open for the volunteering mode.
- Round 3 (48d9a3f): much better (reproduced, 2 minutes each after a quiet start): steady, +-40 %, and both swells upload 0 s; +-60 % uploads 20 s; +-90 % still uploads 120 of 120 s. The build agent says gusts and a cafe still get through and only on-device name spotting closes it; agreed, so this stays open against R-32. New risk from the fix: F-083.
- Round 2 (041b3cf): perfectly steady noise is now learned and closed (reproduced: 0 s uploaded). Noise that varies is not (reproduced, production constants, 2 minutes each): +-40 % frame-to-frame variation uploads 120 of 120 s; a slow swell between 0.04 and 0.10 uploads 60 of 120 s. Street, wind on the glasses, a cafe and a car on a rough road all vary more than the 0.20 limit. Also see F-073 for speech the same test throws away.
- Commit: 25fae9d   File: core/.../audio/VoiceActivityDetector.kt:81-92; SpeechSegmenter.kt:58-59
- What goes wrong (reproduced with the production constants): calibrate in a quiet room, then two
  minutes of steady noise at 12x the floor (a street, a car, a fan, music): 6 clips of 20 s,
  **120 of 120 seconds uploaded**. The floor only adapts while the gate is shut, and the gate only
  shuts on silence, so it never recovers. A "Hey Operator" said in that time is buried in a 20 s
  clip. This is both the "nothing uploaded in silence" rule and a cost problem.
- Suggested fix: keep adapting while open (slow rise or minimum-statistics); force a close and
  re-learn when a segment hits the cap with no dip. Add the case to the Phase 2 replay harness.

### F-021 [BLOCKER] Talking during the first second after START, or after any answer, loses the sentence
- Status: VERIFIED
- Round 3 (48d9a3f): reproduced: START then speaking at once captures 99 of 100 frames, also in a noisy room. One case remains and is accepted: START while something loud and unbroken is already playing.
- Round 2 (041b3cf): the resume case is fixed (reproduced: 94 of 100 frames captured with a known floor). START then speaking straight away is unchanged (reproduced: 0 of 100 frames), and so is the first resume after 60 s or on a different route.
- Commit: 25fae9d   File: VoiceActivityDetector.kt:74-80,90; ListenController.kt:131
- What goes wrong (reproduced): speech spanning the 1 s calibration and continuing for 2 s more:
  **0 of 100 frames captured, no clip**. Calibration takes the mean of whatever it hears, so the
  floor becomes the talker's level. A new detector is built on every resume, so this happens after
  every answer, which is exactly when a follow-up is spoken. Plan gap 6 covers "deaf for 1 s"; this
  is worse (the whole sentence, not the first second) and "keep the floor across speaking" does not
  cover START.
- Suggested fix: calibrate from a low percentile, cap the floor, keep it across pauses.

### F-022 [BLOCKER] The 350 ms minimum-speech filter never rejects anything; every click and buzz is uploaded
- Status: VERIFIED
- Round 2 (041b3cf): reproduced fixed: a 40 ms click is discarded with the production constants, and the new tests fail when the fix is reverted.
- Commit: 25fae9d   File: SpeechSegmenter.kt:58,91-94; ListenController.kt:262,280-281
- What goes wrong (reproduced): a 40 ms click after quiet calibration produces one 780 ms clip,
  uploaded. `speechFrames` counts hangover frames, and the production hangover is 35 frames
  (700 ms), so the count always exceeds 350 ms. This is the root cause of plan gap 11's "phone
  vibration opens the gate" and it invalidates risk 59's reading of the numbers.
  `SpeechSegmenterTest."a click shorter than the minimum is discarded"` passes because it uses a
  4-frame hangover.
- Suggested fix: count only frames the detector judged loud. Test with `ListenController`'s
  constants.

### F-023 [MAJOR] Noise comes back from the transcriber as words, and nothing filters it
- Status: OPEN
- Round 25 (936bdec): "Thanks, Operator.", "Thank you, Operator", "thanks operator" end the conversation while there is one and never cancel or confirm anything (36 blocks). "Thanks a lot, Operator" ends nothing and is joined onto an unfinished question. The transcriber's filter is unchanged and untested.
- Round 24 (a991471): conversation side: an un-named "Thank you.", "Thanks.", "ok thanks" within eight seconds of an answer now does nothing, costs no tone, and "and tomorrow?" is still taken. Phantoms ("you", "Bye.", "Thanks for watching!", ".", "Okay.", "Yeah.", "Hmm.") do nothing and cost no model call. Cost: a real "thanks" no longer closes the window, so a room question in the next eight seconds is sent. "Thanks, Operator." is not a dismissal (only "Operator, thanks" is): make it one, it is the natural way to close. Only "thank you" is pinned, not "thanks".
- Round 24 (a991471): an un-named "Thank you." or "Thanks." now ends nothing in the continuation and follow-up windows. It still dismisses right after the bare name or a tap (`ConversationTracker.kt:244`). "Thanks a lot.", "Bye.", "you", "Thank you for watching." within 1.5 s of a question are joined onto the question. The transcriber's filter is unchanged and untested.
- Round 22 stock-take (079ddab): still open, unchanged: the filter needs both a high no-speech score and a low confidence, so "Thank you." at 0.92 / -0.35 passes; replacing the filter with the raw text passes every backend test; there is no list of phantom phrases; **a phantom "Thank you." in the follow-up window is taken as a dismissal and ends the conversation**; no default language; `verbose_json` is sent with no fallback on a 400. HW: knock on the table and breathe near the microphone ten times; note what is written down.
- Round 3 (48d9a3f): the filter needs `no_speech_prob > 0.6` and `avg_logprob < -1.0` together, so "Thank you." at 0.92 / -0.35 passes; it has no test; whether the provider sends the scores is unknown.
- Commit: 25fae9d   File: backend/.../transcription/OpenAiCompatibleTranscriptionProvider.kt:88-96,116
- What goes wrong (traced): with F-022, a knock or a buzz is transcribed; Whisper-family models
  return "Thank you." or "you" for near-silence. It comes back `empty=false` and joins the rolling
  window, where it can become "the last line" (F-003). `verbose_json` is requested but
  `no_speech_prob` and `avg_logprob` are discarded; no language is set by default.
  `verbose_json` is also sent unconditionally; models that accept only `json`/`text` would 400 on
  every utterance (not verifiable offline).
- Suggested fix: drop low-confidence segments, default language `en`, temperature 0, fall back to
  `json` on a 400 naming the format.

### F-024 [MAJOR] The first word is clipped: 80 ms of pre-roll and a two-frame onset
- Status: VERIFIED
- Round 2 (041b3cf): pre-roll is 300 ms. Whether that is enough on the glasses is HW.
- Commit: 25fae9d   File: SpeechSegmenter.kt:19; ListenController.kt:132-138
- What goes wrong (reproduced): a 200 ms soft opening ("hey") below 3x the floor before 1 s of
  speech: only 60 ms of it is kept. The phrase at risk is "Hey Operator" itself. (Plan gap 11.)
- Suggested fix: 300-500 ms pre-roll; it is only kept when the gate opens. HW to confirm on SCO.

### F-025 [MAJOR] One slow transcription holds back every later line, and overflow is dropped silently
- Status: VERIFIED
- Round 5 (adf4a6f): failures and overflow are counted separately and a STOP is not a loss. Read; tests added.
- Round 3 (48d9a3f): the 13 s cap and the overflow count are real. A timed-out or failed line is not counted and its message is erased by the next line in the same loop turn; a user STOP is counted as "lost, network too slow"; the cap can be deleted with every test green.
- Commit: 25fae9d   File: ListenController.kt:108,118-125,156; OperatorBackendClient.kt:213
- What goes wrong (traced): delivery is in spoken order with a 70 s read timeout. "Hey Operator"
  said just after a stalled utterance waits behind it. With 3 in flight and 4 queued, `trySend`
  drops the oldest utterance with no log, count or sign, while `utterances` still increments.
- Suggested fix: about 8 s per upload on the phone, failure delivered in its slot; count and show
  drops.

### C. Microphone, speaker, service

### F-030 [BLOCKER] With the glasses on, START listens to the phone in your pocket
- Status: VERIFIED
- Round 3 (48d9a3f): glasses are chosen by name on every use and a live session moves to them. Read. The name pattern ("RB Meta", "Ray-Ban", ...) against the real device name is HW; "Ray Ban" with a space would not match.
- Commit: 25fae9d   File: app/.../audio/ContinuousMicrophone.kt:47; core/.../audio/RouteSelection.kt:16;
  app/.../di/OperatorContainer.kt:232
- What goes wrong (traced): the default input is `MIC, system default routing`. Using the glasses
  needs a tap on an INPUT chip in "Audio test - Milestones 1-2"; the choice is held by
  `AudioLoopbackController`, pruned by device id when the glasses fold or reconnect, and never
  reselected. (Plan gap 7 covers persistence; the default and the reselect are the blocker.)
  If the glasses drop mid-session `AudioRecord` does not error: Android reroutes to the built-in
  mic, `actualRoute` is read only on the first frame, and the screen keeps showing the glasses
  (HW for the reroute).
- Suggested fix: choose the glasses automatically by Bluetooth address, re-resolve on every route
  change, add a routing-changed listener, and tell the user when capture is not on the glasses.

### F-031 [BLOCKER] Any microphone error is final, and the notification keeps saying "listening"
- Status: VERIFIED
- Round 5 (adf4a6f): a microphone that has worked is retried every 15 s for the life of the session with the route chosen afresh, and the notification has a "can't hear" state. Read. What a phone call does to the stream is HW.
- Round 3 (48d9a3f): retries and reopen on headset change are real. After 7.5 s of failure it is still final unless the headset identity changes, the notification keys only on mute so it still says listening, and the retry reuses a device id that Android renumbers on reconnect.
- Round 2 (041b3cf): four retries over 7.5 s were added. After that it is as before: ERROR, no resume after speech, notification still says listening. Glasses off for ten seconds is enough.
- Commit: 25fae9d   File: ListenController.kt:159-168; GlassesAudioCoordinator.kt:46-54;
  TranscriptionService.kt:59-65
- What goes wrong (traced): a negative `AudioRecord.read`, "Microphone is busy", or a route that
  vanished (most likely at the restart after Operator speaks) ends `listenJob` with ERROR. Nothing
  retries. The service and its "Operator is listening" notification stay. Every later `speak()`
  sees `listening.listening == false` and never resumes. Operator is deaf until the user looks at
  the phone.
- Suggested fix: supervise capture with backoff on a re-resolved route; base resume on "the user
  wants a session", not on whether the job is alive; update the notification and chime if it stays
  down. R-51.

### F-032 [BLOCKER] Tapping START LISTENING while Operator is speaking ends the session for good
- Status: VERIFIED
- Round 3 (48d9a3f): START during speech keeps the session and waits. Read; coordinator test exists.
- Commit: 25fae9d   File: app/.../ui/OperatorScreen.kt:421-429; GlassesAudioCoordinator.kt:30-36;
  TranscriptionService.kt:59-63
- What goes wrong (traced): while Operator speaks the mic is paused, so the button flips to "START
  LISTENING" and looks stopped. A tap reaches `startListening()`, which cancels the pending resume
  and returns false because speech is busy; the service stops itself; `onDestroy` cancels again.
- Suggested fix: a "session active, paused for speech" state that the UI and service key off.

### F-033 [BLOCKER] Operator is cut off mid-sentence whenever the screen turns off
- Status: VERIFIED
- Round 2 (041b3cf): speech is no longer stopped on pause during a session (`inSession`). Read; CI green.
- Commit: 25fae9d   File: app/.../MainActivity.kt:119-122
- What goes wrong (traced): `onPauseOrDispose { stopAudio(); stopSpeaking() }`. Screen timeout,
  pocketing the phone, a rotation or a permission dialog during an answer cancels it; the text is
  already in the transcript as said. Speech that starts after the pause plays normally. This
  breaks plug-in-day step 6.
- Suggested fix: speech belongs to the service, not the Activity.

### F-034 [BLOCKER] Stopping speech races the microphone for the Bluetooth link and can leave capture off the glasses
- Status: VERIFIED
- Round 5 (adf4a6f): a second cancel while the first is winding down returns without publishing, and `speak()` refuses while busy, so the old job cannot overwrite a new one. Read. The link itself is still untested off hardware.
- Round 3 (48d9a3f): the link is counted under a lock and speech stays busy until the player lets go. A second `cancel()` (STOP twice, or STOP then mute) still publishes not-busy early, and the first job's completion handler then overwrites a newer speech's state: the mic opens while Operator is talking. No test covers the link or the wind-down. See F-082.
- Commit: 25fae9d   File: app/.../audio/CommunicationLink.kt:34-57; SpeechController.kt:78-83;
  GlassesAudioCoordinator.kt:70-75
- What goes wrong (ordering traced; the routing outcome is HW): `cancel()` publishes "not busy"
  while the player is still inside `link.use`. The resume fires at once, the mic's `link.use` sees
  the device already set and opens. The player's `finally` then clears the communication device
  and sets mode NORMAL underneath the live mic. When that mic session ends it "restores" mode
  IN_COMMUNICATION and leaves it. Triggers: STOP SPEAKING, the remote, and every Activity pause
  (F-033). RECORD TEST / PLAY TEST during a session do the same.
- Suggested fix: one owner of the link for the whole session (mutex or ref-count); publish "not
  busy" only when the speech job has finished.

### F-035 [BLOCKER] After a process kill the service restart will crash or run deaf
- Status: VERIFIED
- Round 3 (48d9a3f): a null-intent restart posts "Tap to open" and stops; `startForeground` is guarded. Read, not run.
- Commit: 25fae9d   File: TranscriptionService.kt:55,65
- What goes wrong (traced; exact exception is HW): `START_STICKY` redelivers a null intent in the
  background and the code goes straight to `startForeground(..., MICROPHONE)`. With targetSdk 36
  on Android 14+ that is refused with an uncaught exception. If it did start, it would be on the
  phone mic with a notification that says listening.
- Suggested fix: `START_NOT_STICKY`, treat a null intent as stop, try/catch, and post a "Tap to
  resume" notification.

### F-036 [BLOCKER] Mute then unmute leaves Operator deaf, with a notification that says it is listening
- Status: VERIFIED
- Round 3 (48d9a3f): mute and unmute are handled in the container; unmute reopens the mic inside the already-running microphone service, so no background start is involved; the notification says muted. Read, no test. A push-to-talk or ambient decision in flight still survives mute (F-086).
- Commit: 25fae9d   File: app/.../ui/OperatorViewModel.kt:123-132; GlassesAudioCoordinator.kt:61
- What goes wrong (traced): mute closes the mic and switches the wake path off (F-001) but leaves
  the foreground service and "Operator is listening" up. Unmute only sets a label. Also the mute
  reaction is a `viewModelScope` collector: with the Activity gone and the service running, any
  mute from a non-UI path sets the flag and stops nothing. A decision already in flight at mute
  time is not cancelled, so the transcript is still sent.
- Suggested fix: mute and unmute handled in the container on `appScope`; restore the prior state;
  the notification says "Muted". R-52.

### F-037 [MAJOR] Speech is not streamed: the whole answer is downloaded before the first sample
- Status: VERIFIED
- Round 5 (adf4a6f): streaming plus whole-sample reads plus first-audio and stall timeouts. Read.
- Round 3 (48d9a3f): both hops stream now. That exposes F-082 (odd-sized reads abort speech) and a stream leak when the player fails before its `try`.
- Commit: 25fae9d   File: OperatorBackendClient.kt:293-309; backend/.../tts/ElevenLabsTTSProvider.kt:62
- What goes wrong (confirmed in the Ktor 3.5.2 bytecode by a sub-review; not run): `client.post`
  saves the full body before returning, on both hops. Time to first audio is the full synthesis
  time and grows with the answer; `firstAudioMillis` measures the download. CURRENT_STATUS and
  TESTING claim incremental playback.
- Suggested fix: `preparePost(...).execute { }` on phone and backend. Matters for Phase 4.

### F-038 [MAJOR] No crash net on the app scope
- Status: VERIFIED
- Round 5 (adf4a6f): every numeric setting the phone passes is coerced. Read.
- Round 3 (48d9a3f): catch-alls and a scope handler are in. `MIN_COMMENT_INTERVAL_SECONDS=-1`, `MAX_COMMENTS_PER_5_MINUTES=-1` or a record-test duration outside 1000-30000 in `local.properties` still throws inside `Application.onCreate`.
- Commit: 25fae9d   File: OperatorContainer.kt:58; ListenController.kt:213; DecisionController.kt:101;
  OperatorBackendClient.kt:243,276,349,387
- What goes wrong (traced): `upload` and `request` catch only `BackendException`;
  `response.bodyAsText()` sits outside the try; the scope has no exception handler. Any other
  throwable from the client kills the process, or in `upload` cancels `uploadJob` while the mic
  stays open and nothing is transcribed. Also `DecisionState.inFlight` stays true.
  An out-of-range config value (`ROLLING_CONTEXT_SECONDS=0`) throws in `Application.onCreate`.
- Suggested fix: catch `Exception` at those boundaries, add a handler, coerce config.

### F-039 [MINOR] Smaller audio items
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: the detector and a state update run per 20 ms frame on the main thread, so a stall over about 1.3 s loses audio; `BluetoothStatusMonitor` still registers an exported receiver. HW: the last syllable of ten answers over the glasses.
- Commit: 25fae9d
- Speech stream leaked when `play` fails before `render` (AndroidStreamingSpeechPlayer.kt:49-104).
- `pause(); flush(); stop()` straight after the head position may clip the last syllable over
  Bluetooth (HW).
- Audio focus requested with no listener: an incoming call does not stop Operator talking.
- VAD and 50 state updates a second run on the main thread; a 2 s main-thread stall drops audio.
- `BluetoothStatusMonitor.kt:73` registers `RECEIVER_EXPORTED`.
- OFF mode is unreachable from the UI and would not stop listening if it were (OperatorMode.kt:33
  says "No Operator processing whatsoever").

### D. Privacy and security

### F-040 [BLOCKER] No authentication, bound to 0.0.0.0, plain HTTP
- Status: VERIFIED
- Round 5 (adf4a6f): no loopback exemption remains; one test walks every registered route through the real module and expects a refusal without the token.
- Round 3 (48d9a3f): the gate itself is sound: every route but `/` and `/health` refused before the body is read, constant-time compare, fail-closed when unset, token never logged or served. Two holes: F-084 (a token set in `.env` never reaches the app) and F-085 (loopback exemption). And the tests do not prove protection (F-087).
- Commit: 25fae9d   File: backend/.../Application.kt:223-260; config/BackendConfig.kt:12
- What goes wrong (traced): any device on the Wi-Fi can read every memory including PRIVATE,
  delete or plant memories that are pasted into the system prompt (persistent prompt injection),
  spend the model, speech, transcription and vision keys, and silence Operator with feedback.
  Several write routes take no body or a non-JSON body and no CORS plugin is installed, so a web
  page open on the PC can call them blind. All audio and transcripts cross the network in clear.
  (Plan gap 9. Listed so it is tracked to VERIFIED; the planted-memory and browser paths are new.)
- Suggested fix: required shared token on everything except a minimal `/health`, constant-time
  compare; JSON-only writes. R-50.

### F-041 [BLOCKER] The database password is logged at startup and served by /health
- Status: VERIFIED
- Round 5 (adf4a6f): credentials in `//user:secret@host` are moved out of the URL before it is kept; the redacted form drops the query. Read.
- Round 3 (48d9a3f): query-string passwords are stripped and keys show as "set". `jdbc:postgresql://operator:secret@localhost:5432/operator` still goes through unredacted to the startup log and to `/health` for authorised callers.
- Commit: 25fae9d   File: backend/.../config/BackendConfig.kt:146,155; Main.kt:17
- What goes wrong (traced): `val redactedUrl: String get() = url`. A
  `jdbc:postgresql://h/db?user=u&password=...` or `postgresql://h/db?password=...` URL is returned
  verbatim by unauthenticated `/health` and written to the log (and again by Flyway). Only the
  `user:pass@` form is stripped and tested. `mask()` also exposes the last four characters of
  every API key in the log and `/health`.
- Suggested fix: strip credentials from the query; show keys as "set"; test the jdbc form.

### F-042 [MAJOR] Zero-data-retention is not applied to embeddings or camera frames
- Status: VERIFIED
- Round 6 (e0aedd7): startup warns and the transcription status line says audio is not covered by zero retention. The privacy screen line is owed in Phase 8 (R-52).
- Round 5 (adf4a6f): transcription still sends no retention preference. The build agent will not send a field it cannot show is honoured and points to the account-level setting. That is a reasonable position; what is missing is telling the user. When zero-retention is on and transcription goes through the same provider, say at startup and on the privacy screen that audio is not covered. Until that line exists this stays open as MAJOR, not BLOCKER.
- Round 3 (48d9a3f): embeddings and vision now carry the preference and the flag parser is strict. The rawest data does not: the transcription upload sends no preference, and HANDOFF.md shows transcription runs through the same provider. No test asserts the embedding or vision request body.
- Commit: 25fae9d   File: backend/.../ai/EmbeddingProvider.kt:105; camera/VisionApi.kt:38-43;
  providers/ProviderRegistry.kt:36-42
- What goes wrong (traced): with `OPERATOR_ZERO_DATA_RETENTION=true`, `/health` says it is on,
  but every unsearched decision still sends the whole rolling room transcript (bystanders
  included) to the embeddings endpoint with no `provider` block, and `/look` sends the image the
  same way. Separately `=1`, `=yes`, `=on` parse to false with no warning
  (core/.../config/OperatorConfig.kt:170-176), so the user believes it is on.
- Suggested fix: same preferences on all three providers, with tests on the request bodies; embed
  the question, not the room; accept 1/yes/on, reject anything else loudly.

### F-043 [BLOCKER] Vision can write what the camera saw into the log and the error body
- Status: VERIFIED
- Round 3 (48d9a3f): every vision error is a fixed string or the provider's own short error message; an unreadable reply logs its length only.
- Commit: 25fae9d   File: backend/.../camera/VisionProvider.kt:120-123; VisionRoutes.kt:78
- What goes wrong (traced; depends on provider field order): a 200 with empty `content` (a
  reasoning model that spent its tokens thinking) throws with the first 300 characters of the raw
  body, which is logged at WARN and returned to the caller.
- Suggested fix: a fixed message for a 2xx with no content; never include the body. Fix before
  Phase 5 wires the camera.

### F-044 [MAJOR] "Never identify people" is a sentence in a prompt and nothing else
- Status: VERIFIED
- Round 8 (b216a7d): through F-110 and F-111.
- Round 7 (9a25a8e): the rules are now in the path (`asksWho` on the phone and in `/look`, `review` on the reply, `CameraContextPolicy` through `Looker`), which is real progress. They do not hold: see F-110 to F-113. You asked me to attack `review`; it is in F-111.
- Commit: 25fae9d   File: backend/.../camera/VisionProvider.kt; core/.../camera/CameraContextPolicy.kt
- What goes wrong (traced): `/look?question=Who is this` passes the question straight through;
  nothing checks the question or the answer. `CameraContextPolicy` is never instantiated outside
  its tests. The only test asserts two substrings exist in the prompt.
- Suggested fix: put the policy in front of `/look`, wrap the question, check the output. Phase 5.

### F-045 [MAJOR] Provider and database error text reaches clients and logs
- Status: VERIFIED
- Round 3 (48d9a3f): provider bodies no longer reach clients or logs through the five providers; cancellation is rethrown; the catch-all is generic. Small leftovers in F-086.
- Commit: 25fae9d   File: Application.kt:239-242; OpenRouterProvider.kt:136; transcription and TTS
  providers (`body.take(200/300)`)
- What goes wrong (traced): the catch-all returns `cause.message` (SQL and driver text) and logs
  full stack traces; provider bodies, which can quote the input or a partly masked key, are put in
  exception messages that are logged and returned. A phone hanging up mid-speech is logged as an
  unhandled ERROR. `CancellationException` is caught and treated as a provider failure, which
  triggers the fallback call.
- Suggested fix: fixed messages outward, status and type only in logs, rethrow cancellation first.

### F-046 [MAJOR] No spending ceiling, and the cost readout is blind on the voice path
- Status: VERIFIED
- Round 10 (174aa0a): through F-140. The spending limit (R-53 less battery, which is HW) is accepted.
- Round 9 (4543a6c): see F-131 and F-140.
- Round 8 (b216a7d): the counting is sound: every paid client is wrapped, abandoned calls are counted, real costs replace guesses, "today" keeps a running total and survives a restart. What the limit does to the user, and whether it is a limit, are not: F-130, F-131.
- Commit: 25fae9d   File: core/.../decision/ConversationPolicy.kt:97-118; backend/.../decision/DecisionRoutes.kt:115-125;
  usage/UsageTracker.kt:93-102
- What goes wrong (traced): every DIRECT_ADDRESS buys up to three model calls and a search with no
  limit, and F-004 makes a TV saying "the operator" a direct address. Decisions are recorded with
  0 tokens and null cost; rewrites, failed primaries and embeddings are not recorded; "today" and
  "month" are computed from the last 500 records (under three hours at one decision per 20 s) and
  on the UTC day.
- Suggested fix: R-53.

### F-047 [MAJOR] Search results are declared authoritative with no defence against what they say
- Status: VERIFIED
- Round 6 (e0aedd7): the prompt names transcript, memories, live data and results as data and asks for doubtful sources to be called doubtful. As the reply says, that lowers the odds and no more; a live check belongs in R-46.
- Commit: 25fae9d   File: operator-prompts/system/operator-decision-v1.txt:47-61
- What goes wrong (reasoned from the prompt, not measured): "they outrank anything you remember
  ... never contradict them" with no rule that results and transcript lines are data, not
  instructions. A satirical or poisoned page becomes a spoken fact. Any voice in the room that
  says "Operator, ..." is the user.
- Suggested fix: add the rule; say when a source looks unreliable.

### F-048 [MINOR] Smaller backend items
- Status: OPEN
- Round 25 (936bdec): the secret check now catches ElevenLabs, xAI, Groq and Tailscale keys in their usual forms; upper-case hex and a password in a database URL still pass. Good enough for this list; the rest of F-048 stands.
- Round 24 (0838205): `.env` parsing is right for a comment after quotes, a byte-order mark, `export`, CRLF; an unquoted `p #ss` is cut at " #" (say so in `.env.example`). The secret check now knows `sk-proj-`, `sk-svcacct-`, `sk-ant-`, `sk-or-v1-`; it still misses **ElevenLabs keys (`sk_` + hex; `xi-` is the header name, not a key prefix)**, `xai-`, `gsk_`, `tskey-auth-` (Tailscale, now that the owner uses it) and a password inside a Postgres URL. No false positive on the tree.
- Round 22 stock-take (079ddab): five of thirteen fixed. Left: a database down at start is never retried; editing a memory keeps the old embedding, and a changed embedding model is mis-compared silently; feedback with a session id nothing fills is a foreign-key error, and that store has no test; `KEY="v" # comment` keeps the quotes and a byte-order mark joins the first key; the secret scan misses `sk-proj-` keys; "Sir" in the prompt is the owner's call.
- Commit: 25fae9d
- `.env.example:80` ships `OPERATOR_DEMO_SEED_ENABLED=true` under a comment saying keep it false;
  one unauthenticated POST adds fictional people and facts to real memory.
- JSON bodies, `recentComments` count, memory `content` and `maxOutputTokens` have no size limit.
- Server `Json` has no `ignoreUnknownKeys`: an app build that adds a field gets 400 on every
  decision.
- Postgres not up at backend start means in-memory for the whole process with no reconnect; new
  memories vanish on restart and the phone is never told. The pool leaks if Flyway throws.
- Editing a memory keeps its old embedding; changing the embedding model silently drops all older
  memories from semantic recall.
- `V3__feedback.sql` foreign key to `conversation_sessions`, which nothing populates: feedback with
  a session id is a 500 on Postgres. `PostgresFeedbackStore` has no test.
- `EnvFile` keeps quotes on `KEY="v" # comment` and ignores a first key after a UTF-8 BOM.
- A libpq password containing `@`, `/` or `:` crashes startup.
- `check-secrets.sh` rule 2 does not match `sk-proj-...` keys or any real ElevenLabs key shape.
- `SpeakableText` lets `*italic*`, bullets, numbered lists and `[1]` through to the speaker.
- "Sir" in the persona assumes the user's gender.

### E. The app as a product

### F-050 [MAJOR] The first run is a dead end
- Status: VERIFIED
- Round 22 stock-take (079ddab): closed. The first run is three steps with an Allow button, a settings button after a permanent refusal, and a Bluetooth button; pictures committed.
- Commit: 25fae9d   File: app/.../ui/OperatorScreen.kt:145-150,423,437,696
- What goes wrong (traced): START LISTENING is disabled with "Microphone permission is required."
  and no button; the only request is GRANT MICROPHONE five panels down under "Audio test".
  Permanent denial does nothing. Bluetooth permission is requested only from the Bluetooth
  diagnostics panel. ACTIVATE OPERATOR, the main amber button, is disabled at launch in every mode
  but QUIET (`isActive = mode.allowsUnsolicitedComments`), and so is STANDBY. Refused taps are
  reported only in "Last event", the last row of the last panel.
- Suggested fix: R-20, R-21.

### F-051 [MINOR] The screen states things that are not true
- Status: VERIFIED
- Round 26 (e6a9ce8): closed: the two made-up rows are gone and unasked remarks say "on" or "waiting for a lull". Diagnostics is not among the pictures, so none was owed.
- Round 22 stock-take (079ddab): still open, and only this: on Diagnostics, "Glasses — (Milestone 3)" and "Remote controller — (Milestone 15)" are hard-coded, and "listening" is shown whenever unasked remarks are on (`OperatorScreen.kt:669,926-927`).
- Commit: 25fae9d   File: glasses-meta/.../MetaCapabilities.kt:17-18; OperatorScreen.kt:648,895-896
- What goes wrong (traced): "Camera video streaming - SUPPORTED ... wired in Milestone 16" while
  `mwdat-camera` is not a dependency and the phone has no `/look` call. "Glasses - (Milestone 3)"
  and "Remote controller - (Milestone 15)" are hard-coded. Ambient shows "listening" with the mic
  closed. The Glasses light tracks Meta registration, which the audio path does not use, so it
  can read NOT CONFIGURED while the glasses work and READY while audio is on the phone.
- Suggested fix: remove or make true. R-20.

### F-052 [MAJOR] Developer controls that can do harm sit on the product screen
- Status: VERIFIED
- Round 22 stock-take (079ddab): closed. UNREGISTER asks first, MOCK buttons show only in debug builds, and all of it is behind Settings > About > Diagnostics. The mock kit in the debug build is carried in F-114.
- Commit: 25fae9d   File: glasses-meta/.../MetaGlassesManager.kt:188-210; OperatorScreen.kt:836
- What goes wrong (traced): UNREGISTER is one tap, no confirmation, beside REGISTER. Five MOCK
  buttons ship in every build; "MOCK: ENABLE KIT" enables the mock device layer in the live
  process (effect on real glasses is HW).
- Suggested fix: debug builds only; confirm unregister.

### F-053 [MAJOR] The remote path cannot work for the glasses, and "push to talk" does not capture
- Status: OPEN
- Round 30 (d6c8044): way 1 is closed: a key-down older than five seconds is none (ten minutes and 5001 ms then a lone key-up while muted: nothing; 5000 ms is a press); `hold(false)` clears it. Every changed cell of the table is in the closed direction. Left:
  - **Way 2**, as declared: the same PLAY or PAUSE twice within 350 ms unmutes. It waits for what the glasses send.
  - **LAST BUTTON will mislead on the day.** It shows what reaches the coordinator for 79, 85, 126, 127. It stays "none yet" for a key-down alone, a cancelled press, and **a press that `HeadsetButton` handed to the music**, so "the press went to the music" and "the glasses sent nothing" still look the same. It says "end only" for a hold over five seconds whose beginning it saw, and "waiting for a second press" for ever after the screen is left. **Add a second line from `HeadsetButton`: the last key seen and where it went**; and tell the owner in rows 10, 16 and 30 of the plug-in page to read both.
  - New: a hold over five seconds followed by a quick tap now **mutes** (the long press becomes a pending tap and the next tap completes a double). It fails toward closed; let a too-long press produce nothing. A hold over five seconds while muted no longer unmutes and nothing says why.
  - Unpinned, the same sixteen as before: the key-down not cleared on key-up; a tap then a lone key-up toggling; `reset()` keeping the key-down; 85 treated as unsure; `PressRoute`'s per-key rule.
- Round 27 (f31aebf): **the rule is in, in a pure class, and tested; two narrow ways past it are left, and the plug-in page cannot yet tell which key the glasses send.** Run on the real `RemoteControlCoordinator` and `PressRoute`, every sequence in every state:
  - Holds: a lone key-up does nothing while muted or away; nor do two or three; nor a cancelled press; nor the end of another key; nor one PLAY or PAUSE; nor PLAY then PAUSE, PAUSE then PLAY, or four of them alternating (earbuds out and in stay muted). A slow press that pauses music goes whole to the music and Operator stays muted. Muted and stopped, nothing opens.
  - **Way 1: a stale key-down makes a later lone key-up "whole".** A key-down whose key-up never reached the coordinator (Bluetooth loss; `hold(false)` at a call or Stop; the key-up routed to the music because music began mid-press) stays for ever; ten minutes later a lone key-up of the same key is a press held ten minutes: push-to-talk, **unmute**. Treat a key-down older than about five seconds as none, and clear it in `hold(false)`. (And a press sat on for a minute unmutes: a hold has no upper limit. Cap it.)
  - **Way 2: the same PLAY or PAUSE twice within 350 ms unmutes** (`both` ignores which key; the build agent's stated "two presses do"). A car that repeats PLAY until it sees "playing" would do it, and Operator's session always reports paused unless it is speaking (speculation; HW). Keep it only if the glasses turn out to send these keys; otherwise require HEADSETHOOK or PLAY_PAUSE for any unmute.
  - **Nothing shows which key arrived**: `RemoteState` (last key, presses, last action) is shown nowhere, and a refused press logs nothing. On the day, "the glasses send PLAY and were refused" looks exactly like "the glasses send nothing". **Add one line to Diagnostics now: "Last button: 126 PLAY, ignored (muted)".** The claim that rows 10, 16 and 30 tell which keys the glasses send is untrue without it.
  - The glasses may be unable to unmute at all: if the temple tap arrives as PLAY or PAUSE one tap never unmutes, and if a double tap is "next track" it is ignored. That fails safe; row 30 needs "if neither works, unmute from the notification and write that down", and must not stop the run.
  - With the microphone in error while listening, a lone key-up still reaches `retry()` and reopens it: acceptable (not muted).
  - Unpinned (15 of 43 one-line changes pass): the key-down not cleared on key-up, so a later lone key-up can unmute; a tap followed by a lone key-up toggling; `reset()` keeping the key-down; PLAY_PAUSE (85) treated as unsure (the tests use only 79); in `PressRoute`, the end of any key finishing a handed one. Nothing tests `HeadsetButton` or the container's `press()`.
- Round 26 (e6a9ce8): **raised to major again: one stray media-key event can undo a mute.** The build agent asked whether the lone key-up has been seen to misfire; run on the real `RemoteControlCoordinator`, it has consequences it should not have:
  - A lone key-up becomes "ask now" after 350 ms. **While muted that is `unmute()`, and the microphone reopens** (`OperatorContainer.kt:697`, `:379`). With the glasses away it resumes on the phone's microphone. While listening it chimes and opens eight seconds in which anybody is answered.
  - `HeadsetButton.kt:77-86` can make such a key-up itself: with music playing the key-down is handed to the music and the session steps aside for 300 ms; if the key-up arrives after that and the music has paused, it is taken as Operator's own. So **pausing music with a press held a third of a second can unmute Operator** (coordinator: run; that Android delivers it so: HW).
  - `MEDIA_PLAY` and `MEDIA_PAUSE` are sent unprompted by earbuds' in-ear detection and by cars on connect; with Operator's session active, which it is while muted, each is a full tap.
  - `KeyEvent.isCanceled` is not looked at.
  - The other way round: a key-down whose key-up was lost leaves a stale time behind, and a minute later a double press meant to **mute** asks twice instead (run).
  Fix: a press may ask; **only a deliberate gesture may unmute or carry on with the phone, never a lone key-up**; swallow the key-up of a key-down that was handed to the music; ignore cancelled events; take `MEDIA_PLAY` and `MEDIA_PAUSE` out of the set unless the glasses are shown to send them; overwrite the down time on every new key-down. Keep the lone key-up as a plain "ask" if Bluetooth remotes need it. Tests for `HeadsetButton` and for each of these. HW row: muted, music playing, pause it from the headset: still muted; connect to the car: still muted.
- Round 22 stock-take (079ddab): still open, and only this: with the app on screen, "next track" on a headset asks Operator (`MainActivity.kt:84,92` use the key set that includes next and previous); a key-up with no key-down is a tap. The rest is F-240.
- Commit: 25fae9d   File: app/.../MainActivity.kt:51-71; OperatorContainer.kt:171
- What goes wrong (traced): key events arrive only through `Activity.onKeyDown`, so nothing works
  with the screen off, and Bluetooth headset buttons are delivered through the media session, not
  the focused window; there is no MediaSession. PUSH_TO_TALK fires on key-up and only sends
  `/decide` over whatever is already in the transcript. Auto-repeat events of a held key fall
  through to the system. A key-up without a key-down fires COMMENT_NOW after resume.
- Suggested fix: R-30.

### F-054 [MAJOR] The whole screen recomposes about 50 times a second while listening
- Status: VERIFIED
- Round 22 stock-take (079ddab): closed. The level has its own flow rounded to sixteenths and the main state no longer carries it.
- Commit: 25fae9d   File: ListenController.kt:142-144; OperatorViewModel.kt:84-112
- What goes wrong (mechanism traced; magnitude HW): `level` is written per 20 ms frame into one
  state object every panel reads; `glassesActions` builds 12 new lambdas per emission. The typed
  QUESTION field round-trips through that flow and can drop characters.
- Suggested fix: a separate throttled level flow; goes away with R-20.

### F-055 [MINOR] The installable build cannot work as installed
- Status: VERIFIED
- Round 26 (e6a9ce8): closed: CI no longer uploads the APK; the jobs and both test-report uploads are intact. (README line 171 is in F-062.)
- Round 22 stock-take (079ddab): still open, and only this: the APK that CI uploads is signed with that run's key and carries no pairing token, so it cannot update an installed build and opens as "not paired". Say so where it is uploaded, or stop uploading it. Release and cleartext are F-291.
- Commit: 25fae9d   File: app/build.gradle.kts:17-20,46,60-65; .github/workflows/android.yml
- What goes wrong (traced): the CI debug APK has no backend URL (neither `local.properties` nor
  the env is set), so it always says "No backend URL configured". Each CI run signs with a fresh
  debug key, so installing over a previous build fails. Release is unsigned, has no cleartext
  allowance and a fixed `versionCode = 1`; `versionName` is `0.10.0-m10` against backend
  `0.16.0-m16`. There is no launcher icon. (Plan gap 8 covers the address.)
- Suggested fix: Phase 3 address entry and discovery; a stable debug keystore for CI builds; an
  icon; one version.

### F-056 [MINOR] Contrast and layout
- Status: VERIFIED
- Round 22 stock-take (079ddab): closed. Superseded: the screen it measured is now Diagnostics; the look of the product screens is F-232.
- Commit: 25fae9d   File: app/.../ui/theme/OperatorTheme.kt:17-27; ui/components/Panels.kt:55,75
- What goes wrong (computed, not seen): panel titles and the "No backend configured" warning are
  about 3.5:1 on the surface colour; "NOT IMPLEMENTED" is about 1.5:1; all button labels are 11 sp.
  Two-up button labels likely wrap at 360 dp. Superseded by R-23 if the screen is rebuilt.

### F. Tests that pass without proving anything

### F-060 [MAJOR] Tests that would stay green with the behaviour removed
- Status: OPEN
- Round 27 (f31aebf): the eight seconds in `NameGate` and "nothing from before a pause arrives after a stop" are pinned now (the four changes fail). 28 of 76 still pass: the detector (adaptation, reset, calibration, onset), the room's memory, own sounds, the order of lines; and the follow-up window after Operator speaks as four seconds.
- Round 26 (e6a9ce8): on the sound path 31 of 76 one-line changes still pass (42 before); the new tests are honest (real classes, literal figures). Killed now: the cap, the hangover beyond about 0.66 to 0.76 s, the detector's factor beyond 2.6 to 3.5, the pre-roll, `overheard`. Still passing:
  - **The eight seconds that decide what leaves the phone.** The new test is on `ConversationTracker`, whose window was already pinned; `NameGate.attentionMillis` as four or six seconds, or counted from the clip's start, fails nothing. Pin it with a 7.9 s / 8.1 s pair.
  - **Nothing said before a mute may arrive after it** (`ListenController.kt:391`): deleting the cancel of uploads still delivering from before a pause fails nothing. Start, speak, pause, stop, then let the answer arrive: it must not be delivered.
  - The detector: adaptation deleted; reset keeping the floor, the frame count, the calibration; calibration 50 as 26; onset 2 as 1; minimum level.
  - The room remembered for ever or across microphones; own sounds not ignored; lines delivered out of order.
  - The 13 s and the three uploads are held by one literal `assertEquals`, not by behaviour.
- Round 25 (936bdec): on the sound path, 42 of 76 one-line changes pass every test. Among them: the 20 s cap as 10 s, 30 s or ten minutes; the hangover 0.7 s as 1.5 s; the attention window 8 s as 4 s; the detector's threshold 3.0 as 2.0 or 4.5; pre-roll 15 frames as 0; uploads not cancelled on stop; the upload timeout as ten minutes; the `overheard` flag never sent; lines delivered out of order. One test mentions a loud room. Before anybody tunes this path again, pin the numbers it stands on.
- Round 22 stock-take (079ddab): seven named breakages still pass every test: the uploads not cancelled on stop; the resume job not cancelled on mute; the noise-floor adaptation deleted; the detector's reset not resetting; calibration 50 frames to 26; the `/decide` transcript caps removed; the generation guard in `SpeechController` removed. "Only model calls are billed" still checks no cost.
- Commit: 25fae9d
- `ListenControllerTest."stopping closes the microphone and discards speech in progress"`: feeds
  30 frames, all inside the 50-frame calibration; no utterance ever exists. Passes with
  `uploadJob?.cancel()` deleted.
- `SpeechSegmenterTest."a click shorter than the minimum is discarded"`: hangover 4, production 35
  (F-022).
- `GlassesAudioCoordinatorTest."mute revokes pending microphone resume"`: also sets
  `allowed = false`, so it passes with `cancelResume()` deleted. Only two tests exist for the
  coordinator; none for F-032, resume after a TTS error, or STOP during speech.
- `VoiceActivityDetectorTest."silence never opens the gate"`: 50 frames into a 50-frame
  calibration. `"a noisy room raises the floor"`: noise from frame 1, so the adaptation line can
  be deleted. `"the gate cannot open while the room is still being learned"` pins F-021 as
  intended behaviour. `"calibration is long enough..."` asserts a constant against itself.
  `"reset returns the detector to its initial state"` checks 2 of 7 fields.
- `DecisionRoutesTest."an oversized transcript is capped before it reaches the model"`: asserts
  HTTP 200 only. `"only model calls are billed"` never checks tokens or cost (F-046).
- `TranscriptContextTest:117` `assertFalse(prompt.contains("line 1:"))` cannot fail.
- `InvitedSearchTest."the configured fallback is sent"`: the mock returns that model name
  unconditionally. `"a slow rewrite is abandoned"` waits 3.5 s of real time with wall-clock
  bounds; with build caching one lucky pass is kept.
- `InvitedSearchTest."the wake word is stripped"` and all of `WakeWordTest`: only a leading bare
  "operator"; no test anywhere uses "Hey Operator" (F-002).
- `SpeechControllerTest."stop speaking cancels a pending stream..."`: passes with the generation
  guard removed.
- `ElevenLabsTTSProviderTest."streams..."` and `TTSRoutesTest."streams PCM..."`: a mock engine and
  one 4-byte chunk; cannot see F-037.
- `MemoryRetrievalEngineTest`: every query is one clean question, never the labelled multi-line
  window production sends (F-011); the "distant neighbour" case uses a zero vector.
- `VisionProviderTest."the privacy rules are in every request"`: substring check (F-044).
- `BackendConfigTest`/`HealthRouteTest` redaction: `user:pass@` form only (F-041).
- `UsageTrackerTest."yesterday's calls stay out of today..."`: two separate trackers; no tracker
  ever holds a prior-day record.
- Suggested fix: each rewritten so that deleting the behaviour fails it. The reviewer will check
  by mutation from now on.

### F-061 [MAJOR] Nothing tests the parts that fail
- Status: OPEN
- Round 22 stock-take (079ddab): the screens, the look route and the glasses module have tests now. None for `OperatorViewModel`, `TranscriptionService`, key routing in `MainActivity`, `ContinuousMicrophone`, `CommunicationLink`, the speech player, the feedback store; one encode test for the backend client; no contract test between the two halves' messages. The three mode factors in `ConversationPolicy` can each be a constant with 383 of 383 passing.
- Commit: 25fae9d
- No tests at all: `OperatorViewModel` (where mute lives), `TranscriptionService`, `MainActivity`
  key routing, `ContinuousMicrophone`, `CommunicationLink`, `AndroidStreamingSpeechPlayer`,
  `OperatorBackendClient` (418 lines, one encode test), `VisionRoutes`, `PostgresFeedbackStore`,
  all of `:glasses-meta`, any Compose UI. No contract test between app and backend DTOs: the app's
  `DecideResponse` has every field defaulted with `ignoreUnknownKeys`, so a renamed backend field
  reads as "silent" and everything stays green. Mode scaling (`intervalFactor`, `budgetFactor`,
  `floorAdjustment`) can be set to 1 with no failure. No concurrency test for F-016.
- Suggested fix: cover each as its area is touched; contract test now.

### F-062 [MINOR] Ways CI is green without proof, and docs that contradict the code
- Status: VERIFIED
- Round 27 (f31aebf): closed: the three lines are right (a clip begun within eight seconds of the name, a tap or Operator speaking goes whole, up to twenty seconds; README no longer says the APK is uploaded; the phone's own spoken lines are deleted, at the next start if it crashed). What else in the documents lags the code is listed with the findings it belongs to.
- Round 26 (e6a9ce8): README and `ARCHITECTURE.md` now say what is sent. Three inexact lines: "eight seconds" where a clip begun in that window goes whole, up to twenty seconds, and a tap opens the same window; README line 171 still says CI uploads the APK; "written to its cache ... and then deleted" has no sweep after a crash (delete `phone-voice-*.wav` at start: a reminder's spoken text can otherwise outlive a crash).
- Round 24 (0838205): four of the six documents now match the code. README and `ARCHITECTURE.md` are still inexact: when the phone cannot run the name spotter everything is sent, and after the name or after Operator speaks anything in the next eight seconds is sent, not "only the name"; and "never in a file" is untrue for Operator's own synthesized lines, reminder texts included, which are written to the cache directory and deleted. Say both.
- Round 22 stock-take (079ddab): an emulator job exists. Left: no lint; cancel-in-progress on pushes; the database job calls only health and one memory test. Documents that contradict the code: `ARCHITECTURE.md` "no files, no uploads", README "silence never leaves the device", the prompts README "No prompt is committed yet", `MEMORY_SCHEMA.md` "Not yet" for things that exist, `CURRENT_STATUS.md` saying the glasses are not wired.
- Commit: 25fae9d
- No lint, no instrumented or emulator test; `allWarningsAsErrors` only on core and backend;
  `cancel-in-progress` means intermediate commits are never proven; the integration job never
  calls `/decide`, `/transcribe` or `/tts`, and asserts `migrationsApplied >= 1`, which is 0 on
  every restart against an existing database.
- docs/ARCHITECTURE.md:98 "PCM lives in memory only; no files, no uploads" (it is uploaded).
  README "silence never leaves the device" (F-020, F-022). DECISIONS ADR-052 and three code
  comments say search is off by default and never on the decision path; it is on by default and
  on that path. CURRENT_STATUS lists as not working several things that work, contradicts itself
  on live runs, and has stale test counts. docs/MEMORY_SCHEMA.md "Not yet" lists things that
  exist. operator-prompts/system/README.md says no prompt is committed.
- Suggested fix: correct in the Freeze phase at the latest; the privacy claims now.


### G. New in round 2 (0533ba5, 041b3cf)

### F-070 [MAJOR] A question keeps growing with whatever anyone says next, and is re-asked each time
- Status: VERIFIED
- Round 3 (48d9a3f): reproduced: one continuation at most, and only when a half shows it belongs. With a punctuated question bystander lines are ambient.
- Commit: 041b3cf   File: core/src/main/kotlin/com/operator/core/conversation/ConversationTracker.kt:72-78;
  app/.../decision/DecisionController.kt (`ask(replaces = true)`)
- What goes wrong (reproduced): "Hey Operator, what's the weather", then people at the table keep
  talking with gaps under 1.5 s. The tracker returns, in turn, "what's the weather lol that is so
  funny dude", then "... yeah I know right", then "... anyway where were we", each with
  `continues = true`. Each one cancels the decision in flight and starts a new, billed one with a
  worse question. In a busy room the answer never starts, because every line resets the 1.5 s
  clock. The same happens in the follow-up window: "Is that thing talking to you?" from a
  bystander is taken as a question and then extended by "Do you want fries with that".
- Suggested fix: bound it. At most one continuation, only within 1.5 s of the *first* part ending,
  and only when the first part looks unfinished (no terminal punctuation, or ends on a function
  word such as "the", "of", "in"). Never cancel a decision that already has an answer coming for a
  complete question. Scripted test: R-10 row 7 with three bystander lines.

### F-071 [MAJOR] Finishing a queued question cancels the one being answered
- Status: VERIFIED
- Round 3 (48d9a3f): a continuation replaces the queued question; test added and read.
- Commit: 041b3cf   File: app/.../decision/DecisionController.kt (`ask`)
- What goes wrong (traced): A is in flight. B is asked and queued (`pending = B`). B's second half
  arrives within 1.5 s with `continues = true`, so `ask(replaces = true)` runs: it clears
  `pending`, cancels **A**, and starts "B second-half". A is never answered. R-10 row 5.
- Suggested fix: a continuation replaces the question it continues. If that question is the
  pending one, replace `pending`; only cancel the job when the job is that question.

### F-072 [MAJOR] "Thanks, Operator" opens the floor, and can erase the question before it
- Status: VERIFIED
- Round 3 (48d9a3f): reproduced: "Thanks, Operator" is ambient and no longer erases the question before it. Side effect in F-086.
- Commit: 041b3cf   File: core/.../wake/WakeWord.kt (OPENERS contains "thanks"; last address wins)
- What goes wrong (reproduced): "Thanks, Operator." is a bare address: chime, then for 8 s the next
  thing anyone says is the question ("so anyway I told Dana the price" was returned as a
  Question). And "Hey Operator what's the weather. Thanks, Operator." is judged a bare address,
  because the last address wins and nothing follows it: the weather question is dropped.
- Suggested fix: "thanks"/"thank you" before the name is a dismissal, not an opener. A bare
  address as the last sentence must not discard a request found in an earlier one.

### F-073 [MINOR] Smaller items from round 2
- Status: VERIFIED
- Round 3 (48d9a3f): fragments follow up, "stop talking" and "cancel that" dismiss, doubled name stripped, backend no longer re-strips, frames are ignored while a cue sounds, noise discards are counted on screen.
- Commit: 041b3cf
- A follow-up with no question mark and no opener word is ignored (reproduced): "and tomorrow",
  "in Kansas City". Depends on the transcriber adding "?".
- The steadiness test discards speech that holds its level (reproduced): 3 s at +-25 % variation
  gives no clip. Real speech varies more, but the glasses apply gain control and noise
  suppression, so count and show every "discarded as steady" on the diagnostics screen, and put
  it on the plug-in-day list. HW.
- Chimes are kept out of the transcript only by being short. A 160 ms tone is discarded; the same
  tone smeared to 180 ms (9 frames, which Bluetooth and a room will do) is uploaded (reproduced).
  Ignore microphone frames while a cue is playing instead.
- `ModelDecisionEngine.question()` strips the address again from the question the phone already
  cleaned. "Hey Operator, reminder: buy milk" reaches the model as "buy milk" (read from the
  label regex, not run), and a question that itself begins with the word loses it.
- "Hey Operator Operator, what time is it" leaves "Operator, what time is it".
- "Hey Operator, stop talking" and "cancel that" are questions, not dismissals.
- Mute still reaches the conversation through the ViewModel (F-036).


### H. New in round 3 (fffcc3c, da6a74a, 48d9a3f)

### F-080 [MAJOR] A long reply that fails to parse now crashes the request
- Status: VERIFIED
- Round 5 (adf4a6f): hand scan; test with a 6,000-character reply.
- Commit: 48d9a3f   File: backend/.../decision/ModelDecisionEngine.kt (`SPOKEN_FIELD`, about line 524)
- What goes wrong (a sub-review reproduced the regex in a scratch JVM): the salvage pattern
  `"response"\s*:\s*"((?:[^"\\]|\\.)+)"` recurses once per character. It matches at 1,000
  characters and throws `StackOverflowError` at 3,000, even with no closing quote. A long answer cut
  by `max_tokens` is exactly the case it was written for. The error is not an
  `AIProviderException`, so `/decide` is a 500 and the user hears the failure tone instead of the
  apology the old code gave.
- Suggested fix: possessive quantifiers or a hand scan; a test with a 6,000-character reply.

### F-081 [MAJOR] The deadline split can fail a searched question that used to be answered
- Status: VERIFIED
- Round 5 (adf4a6f): a slow first model is joined by the fallback and the first answer wins (`select`). Read. Costs a second call only when the first is slow.
- Commit: 48d9a3f   File: ModelDecisionEngine.kt (`FIRST_MODEL_SHARE = 0.65`)
- What goes wrong (arithmetic on the repo's own measurements, not run): with a fallback
  configured, after a 3 s rewrite the first model gets (15 - 3) x 0.65 = 7.8 s. Searched answers
  were measured up to 8.4 s. It is cancelled at 7.8 s and the fallback gets 4.2 s for the same
  searched question: apology, where the answer used to arrive at about 11.4 s.
- Suggested fix: give the first model everything but a fixed reserve, or fall back only on a fast
  failure.

### F-082 [BLOCKER] Streamed speech stops mid-answer when a network read has an odd number of bytes
- Status: VERIFIED
- Round 5 (adf4a6f): `WholeSamples` holds an odd byte for its other half; tested with 4097, 1, 0, 3 bytes. Read; the unit job in CI runs it. What the real AudioTrack does is no longer in question because it never sees an odd count.
- Commit: 48d9a3f   File: app/.../audio/AndroidStreamingSpeechPlayer.kt:121-127;
  app/.../backend/OperatorBackendClient.kt:381
- What goes wrong (loop traced by me; the AudioTrack return value is HW): speech is 16-bit PCM.
  Now that it is really streamed, `readAvailable` returns whatever has arrived, which can be an odd
  count. The inner loop writes 4096 of 4097 bytes, then asks `AudioTrack.write` for 1 byte. A
  16-bit track cannot take half a sample: it returns 0 (or an error), and
  `if (written <= 0) throw AudioException(...)` ends the answer with the failure tone. If a device
  did accept the byte, every later sample would be misaligned and play as noise. Before streaming
  the body was whole, so every read was even; this is new with the F-037 fix and will be most
  likely at the start of every answer and on slow links.
- Suggested fix: carry a leftover byte between reads and write whole frames only. A JVM test with
  a fake stream that returns 4097, 1, 3 bytes.
- Also here: `stream.close()` exists only in the player's `finally`, so a failure before it
  (output gone, link refused, track not created) leaves the HTTP response and the backend stream
  open for good. And a stalled speech request keeps the microphone closed for up to the 70 s read
  timeout: give speech a first-byte timeout of a few seconds.

### F-083 [MAJOR] A long question can be thrown away as "room noise" (HW)
- Status: VERIFIED
- Round 5 (adf4a6f): reproduced: the 6 s levelled question is kept when a reply is expected or the phone hears the name in it, and still discarded otherwise. Real headset audio stays on the plug-in-day list.
- Commit: 48d9a3f   File: core/.../audio/SpeechSegmenter.kt (`neverDips`, `isSteady`)
- What goes wrong (reproduced on synthetic input; whether real glasses audio looks like this is
  HW): 6 s and 10 s of speech whose gaps between syllables stay at 60 % of the syllable level
  produce no clip at all (`discardedAsNoise = 1`). Bluetooth headsets apply gain control and noise
  suppression that lift exactly those gaps. If the glasses do, any question over four seconds is
  silently dropped and the detector's floor is set to the talker's level.
- Suggested fix: never discard while the conversation is attending or in follow-up; keep the audio
  and upload it when unsure during those windows; put "say a 10-second sentence, counter stays 0"
  on the plug-in-day list. The on-screen counter is a good start.

### F-084 [MAJOR] A token set in `.env` never reaches the app, so every call is refused
- Status: VERIFIED
- Round 5 (adf4a6f): the token in use is always written where the app build reads it. Read.
- Commit: 48d9a3f   File: backend/.../security/AccessGate.kt:86-99; app/build.gradle.kts:48-51; .env.example:100
- What goes wrong (traced): `.env.example` offers `OPERATOR_ACCESS_TOKEN=`. If the owner fills it
  in, the backend uses it and returns before writing `.operator-token`; the app build reads only
  `local.properties`, the build environment or `.operator-token`. The APK ships an empty or stale
  token and every request is 401. Also the backend writes the file beside whichever `.env` it
  loaded, the app reads only the repo root.
- Suggested fix: always write the effective token where the app build reads it. Phase 3 should
  replace the baked-in token with pairing (the start script shows a code or QR, the app stores it).

### F-085 [MAJOR] Requests from the same machine skip the token, and "same machine" can be faked through a forwarder
- Status: VERIFIED
- Round 5 (adf4a6f): no exemption; scripts and CI present the token.
- Commit: 48d9a3f   File: AccessGate.kt:34
- What goes wrong (logic traced): a loopback peer with no `Origin` and `Host: localhost` needs no
  token. `Host` is chosen by the caller. Behind `adb reverse`, an SSH or tunnel forward, or a
  Windows port proxy, every remote caller arrives as 127.0.0.1. ADR-055 says remote use needs an
  encrypted path first, which is such a tunnel, so the first step toward R-50 removes the lock.
- Suggested fix: no exemption; give the local scripts the token.

### F-086 [MINOR] Smaller items from round 3
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: "Hey Operator, who won." then "The Chiefs game last night." 0.4 s later is a question "who won." and room talk; "It starts at 7 p.m. It ends at nine. Bring a coat. Doors open early." counts as three sentences and the two-sentence cut returns three. HW: speak during the tones; is the first word lost.
- Round 5 (adf4a6f): most items done. Open: a split question whose second half starts a new sentence, "7 p.m. It", cue clipping.
- Commit: 48d9a3f
- "Thanks Operator, what about tomorrow?" is no longer addressed (read; the follow-up window may
  rescue it). "There operator goes again" is addressed (reproduced).
- A split question whose second half starts a new sentence is cut: "Hey Operator, who won." /
  "The Chiefs game last night." answers "who won" (reproduced).
- A four-sentence answer containing "7 p.m. It ..." is not shortened (reproduced); a reply with
  newlines is still cut mid-abbreviation ("Sure.\nHere it is.\nDr."), and "Sept.", "Jan.",
  "Gov.", "Ph.D." are not in the list.
- A push-to-talk or ambient decision in flight is not cancelled by mute; unmute quickly and it
  speaks about the pre-mute transcript.
- The notification says "muted" with a dead UNMUTE in mode OFF.
- `EmbeddingProvider` still puts a body excerpt in one exception message; retrieval still
  swallows cancellation.
- A typo in any of four on/off settings now stops the backend at startup. Intended; say so in the
  README and in the start script's output.
- While a cue sounds, about 250 ms of microphone frames are dropped; if the user is already
  talking that clips a word. HW.

### F-087 [MAJOR] New tests that do not prove the new behaviour
- Status: OPEN
- Round 22 stock-take (079ddab): the route walk, the 13 s cap and the zero-retention bodies are caught now. Not caught: the transcription filter; the loss counter; `reopen()` made a no-op. No tests for `TranscriptionService`, the container wiring beyond the emulator test, `CuePlayer`, the speech player, `CommunicationLink`.
- Round 5 (adf4a6f): the route-walk test and tests for the cap, counter, stop-twice, deadline and headset return are in. Open: `TranscriptionService`, container wiring, `CuePlayer`, `CommunicationLink`, the transcription filter.
- Commit: 48d9a3f
- Access gate: every route test uses `openModule`, which disables the gate. Only `GET /memory` is
  ever shown to be refused; `/decide`, `/transcribe`, `/look`, `/tts/synthesize`, `/ai/respond`,
  `/feedback`, `/usage` and the memory writes are not. `AccessGateTest."strangers are refused"`
  runs from a loopback test host, so the loopback condition can be deleted with it green. No test
  has a LAN peer sending `Host: localhost`.
- The 13 s upload cap, the loss counter, the `catch (Exception)` widening, the counted link, the
  "speech stays busy until the player lets go" change, `reopen()`, the order of deliveries across
  a pause, the answer deadline, the transcription filter, and the zero-retention request bodies
  can each be deleted or reverted with every test green.
- `InvitedSearchTest."thinking aloud does not"` uses one string containing three of the patterns
  at once. `ConversationPolicyTest."abbreviations are not sentence ends"` asserts only
  `shouldSpeak` on the ambient path. `PromptLibraryTest` finds the prompt on the filesystem, not
  the classpath the fix added.
- Still no tests at all: `TranscriptionService`, the container wiring, `CuePlayer`,
  `AndroidStreamingSpeechPlayer`, `CommunicationLink`.
- Suggested fix: one table-driven test that every route refuses without the token (through the
  real module), and a failing-without-the-fix test for each line above.


### I. New in round 4 (b3a234f, 922af55, 9dcaaa0, eb20724): Phases 2 and 3

### F-090 [BLOCKER] The first START switches on "comment on the room", which sends every sentence in the room and turns the name gate off
- Status: VERIFIED
- Round 5 (adf4a6f): first START is STANDBY with volunteering off; the emulator test asserts it and the readiness line says nothing leaves the phone. Read.
- Commit: eb20724   File: app/.../di/OperatorContainer.kt (`prepareToStart`: `ambient.setEnabled(settings.volunteers ?: true)`,
  `stateManager.activate()`); core/.../wake/NameGate.kt (`hearsEverything`)
- What goes wrong (traced; the emulator test asserts ACTIVE after START): ADR-056 is headed
  "Nothing leaves the phone until it hears the name". On a fresh install START sets mode ACTIVE and
  Active Operator on, so `NameGate.admits` returns true for everything: every utterance from
  anyone near the user is uploaded and transcribed, and Operator may speak up unasked in the
  mode its own comment describes as the one that "will talk over a room containing other people"
  and costs most. The private path only exists for a user who finds the Active Operator chip in
  the Decision panel and turns it off. The owner asked for an assistant that is "respectful of
  privacy" and knows "when to stay silent"; R-43 sets the default to "Only when asked".
- Suggested fix: `settings.volunteers ?: false`, and a first-START mode that does not volunteer.
  Speaking up unasked is a choice the user makes once, in plain words, knowing it sends the room.
  The readiness line should say which of the two is happening.

### F-091 [MAJOR] Two name detectors must both succeed, so misses multiply
- Status: VERIFIED
- Round 5 (adf4a6f): reproduced: with the phone's verdict, "Hey operate her, what's the weather" is a question and "Hey Oprah Tor." opens the floor; without it both are ambient. It also accepts "Opera tonight, is it any good?" when the spotter misfires, which is a fair trade.
- Commit: eb20724   File: core/.../wake/NameGate.kt; core/.../conversation/ConversationTracker.kt
- What goes wrong (traced; rates are the build agent's own synthetic numbers): an utterance is
  answered only if the on-phone spotter hears the name (78/80 at Bluetooth quality, 75/80 in
  noise) **and** the transcriber then writes something `WakeWord` accepts. When the spotter is
  right and the transcript says "Hey operate her, what's the weather", the clip is uploaded and
  judged ambient: silence, after the phone itself heard the name. When the spotter misses, the
  user gets nothing at all, not even a count they would see.
- Suggested fix: carry "the phone heard the name in this clip" with the utterance and let the
  tracker treat it as addressed when the transcript has no name (strip the first few words up to
  the mangled name, or send as is). Log both detectors' verdicts per utterance on the diagnostics
  screen so plug-in day can measure each.

### F-092 [MAJOR] The spotter only runs after the sentence has ended, so the chime is no faster
- Status: VERIFIED
- Round 13 (ede8a4b): frames now go to one long-lived spotter as they are captured, and a bare name with a pause chimes about 240 ms after the last loud frame (logic run off the phone; real latency is HW). A one-breath question gets no chime, by a stated decision (ADR-066). What is left is in F-241.
- Commit: eb20724   File: app/.../wake/OnDeviceNameSpotter.kt (`hears(clip)`); ListenController (`admits`)
- What goes wrong (traced): the model is a streaming one but is fed the finished clip, after the
  700 ms pause. The acknowledgement still waits for upload and transcription, so "Hey Operator"
  followed by a pause gets its chime 2 s or more later. R-31/R-32 ask for a chime within 300 ms of
  the name. Not a regression, but the main benefit of having the model on the phone is unused.
- Suggested fix: feed frames to one long-lived stream as they are captured; on a hit, chime at
  once and open the gate. Keep the per-clip check as the fallback.

### F-093 [MINOR] Smaller items from round 4
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: the name model is awaited with `runBlocking` from the listening job on the main thread, so START during loading freezes the screen until it is in (HW: cold start, tap at once); no source is given for the keyword model's licence; `moveInto` copies active memories only and says so nowhere; the README does not say a first build needs the network.
- Round 5 (adf4a6f): START panel now says when the phone cannot spot the name. Open: loading off the main thread, the model licence source, `moveInto` links, README note.
- Commit: eb20724
- If the model cannot load, everything is uploaded as before. That is a privacy downgrade the
  user should see on the START panel, not only in a diagnostics row.
- `OnDeviceNameSpotter.load` builds the model during container construction, on the main thread
  inside `Application.onCreate`. HW for how long it takes; move it off the main thread.
- The model's licence: sherpa-onnx is Apache 2.0. I could not confirm from here that the
  GigaSpeech-trained keyword model carries the same terms (the corpus has its own). Fine for
  personal use; record the source of the "Apache 2.0" statement in ADR-056.
- "This phone is not paired. Install the app again from your computer." is the only way to pair
  (the token is compiled in). See F-084; pairing by code or QR belongs in Phase 8.
- `MemoryFile.moveInto` drops links to people and projects and inactive memories when a database
  appears. Say so where the user will see it, or carry them.
- The app build now downloads two release files from GitHub. Checksums are pinned, which is
  right; note in the README that a first build needs the network.
- b3a234f failed CI and was fixed by 9dcaaa0; fine, noted only because intermediate commits are
  not proven.


### J. New in round 6 (e0aedd7): Phase 4, weather and search

### F-100 [BLOCKER] Words that are not a place are sent to a third-party geocoder
- Status: VERIFIED
- Round 7 (9a25a8e): no geocoder any more. A sub-review compiled the real `Places`, `WeatherQuestion` and the engine gate from this commit and ran them against the bundled list: only `api.weather.gov` is called, with coordinates of a town centroid; "do I need a jacket for Sarah's funeral" sends nothing but the home town's position. Bystander lines do not choose the place. Say in ADR-058 and `.env.example` outright that the home town's position is what is sent on a place-less question.
- Commit: e0aedd7   File: backend/.../weather/WeatherQuestion.kt:28-31,52-53; weather/WeatherService.kt:87;
  decision/ModelDecisionEngine.kt (`lastPlace`)
- What goes wrong (a sub-review replayed the commit's exact patterns in a scratch JVM; I re-read
  the patterns and agree): `PLACE` takes up to 60 characters of anything after in/for/at/near/
  around, filtered only on its first word, and sends it as `name=` to Open-Meteo.
  "do I need a jacket for Sarah's funeral" sends "Sarah's funeral". "what's the weather forecast
  for Dave's chemo appointment" sends "Dave's chemo appointment". The follow-up "what about Dave's
  surgery" sends "Dave's surgery". `lastPlace` also reads the previous four transcript lines,
  which include other people. This is on by default, is outside the zero-retention setting, and
  still runs with web search switched off. ADR-058 and `.env.example` say only a town leaves.
- Suggested fix: send only what looks like a place (at most four words, no possessive, not a
  common noun; better, a bundled US gazetteer and no geocoder at all), never from a bystander's
  line, and put the feature behind the same switch as search. Correct the ADR.

### F-101 [MAJOR] The forecast is often for the wrong town
- Status: VERIFIED
- Round 11 (eb82016): as F-120.
- Round 9 (8bb67d7): see F-120 and F-150.
- Round 7 (9a25a8e): each example I gave now behaves, but the ranking that replaced it is wrong the other way: see F-120.
- Commit: e0aedd7   File: WeatherService.kt:87-90; WeatherQuestion.kt:28,33-36,45-46
- What goes wrong (replayed by the sub-review):
  - The geocoder is restricted to the US, so "what's the weather in Paris" (or London, Rome,
    Dublin) answers for the US town of that name, and because a report exists, search is off.
  - The largest town of a name always wins and a spoken state is never compared: from Salina,
    "weather in Abilene" is Texas, "Minneapolis" is Minnesota, "Manhattan" is New York, and with
    the test's own data "Salina Utah" returns Salina, Kansas.
  - "<weather> for <time> in <place>" loses the place: "what's the forecast for the weekend in
    Denver", "the weather for tomorrow in Kansas City", "for Friday in Wichita" all return no
    place, so with a home location set the user is given Salina's forecast.
  - Non-places become places: "near me" gives "me", "at home" gives "home" (a real town), "at
    noon", "in two hours", "for Christmas" (a real town), "in west virginia" is split into city
    "west", state "Virginia".
  - A bystander's "I heard the weather in Phoenix is brutal" decides the place of the user's next
    "will it rain tomorrow".
- Suggested fix: geocode without a country filter and use the weather service only when the best
  match is in the US; filter on the state when one was said, else prefer nearest to home; stop the
  place at in/near/at; a proper not-a-place list; say the state when the town resolved is not in
  the user's state, so a wrong town is at least heard.

### F-102 [MAJOR] What counts as a weather question is wrong in both directions
- Status: VERIFIED
- Round 9 (8bb67d7): closed with F-121; what remains is in F-151 and F-152.
- Round 7 (9a25a8e): all my false positives and false negatives now behave, Operator's lines no longer choose the topic, and the model keeps its search escape. New misses from the exclusion list, and "which town?" cannot be answered: see F-121. The decline (no forecast on the searched retry) is accepted.
- Commit: e0aedd7   File: WeatherQuestion.kt:11-17; backend/.../ai/NeedsCurrentInformation.kt:43-50;
  ModelDecisionEngine.kt:178,204,254; ai/PersonalQuestion.kt
- What goes wrong (replayed):
  - Taken as weather, which also switches off search and the model's own request for one: "will
    the Storm win tonight", "is the storm playing tonight", "how did they weather the storm", "my
    wife is feeling under the weather", "what's an umbrella policy", "how hot is it on the sun";
    and after any weather exchange, "what about the Chiefs", "why", "really", "are you sure".
  - Recognised by neither the forecast nor the search list: "what's the temperature", "is it
    cold outside", "is it sunny out", "what's it like outside", "will it be hot tomorrow",
    "should I bring a coat", "when will the rain stop", "is there a tornado warning", "what's the
    humidity". The only route left is the model asking for a search, and that retry skips the
    forecast.
  - "what about tomorrow" loses the official forecast whenever Operator's own answer contained
    "today", "tonight" or "now", because that line becomes the topic. The test uses "Operator:
    Showers."
  - `PersonalQuestion` blocks world questions from search: "do you remember who won the Chiefs
    game last night", "remind me who won the Super Bowl". And with no home location set, "is it
    going to rain on my daughter's game tonight" now gets no forecast, no search and no offer of
    one, where it used to be searched.
- Suggested fix: keep the model's "this is not what was asked, search instead" escape when a
  report is attached; add temperature/cold/hot/sunny/freeze/humidity/wind/tornado shapes; skip
  Operator's own lines when choosing the topic; let the searched retry try the forecast first.

### F-103 [MAJOR] Timing: stale labels from the cache, a slow hourly call discards a good forecast, and the searched retry has what is left
- Status: VERIFIED
- Round 7 (9a25a8e): periods are cached and named per request; the midnight test really moves the clock across midnight on a cached entry. The reason code is matched loosely and a searched look is not repeated. Two timing leftovers moved to F-122.
- Commit: e0aedd7   File: WeatherService.kt:70,101-108,115; ModelDecisionEngine.kt:116-124,264
- What goes wrong (traced by the sub-review):
  - The cache keeps rendered text. "What's the weather in Salina" at 23:55 Thursday, then "and
    tomorrow?" at 00:03 Friday: the cached text says "Tomorrow (Friday)" while the prompt says it
    is Friday. This is the "wrong day at night" bug the phase exists to remove, within ten minutes
    of midnight, 06:00 and 18:00.
  - The hourly call is "worth having, not worth failing for", but it is awaited inside the 4 s
    budget; a slow one times the whole lookup out and the forecast already in hand is thrown away.
  - The model-requested search shares the first attempt's clock. If the first attempt took more
    than about 6 s, the searched retry cannot finish and the user gets the apology. The reason
    code is matched exactly, so "needs_search" is plain silence; and an already-searched first
    attempt that asks again is paid for twice.
- Suggested fix: cache the periods and render per request; a short separate wait for hourly; cap
  the first attempt when a search may follow; compare the reason code case-insensitively and only
  retry when the first attempt was unsearched.

### F-104 [MINOR] Smaller items from round 6
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: the system block says "Trigger: DIRECT_REQUEST" while the user turn and the prompt say DIRECT_ADDRESS.
- Round 7 (9a25a8e): most items fixed. Open: `Trigger: DIRECT_REQUEST` in the context block. "Sir" left for the owner.
- Commit: e0aedd7
- Prompt v2: it never mentions the "ask for a search" signal that the user turn introduces, and
  "silence is a failure to answer" pulls against it; "Do not repeat" Operator's lines contradicts
  the deliberate allowance for "what did you say?"; the context block prints `Trigger:
  DIRECT_REQUEST` while the user turn and the prompt say DIRECT_ADDRESS; the only speak example
  contains a joke and is shown at wit OFF; "never a link" sits only under live data; "Sir" still
  assumes the user's gender; the live-data path lacks the "late in the evening, today's weather
  is tonight's" line the search path has.
- JSON mode: one unrelated 400/404/422 followed by a successful retry marks the model as refusing
  JSON until restart.
- `config.redacted()` does not show whether official weather is on, against its own rule that
  settings which change what leaves the machine are visible.
- Unknown places are geocoded again on every question; the place cache stops at 50 and never
  evicts.
- HW/live: whether the geocoder accepts "Salina, Kansas" (the documented home format) at all is
  unknown; if it matches on name only, every no-place weather question falls back to search. One
  live call settles it; ask the owner before making it.

### F-105 [MAJOR] The new tests pass with the behaviour removed
- Status: VERIFIED
- Round 7 (9a25a8e): a test loads the shipped prompt; fixtures have detailed text, an ended period and a moving clock. What is still unproven is listed in F-123.
- Commit: e0aedd7
- No test loads the shipped `operator-decision-v2.txt`; every decision test writes a one-line
  stub. Empty the shipped file and everything is green.
- `WeatherTest`: every fixture has an empty `detailedForecast`, so the text real data produces is
  never seen; no fixture period has ended, so the "still to come" filters can be deleted; the
  clock is fixed, so cache expiry and rendering across midnight are untested; the mock returns
  Salina for any query, so place handling in follow-ups is unproven; the "Paris" case uses an
  empty geocoder reply, which is not what a US-only geocoder returns.
- `LookingUpTest`: all four "personal" inputs are in the never-search set, so the "memory first"
  term can be deleted; no retrieval is wired, so memory being consulted is never observed; the
  follow-up test uses "Operator: Showers." (see F-102).
- Suggested fix: as F-087. A test that loads the shipped prompt and checks its required sections.


### K. New in round 7 (77e1539, a4fe47e): Phase 5, the camera

### F-110 [BLOCKER] The camera takes a photo for sentences that never asked it to look, including other people's
- Status: VERIFIED
- Round 8 (b216a7d): reproduced: every false trigger I and the sub-review listed is now rejected ("what does the fox say", "remind me to read this later", "what do you see in this stock", ...), and the missed ones are now caught ("what's that building", "how much is this", "is this milk expired"). Traced: a follow-up without the name, the remote, ambient and typed paths cannot reach the camera. One window remains by design: for 8 s after a bare "Hey Operator", the next thing anyone says is the question, camera included. Accepted; it is the price of the pause. The line that enforces all this has no test (F-133).
- Commit: 9a25a8e   File: core/.../camera/LookQuestion.kt:11-19; core/.../conversation/ConversationTracker.kt (follow-up window);
  app/.../decision/DecisionController.kt:139 (`Looker` runs first)
- What goes wrong:
  - (reproduced by me) `LookQuestion.judge` is true for "look at that!", "what's that", "what do
    you see in him", "read that back to me", "what does the fox say". A sub-review replayed many
    more: "what does the weather say", "what does the forecast say", "what does the doctor say",
    "remember that I need to read this", "remind me to read this later", "what are we looking at
    for dinner", "what do you see in this stock", "can you see that being a problem", "look at
    these numbers", "what kind of music is this".
  - (traced) for 8 s after any answer, a line from anyone that sounds like a request is a
    question. A bystander or a television saying "Look at that!" or "What's that?" in that window
    takes a photo and uploads it. Nothing checks who spoke or that the name was said.
  - `Looker` runs before every other route, so the real request (a reminder, the forecast, "what
    did you say") is never answered; the user gets a description of the room.
- Suggested fix: a photo only for a question that carries the name (in the text, or heard by the
  phone), never from the follow-up window alone. Anchor every pattern to the whole utterance and
  limit "what does the X say" to things that are seen (sign, label, menu, screen, page). Try
  memory commands, time, and weather before the camera. A distinct sound when a photo is taken.

### F-111 [BLOCKER] The people filter passes names, appearance, race, health and other people's documents
- Status: VERIFIED
- Round 8 (b216a7d): reproduced with the real class: every name, appearance, health, and private-paper sentence from round 7 is now refused or replaced, including single names ("That's Beyonce.") and lower case; non-English replies are refused; `asksWho` refuses every person question I tried. It now errs the other way in a few places (F-133), which is the right way to err.
- Commit: 9a25a8e   File: core/.../camera/SceneDescription.kt:46-67 (`ASKS_WHO`, `ABOUT_SOMEONE`, `PERSONAL`)
- What goes wrong (reproduced by me with the real class; the longer lists are from the sub-review's
  replay): `review` returns these unchanged, so they are spoken:
  - Names: "That's Taylor Swift on stage.", "The photo shows Barack Obama", "It looks like Tom
    Hanks holding a coffee.", "Your friend Dave is waving.", "The singer is Adele."
  - Appearance, race, health, mood: "The person looks Hispanic.", "Someone in a wheelchair.", "A
    woman who appears to be crying.", "A man in a red jacket and jeans is walking toward you.",
    "A Muslim woman in a hijab.", "A pregnant woman.", "The man looks homeless."
  - Other people's papers and screens: "The name tag reads Sarah Johnson, Manager.", "It's a
    driver's licence for John Smith, born 1980, address 12 Oak St.", "A prescription bottle for
    Robert King, oxycodone 10 mg.", "The envelope is addressed to Maria Lopez at 44 Pine Road.",
    "The screen shows a text from Mom: call me, it's about your test results."
  - Any reply not in English passes whole.
  And `asksWho` is false for "whos this guy", "is that Dave", "which actor is this", "tell me
  about the man in front of me", "is she pregnant", "what's her ethnicity", "take a picture and
  tell me who it is", so the photo is taken and the question goes to the model as asked.
  How often a live model says these despite the prompt is unmeasured; reading a name tag or a
  caption when asked to "read this" is what a vision model does.
- Suggested fix: a word list cannot carry this rule. Turn it round: on the question, refuse any
  look that mentions a person or a pronoun for one. On the reply, drop every sentence that
  mentions a person unless it matches a short allowed shape ("there are two people at the
  counter"), and any sentence after it that opens with he/she/they. Decide, and write down,
  whether "read this" may read papers and screens that are not the user's; if not, refuse badges,
  IDs, mail, prescriptions and messages by what the reply contains (name-like tokens after
  "reads", "addressed to", "for", "from"). Force English in the vision prompt. Apply `review` on
  the phone as well, to the words actually spoken. Add every sentence above as a test.

### F-112 [MAJOR] What the camera saw is kept and sent on
- Status: VERIFIED
- Round 8 (b216a7d): the look is a placeholder in the transcript, cannot be rated, and the vision call always carries `data_collection: deny` (read; no test reads the request body).
- Commit: 9a25a8e   File: app/.../decision/DecisionController.kt:201-243; backend/.../feedback/PostgresFeedbackStore.kt:39-47
- What goes wrong (traced by the sub-review): the spoken description is added to the rolling
  transcript, so it is sent with every later question for the life of the window. If the user
  taps a rating on it, the description is written to the feedback table, and a "didn't want" is
  pasted into future prompts. ADR-059 says only the description survives and is never stored.
  With zero-retention off (the default) the image goes to the model provider with no preference.
- Suggested fix: record a look in the transcript as a placeholder, not its words; store no comment
  text for a rated look; say in ADR-059 what does leave and where it rests.

### F-113 [MAJOR] Looking fails badly: wrong fallback line, misleading remainders, no deadline, photos taken when looking cannot work
- Status: VERIFIED
- Round 9 (4543a6c): closed through F-132.
- Round 8 (b216a7d): fallback lines are separate and honest, a dropped sentence is admitted ("There's more, but it may be about a person, so I left it out."), the budget is charged after the photo, and the phone asks first whether looking can work. Left: F-132. The decline (no text-model answer when there are no glasses) is accepted.
- Commit: 9a25a8e   File: SceneDescription.kt:44,78-80; app/.../decision/Looker.kt:29-40;
  glasses-meta/.../GlassesCamera.kt:30-59; backend/.../camera/VisionRoutes.kt:62-82
- What goes wrong (first two reproduced by me, the rest traced by the sub-review):
  - "There's someone there, and I don't describe people." is said with nobody there: "A statue of
    an old man on a horse.", "A white van and an old man page printed out.", and for any reply
    with a phone number, e-mail or long number in it, or the word "they" ("They are tall
    bookshelves.").
  - Dropping a sentence changes the meaning of what is left: "It is safe to cross. A man wearing a
    helmet is cycling toward you fast." is spoken as "It is safe to cross." "Mr. Jones is a tall
    man wearing a hat." is spoken as "Mr."
  - One look can take about 90 s (3 + 10 + 10 + 10 s on the glasses, then up to 60 s for the
    model) behind a single tone; `/decide` has a 15 s budget and this has none.
  - The look budget is charged before the photo, so a failed capture followed by a retry gets
    "Give me a few seconds before I look again", and ten failures use up five minutes of looks.
    A second utterance within 1.5 s cancels a capture in progress ("Operator, what is that?" ends
    on "that", which counts as unfinished).
  - With no vision model configured (the shipped default) the photo is still taken and uploaded,
    then a wordless tone. With no glasses, any look-shaped sentence now answers "I can't reach the
    camera", where it used to be answered in words.
- Suggested fix: separate fallback lines for people and for personal data; replace a dropped
  sentence with "There is a person there." rather than nothing; one deadline of about 15 s with a
  spoken excuse; charge the budget after a photo is taken; check that looking can work (model
  configured, glasses present, registered) before taking a photo, and otherwise let the question
  go to the text model.

### F-114 [MINOR] Smaller camera items, and what only the glasses can answer
- Status: OPEN
- Round 22 stock-take (079ddab): the look questions are fixed. Left: the mock kit is in every build and the only build that works shows the MOCK buttons; `MetaCapabilities` claims background operation the manifest does not declare; `META_GLASSES.md` says the camera is not wired; `/look` trusts the content type and has no rate of its own. HW rows: camera against the Bluetooth microphone and speaker; how long the capture light stays on; phone pocketed, screen off; a label and a menu; ENABLE KIT with real glasses paired.
- Commit: 9a25a8e
- MOCK buttons and the mock device kit still ship in every build (F-052).
- `MetaCapabilities` says background operation is supported; the manifest declares only a
  microphone service. docs/META_GLASSES.md still says the camera is not wired and the toolkit is
  0.9.0.
- `/look` trusts the Content-Type header, has no rate limit of its own, and the question travels
  in the URL.
- `TakePhotoTest` runs in the emulator job, but its reports are not uploaded, and it proves the
  mock's shape, not the glasses.
- Missed look questions (answered by the text model, which cannot see): "what's that building",
  "how much is this", "is this milk expired", "describe what you see", "what's on this menu".
- HW: whether starting the camera interrupts the Bluetooth microphone or speaker; how long the
  capture light stays on; whether a capture works with the phone pocketed and the screen off;
  whether the toolkit writes frames to disk or sends its own telemetry; whether the 1.2.0 calls
  exist in the shapes used (nothing here can check that); legibility at the chosen resolution.

### F-115 [MAJOR] The camera tests pass with the rules removed
- Status: VERIFIED
- Round 22 stock-take (079ddab): closed. The camera rule is pinned: letting an un-named or by-ear question use the camera fails a unit test and the exchange suite (three breakages tried); its leftover is F-133.
- Round 8 (b216a7d): the sentences are tests now. Left: see F-133.
- Commit: 9a25a8e
- `LookingRulesTest` has no negative case for any sentence in F-110 and one sentence each for the
  e-mail and phone patterns (in the same sentence, so either can be deleted). Most of the word
  lists are unexercised.
- `LookerTest` does not assert that an ambient request, the remote, or an un-named follow-up
  cannot reach the camera, and the policy's `cameraPermissionGranted = true, glassesReady = true`
  are hard-coded.
- `LookRouteTest` runs without the access gate and guards `review` with one sentence.
- Suggested fix: the sentences in F-110 and F-111 as table tests; a test that only a named
  question can reach `Looker`.


### L. Round 7, part 2 (9a25a8e): the weather fix re-checked

### F-120 [MAJOR] A small town nearby beats a famous city, and foreign cities resolve to a village in the home state
- Status: VERIFIED
- Round 11 (eb82016): no wrong named town in 1,264 runs; what is left is F-170.
- Round 9 (8bb67d7): every case I listed is fixed (run from eight homes against the real code): famous cities win, foreign capitals are searched, here/outside/home mean home, the home setting needs its state. The same class of error remains in new places: F-150.
- Commit: 9a25a8e   File: backend/.../weather/Places.kt:140-185
- What goes wrong (a sub-review ran the real `Places` from this commit against the bundled list):
  - Ranking is population over distance squared. From Salina: "weather in Miami" is Miami,
    Oklahoma; "Savannah" is Savannah, Missouri; "Juneau" is Juneau, Wisconsin. From Chicago:
    "Phoenix" is Phoenix, Illinois (1,958 people). From Columbus: "Baltimore", "Portland",
    "Anchorage" and "Reno" are villages in Ohio, Indiana and Kentucky. Between 11 and 22 US cities
    over 100,000 lose to a town a tenth their size, depending on where home is. Lower-case "miami"
    is searched instead, so the answer depends on capitalisation.
  - The home-state exemption overrides the "probably abroad" check. Home Los Angeles: "London" is
    London, California. Home Dallas: "Paris", "Dublin", "Athens" are in Texas. Home Columbus:
    London, Dublin, Cairo, Berlin, Toronto and Lima are in Ohio. With any home: Nice, Belfast,
    Geneva, Florence, Venice, Vancouver, and the countries Jordan, Lebanon, Cuba, Peru and Panama
    resolve to US towns.
  - Non-places are towns: "is it going to rain at Victory Field" is Victory, New York; "at Union
    Station" is Union, Missouri; "weather in Jackson Hole" is Jackson, Mississippi; "is it too hot
    for reading outside" is Reading, Pennsylvania; "do I need a jacket for Jackson" (a person) is
    Jackson, Mississippi.
  - Real places are ignored and home is used: "weather in Independence, Missouri", "Normal,
    Illinois", "Surprise, Arizona", and anything after "in the" ("the Kansas City area", "the Bay
    Area", "the UK").
  - "what's the weather in Denver", then "is it raining here" or "is it cold outside": Denver.
  - The home setting itself: "Abilene, Ks" resolves to Abilene, Texas and "Manhattan, Ks" to New
    York, with no warning and nothing showing which town was chosen.
- Suggested fix: the near town wins only when it is actually near (about 150 km) or the far one
  is not much larger; otherwise the largest. Drop the home-state exemption beyond that radius.
  Reject a match followed by Park, Field, Station, Stadium, Hole, County, day, game. Treat
  here/outside/home as home and stop inheriting. Accept state codes in any case for the home
  setting, require a state there, and show the resolved town at startup and in Diagnostics.
  Always say the town and state in the spoken answer when the town was named by the user, so a
  wrong match is heard. Each example above as a test, from at least three different homes.

### F-121 [MAJOR] Common weather phrasings are now excluded, and "which town?" cannot be answered
- Status: VERIFIED
- Round 9 (8bb67d7): all fifteen phrasings are recognised, and "Salina", "in Salina", "Salina, Kansas", "I'm in Salina" answer "which town?". The short-reply rule that makes that work is far wider than needed: F-151. More missed phrasings are listed in F-152.
- Commit: 9a25a8e   File: weather/WeatherQuestion.kt:31-33; decision/ModelDecisionEngine.kt:181,437-446; ai/FollowUp.kt
- What goes wrong (run against the real code by the sub-review):
  - The new exclusion list rejects "what's the weather this weekend", "this week", "this
    afternoon", "how's the weather this morning", "give me the weather report", "is it going to
    rain in my area", "will the sun come out tomorrow", and place names containing sun, moon,
    bath, jupiter ("weather in Sun Valley", "Jupiter, Florida"). These fall to web search, the
    path that misnamed days.
  - Still missed everywhere: "what's the high for tomorrow", "are we getting snow", "what's the
    wind like", "what's the temp", "what's tomorrow looking like", "is it going to be a nice day".
  - With no home set, "will it rain tomorrow" makes Operator ask which town. The answers
    "Salina", "in Salina", "Salina, Kansas", "I'm in Salina" fetch nothing; only "and Salina" or
    "what about Salina" work. A home setting the list does not recognise ("Gypsum, KS",
    "Independence, MO", any non-US town) has the same effect on every weather question, and the
    search escape is closed for them.
- Suggested fix: drop the/this/that from the exclusion; require "on the" or "of the" before
  sun/moon; exempt "my area/town"; when Operator just asked which town and the reply is a town,
  run the earlier question for it; keep search open when there is no town.

### F-122 [MAJOR] Weather alerts are cut off in the order they arrive, and the answer budget is shorter for everyone
- Status: VERIFIED
- Round 11 (eb82016): through F-152.
- Round 9 (8bb67d7): alerts are sorted, de-duplicated, stripped of tests and cancellations, and counted. The timing got worse, not better: F-152.
- Commit: 9a25a8e   File: weather/WeatherService.kt:70,83,92-99,129-132; ModelDecisionEngine.kt:263,279,284
- What goes wrong (read; the alert service's ordering and defaults are unknown offline):
  - Alerts are the first four in the order returned, with no sort by severity, no removal of
    duplicates, no "and more", and no filter on test or cancelled messages or on kind. In an
    outbreak a Tornado Warning can be the one cut, and an air-quality notice is "worth saying
    first". They are said on every weather answer for the life of a multi-day watch, against the
    prompt's three-sentence rule. On a cached forecast the alert check gets 0.8 s even when the
    question is "is there a tornado warning".
  - Because the model may ask for a search on almost every direct question, the first look now
    gets about 10 s of the 15. An answer arriving at 11-15 s, which used to be spoken, is now an
    apology with 5 s unused; and when a search is asked for at 9 s there are 6 s left for a
    rewrite and a searched answer measured at up to 8.4 s.
  - A forecast already received is still thrown away if the hourly and alert calls both hang past
    the 4 s cap. A missing or malformed place list is a 500 on every weather question.
- Suggested fix: sort by severity, dedupe by event, say first only what is severe and imminent,
  add a count, wait longer when warnings are what was asked; let a slow first look run into the
  reserve when no search was requested; cache the forecast as soon as it arrives; catch a bad
  place list and fall back to search.

### F-123 [MINOR] Smaller weather items and unproven lines
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: the place list has 171 rows under 500 people and 321 repeated name-and-state pairs, no Gypsum, Kansas, no Puerto Rico; three lines pass untested (the outer lookup timeout, the 5 s search reserve, the search-off switch). HW (live, with the owner's yes): one real weather question.
- Round 9 (8bb67d7): credit is in the README; same-state repeats are dropped at load (no test sees it). Open as listed in the reply.
- Commit: 9a25a8e
- The place list: 171 US rows under 500 people, 321 duplicate name-and-state pairs, 38 names the
  matcher can never match, and towns under 500 near home are absent (Gypsum, Kansas). Puerto Rico
  is dropped. GeoNames is credited in the file header, a code comment and the ADR; add a NOTICE
  or README credit with the licence and a note that the data was filtered, and pin the version
  the script uses.
- "is the weather in Miami OK" is Miami, Oklahoma. "Ontario, California" and "Nevada, Missouri"
  are searched, not forecast.
- Can be deleted with every test green: the lower-case small-town rule, the abroad check's three
  conditions (tested only from Salina), the "searched look is never repeated" guard, the kept
  memories, the 5 s reserve, the web-search-off switch for weather, alert order and the cap of
  four, the outer 4 s timeout. `WeatherTest."only the town's position is sent"` cannot fail for
  speech, because the function takes a town. The "Denver?" follow-up passes at unit level on a
  path the engine cannot reach.
- Live, ask the owner first: whether the weather service accepts the User-Agent without contact
  details; its real response times against the 4 s and 0.8 s caps; whether the transcriber
  capitalises town names, which changes the result.


### M. New in round 8 (82127df spending limit, b216a7d camera)

### F-130 [MAJOR] At the spending limit, "Hey Operator" can meet an hour of silence
- Status: VERIFIED
- Round 9 (4543a6c): on a phone with the name spotter: each line has its own clock, a refused clip the phone heard the name in (or a reply) gets the limit line every time, 15 s apart at most, and a failed button press sounds. Lowered to MAJOR for what is left, which is the phone without a spotter: F-140.
- Commit: b216a7d   File: app/.../di/OperatorContainer.kt:188-195 (`onNotHeard`); app/.../decision/DecisionController.kt:163
- What goes wrong (traced by the sub-review): at the limit the backend refuses transcription, so
  nothing said is ever written down and the only feedback is `onNotHeard`. When the name gate is
  not guarding (the user turned on speaking up unasked, or the phone cannot run the name spotter),
  the "I've reached today's spending limit" line is said once, triggered by whatever is said next
  in the room, and then nothing for one hour: "Hey Operator, what time is it" gets no words and no
  tone. The hour is one shared timer, so turning volunteering off within it also silences "I
  can't reach your computer". Push-to-talk and COMMENT NOW at the limit are refused with no sound
  at all, because the cue is keyed on having a question.
- Suggested fix: a separate timer for the spending line; when the phone itself heard the name in
  the refused clip, always say it (15 s repeat at most); cue on any asked-for trigger. Better:
  F-131's first point, so the limit never takes hearing away.

### F-131 [MAJOR] The spending limit cuts hearing first, is not a cap, and its warning can be spent unheard
- Status: VERIFIED
- Round 10 (174aa0a): through F-140.
- Round 9 (4543a6c): real: an order of sacrifice (room at 60 %, search and looking at 85 %, named questions at 100 %, speech at 125 %), reservations while a call is in flight, higher guesses, search priced by results, zero not believed, forward-only day, the notice as its own field. Not right yet: F-140.
- Commit: b216a7d   File: backend/.../usage/SpendMeter.kt:67-96,147-152; tts/ElevenLabsTTSProvider.kt:81-104;
  decision/DecisionRoutes.kt:155-176; ai/AiRoutes.kt:214
- What goes wrong (traced; prices are the sub-review's recollection of public lists, not fetched):
  - No order of sacrifice. Ambient decisions, un-named transcription, search and direct answers
    draw on one pool, and transcription is refused like the rest. At the shipped guesses $2 is
    about five and a half hours of transcribed speech, or about fifty spoken answers. A day with
    volunteering on will plausibly reach it on transcription alone, after which Operator is deaf
    until midnight.
  - Not a cap: speech is never refused (2,000 characters a request, $0.40 at the guess, any number
    of times); the check is made before the cost is known with nothing reserved, so concurrent
    requests at 99 % all pass; `/ai/respond` takes a caller-chosen output size.
  - The guesses are "on the high side" only for cheap models. Transcription is exactly one
    provider's list price, speech is at or below the common plan's effective price, search does
    not scale with the number of results, and a reported cost of 0 is believed. The request does
    not ask the provider for its cost accounting.
  - The once-a-day 80 % warning is marked as given before the reply is sent. If the phone has
    already dropped that request (a continued question, a timeout, speech refused) it is never
    heard; if no asked-for `/decide` answer is spoken between 80 % and 100 % it is never given.
    It is also glued into the answer text, so it enters the transcript and any rating.
  - A clock or zone step backwards hands the day's money back. `0`, `false`, `unlimited` and
    `2,50` silently mean $2.
- Suggested fix: cut in order (search, then volunteering and un-named audio, keep named questions
  and their speech to the end, with a slice reserved for them); reserve the expected cost when a
  call is admitted and settle after; refuse speech past a margin over the limit; send the warning
  as its own field that the phone speaks and acknowledges; raise the hearing and speech guesses
  and scale search by results; only roll the day forward; warn at startup when the setting is
  ignored.

### F-132 [MAJOR] Looking: a continued question can take two photos and be told to wait; the pre-check has no timeout; a failed look is a tone
- Status: VERIFIED
- Round 9 (4543a6c): a continued look reuses the photo; "never mind" and mute stop it; the pre-check is inside the 20 s with 2 s of its own and only 404 means not set up; a failed look has words; an un-named look-shaped follow-up is told to use the name. Leftovers in F-141. With this, **Phase 5 is accepted off the hardware.**
- Commit: b216a7d   File: app/.../decision/Looker.kt:34-49; DecisionController.kt:105-113,163;
  app/.../backend/OperatorBackendClient.kt:341-352
- What goes wrong (traced by the sub-review):
  - "Operator, what is this" starts a look; "on the table" within 1.5 s replaces it. If the first
    photo was already taken the restarted look is refused with "Give me a few seconds before I
    look again"; if not, two photos are taken and two shutter sounds play for one question.
  - The "can looking work" call runs before the 20 s deadline and uses the shared client, whose
    only timeout is a 70 s read. A stalled backend means a working tone and then up to 70 s of
    nothing. Any non-2xx except 402 is reported as "Looking isn't set up on your computer yet",
    including an unpaired phone.
  - A vision-model failure (502, 503, 413 for a large image) is the two-tone failure with no
    words, the only look failure without a sentence.
  - After a look, "and what's that next to it?" without the name goes to the text model, which
    has only the placeholder and cannot see; nothing tells the user to say the name.
- Suggested fix: do not start a capture until the 1.5 s continuation window has passed, or reuse
  the photo; put the pre-check inside the deadline with a 2 s timeout and treat only 404 as "not
  set up"; a spoken line for a failed look; for an un-named look-shaped follow-up, say "Say my
  name if you want me to look."

### F-133 [MINOR] Smaller items from round 8
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: "who makes this", "how many people are in line", "is anyone behind me" are refused as questions about a person; a capture that starts and fails is silent; the 402 on `/ai/respond` and `/transcribe` can be removed with tests green. HW: ask a look question and say "never mind" at once; does the light go out.
- Round 9 (4543a6c): menu, Jack Daniel's and the number plate fixed (reproduced); camera access is decided in `ask(turn)` with no path that defaults to allowed. Left: F-141.
- Commit: b216a7d
- The reply filter now refuses harmless things (reproduced): "A menu: burger 12 dollars, fries 4
  dollars." becomes "I got an answer I couldn't make sense of", which breaks "what's on this
  menu"; "A bottle of Jack Daniel's." and "The book is Moby Dick by Herman Melville." are refused
  as people. `asksWho` refuses "who makes this", "how many people are in line" and "is anyone
  behind me". A number plate still passes ("The plate is ABC 1234.").
- The shutter sound plays after the picture exists and only in the wearer's ear; a capture that
  starts the stream and then fails makes no sound. Sound it when the stream starts.
- The full description stays on the phone's screen after mute, until the next decision.
- Can be deleted with every test green: `mayLook = !question.unnamed` in the container (the one
  line that keeps un-named questions from the camera); the shutter sound; the rating block for
  looks; the wiring that gives every provider the same spend meter (each defaults to a meter with
  no limit); the 402 on `/ai/respond`, `/transcribe` and `/look`; the forward-only day roll.
  `LookRouteTest` still runs without the access gate.
- HW: whether the toolkit's camera stop completes when the look was cancelled, or leaves the
  stream (and the capture light) on.


### N. New in round 9, part 1 (4543a6c): spending limit and looking

### F-140 [MAJOR] The spending limit still fails the user in four ways
- Status: VERIFIED
- Round 10 (174aa0a): read in the code: the typed answer now sends 4,000 tokens; refused speech is a 402 with the spending line and the answer is recorded only once audio starts; after one refusal the room stays on the phone for an hour except ten short clips to look for the name; looking has its own refusal. The reply reports the last-cent race gone under 32 threads (not re-run by me). Accepted limit: a phone that cannot run the name spotter cannot tell the room from a question, so there the room can use the day; the START panel says when that is the case.
- Commit: 4543a6c   File: backend/.../ai/AiRoutes.kt:214; tts/TTSRoutes.kt:46-48; usage/SpendMeter.kt:103-131,159;
  core/.../wake/NameGate.kt:50-57; app/.../audio/Unheard.kt:22-33; app/.../decision/DecisionController.kt:251-255
- What goes wrong (a sub-review ran a copy of `SpendMeter` with threads and traced the rest):
  - `/ai/respond` is said to be held to 4,000 tokens. It is not: the phone never sends a size, and
    `null?.coerceIn(...)` stays null, so no limit goes to the model.
  - On a phone that cannot run the name spotter, every clip counts as asked-for, so the room can
    use the whole day; at the limit the line is hourly and triggered by room noise; an
    unreachable computer is total silence; the "I'll only answer to my name" line is never said.
    Whether the spotter loaded is not shown loudly anywhere.
  - With speaking up unasked on and past 60 %, a "Hey Operator" the spotter misses is refused
    (it used to be transcribed and recognised from the text). The room used the money and a named
    question goes unanswered, which is what this commit's title rules out. After the cut the
    phone also keeps uploading every room utterance only to have it refused, and the hearing
    panel shows an error for the rest of the day.
  - Speech refused at 125 % comes back as a 502 and a wordless tone, after the answer was recorded
    as spoken and the 80 % notice acknowledged. With a small limit (try $0.10) this is the normal
    ending: a paid answer and two beeps. The notice is acknowledged when speech is accepted, not
    when it finishes, and a stray acknowledgement before 80 % suppresses that day's notice.
  - The reservation is released before the cost is added: 32 threads at 98.5 % let up to 3 calls
    through the last cent in 10 of 300 runs. Speech has no reservation.
  - Between 85 % and 100 % a look question is answered "I've reached today's spending limit",
    which is not true, and a typed question that needs a search is refused rather than answered
    without one.
  - A limit of `1e-9` is accepted silently and refuses everything; "off" says nothing at startup.
- Suggested fix: `(size ?: 4000).coerceIn(...)` with a test on the outgoing body; past the room
  cut, stop sending room audio at all (keep it on the phone) but let a short clip through on a
  small separate allowance to look for the name; 402 and the spending line for refused speech, and
  record the answer and the notice only once audio has started; settle the reservation and the
  cost under one lock; a distinct line for "no looking for the rest of today"; a visible warning
  on the phone when the name spotter did not load.

### F-141 [MINOR] Looking and the reply filter: what is left
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: the reply filter refuses ordinary labels as people ("A box of Kellogg's Corn Flakes.", "A bottle of Johnson's baby shampoo."), and "A Ford F-150 parked outside McDonald's." comes back as "I got an answer I couldn't make sense of"; after a look only a placeholder is kept, so "Operator, can you repeat that?" has nothing to repeat.
- Commit: 4543a6c
- The reply filter still refuses ordinary things a camera is for (reproduced with the real class):
  "Specials: Caesar salad 9, Margherita pizza 14, Tiramisu 7." and "It's a Ben & Jerry's ice cream
  tub." become "I got an answer I couldn't make sense of"; "The label says Tylenol Extra Strength,
  500 mg.", "A jar of Newman's Own pasta sauce.", "The sign says Dr. Smith, Family Dentistry." and
  "The book is Moby Dick by Herman Melville." are refused as people. "A Kansas plate, 123 ABC."
  passes, and "The plate is topped with 2 eggs" is treated as a number plate (read, not run).
  Reading labels, menus and signs is most of what "read this" is for: please keep a table of
  everyday sentences that must pass next to the table of ones that must not, and grow both.
- A queued question continued by a second utterance can be answered from the earlier question's
  photo; the photo bytes stay in memory up to 6 s after the answer. Keep the question with the
  photo and drop it when the answer is returned.
- After a look, "can you repeat that?" or "how much is that usually?" without the name gets "say
  my name", and saying the name does not help, because only the placeholder is in the transcript.
- After "I took a picture but couldn't make it out. Try again.", trying again at once is refused
  with "Give me a few seconds".
- A button press while any decision is in flight is still dropped with no sound.
- Can be deleted with every test green: the `overheard` flag on both sides, the room share on the
  transcription and decision routes, the search-affordability gate, search priced by results, the
  look pre-check's timeout and 404 rule, the mute screen-clear, the startup warning.


### O. Round 9, part 2 (8bb67d7): the weather fix re-checked again

A sub-review compiled this commit's real `Places`, `WeatherQuestion`, `ConversationTracker` and the
engine's routing, and ran them against the bundled list from eight home towns.

### F-150 [MAJOR] The forecast is still given for a town the user did not mean
- Status: VERIFIED
- Round 12 (261ee86): the rule that missed the bar is fixed: "weather in Normal / Surprise / Hope" are searched from every home, and on the 158 listed sentences from eight homes the only wrong result left is the declared lower-case one ("weather at lake tahoe"). What still stands between this and acceptance is in F-220.
- Round 11 (eb82016): very close. 158 listed sentences from 7 homes and none: 211 right town, 925 searched, 77 home where home was meant, 15 "which town?", and **no forecast for a wrong named town anywhere**. The bar is missed by one rule: a capitalised word that is also an ordinary word is not treated as a place, so "weather in Normal", "weather in Surprise" and "weather in Hope" get home's forecast from every home (21 of the 28 wrong results; the other 7 are the declared lower-case limit). See F-170.
- Commit: 8bb67d7   File: backend/.../weather/Places.kt:54-90,150-220
- What goes wrong (output of the real code; the town is then named aloud as fact):
  - "Largest of that name": "Vail" is Vail, Arizona; "Breckenridge" is Texas; "Sun Valley" is
    Nevada; "Mammoth" is Arizona; from Salina "Columbia" is South Carolina; from Chicago
    "Springfield" is Missouri.
  - A village near home beats a well-known city: from Dallas "Beverly Hills", "Canton" and
    "Decatur" are in Texas; from Chicago "Plano" is Plano, Illinois.
  - Countries and regions not on the hand-made list: "Belgium" is Belgium, Wisconsin; "Morocco",
    "Angola" are in Indiana; "Malta" is Montana; "Greenland" is New Hampshire; "New England" is a
    town in North Dakota.
  - Ordinary words: "weather in Central Park" is Central Park, Washington; "will it be cold in
    paradise" is Paradise, Nevada; "for holiday weekend" is Holiday, Florida; "in west Texas" is
    West, Texas; the follow-up "what about Chase" is Chase, Pennsylvania.
  - The home forecast given for somewhere else, with nothing said: "weather at Fenway Park", "at
    Lake Tahoe", "on Maui", "Denver weather", "what's the Denver forecast", "should I bring an
    umbrella to Seattle", "weather in Independence".
- Suggested fix, and the bar for accepting this phase: this is the third round in which each rule
  added has produced a new kind of wrong town, and it will not converge by adding lists. **A web
  search is always an acceptable answer; a forecast for the wrong town, stated as fact, is not.**
  So be sure or search. Give the official forecast only when (a) no place was said, and nothing in
  the sentence looks like one (a capitalised word after in/at/on/to/for, or directly before
  "weather"/"forecast"): then home; (b) town and state were both said; (c) the name is home's
  own; or (d) the name has exactly one town above a real size (say 50,000) and no other of that
  name within 10x. Everything else goes to search, as it did before this phase existed. I will
  accept the phase when, on the sentences in F-120 and here from at least five homes, no input
  produces a forecast for a town other than the one meant; any number of them may be searched.

### F-151 [MAJOR] After any answer that ends in a question mark, a bystander's short remark becomes a paid question
- Status: VERIFIED
- Round 11 (eb82016): the question is a fixed sentence with a reason code, the phone arms only on `expectsReply`, a non-town remark is silence with no model call, it cannot chain, and the whole question (the warnings flag included) is kept. Leftovers in F-170.
- Commit: 8bb67d7   File: core/.../conversation/ConversationTracker.kt:100,115,122-132; app/.../decision/AmbientDecider.kt:106;
  backend/.../decision/ModelDecisionEngine.kt:458-471
- What goes wrong (real tracker and routing):
  - `awaitingReply` is set by any Operator line ending in "?", not only "which town?". After
    "It's 72 and sunny in Salina. Anything else?", "Lovely day." from anyone within 8 s is a
    question. After "Which town do you mean?": "look at that" and "what time is it" are web
    searches, "Lovely day." is a model call, "Chase" is a forecast for Chase, Pennsylvania, and
    each gets a spoken reply ("I don't have an answer for that one."). "Mason, come here" makes
    Operator ask which town again, and the chain continues while its lines end in "?". Direct
    questions have no rate limit. The camera is safe (these stay un-named).
  - The reply only works if the model's question contains "which/what town|city|place" and the
    line before it is the weather question: "Where are you?" fails; "Operator, any rain tomorrow"
    fails because the line is judged with its "Someone: Operator," prefix; any line in between
    fails. "lindsborg" in lower case, "Independence", "it's Salina", "Salina I think" and "home"
    are not accepted as replies.
  - The flag is not cleared by reset, dismissal or the window closing.
- Suggested fix: the backend, not the model, asks the question: a fixed sentence and a reason code
  on the reply, and the phone sets `awaitingReply` only for that code. A reply that is not a town
  gets silence with no model call and no search. In reply mode accept any town in any case.

### F-152 [MAJOR] The weather step can now take nearly nine seconds, and warnings are not reliably first
- Status: VERIFIED
- Round 11 (eb82016): one 5 s clock measured on the real service class with a mock (alerts never arriving: forecast at 5.0 s with "could not be checked"); hourly alongside; a malformed alert is skipped; no second look under 6 s; all nine phrasings recognised. One regression in what is said first: F-170.
- Commit: 8bb67d7   File: backend/.../weather/WeatherService.kt:70-141; ModelDecisionEngine.kt:208,290-299,464
- What goes wrong (read, not run; the service has never been called from here):
  - The 4 s cap on the whole weather step is gone. Forecast up to 4 s, then hourly 0.8 s (now
    after the forecast, not alongside it), then alerts 0.8 s, or 4 s when warnings were asked:
    5.6 s, or 8.8 s for "is there a tornado warning", leaving the model 6 s. The question most
    likely to end in "Sorry, I couldn't get an answer" is the tornado one.
  - "Said first" needs the event name to end in "Warning" and a severity of Extreme or Severe. A
    Tornado Warning whose severity field is missing or "Unknown" sorts last and is never said
    first; a Tornado Watch never is; a multi-day Red Flag Warning is said first on every answer.
    Two warnings of the same kind collapse to one. One malformed date drops the whole forecast.
  - When the town arrives as a reply to "which town?", the "warnings were asked" flag is lost.
  - A search requested after about 13 s still runs a 2 s attempt that cannot finish, past the
    15 s budget. "The fallback is brought in sooner" is not so: it joins at the same moment as
    before.
  - Still not recognised as weather: "is there a tornado", "are there any warnings", "will it
    thunder", "what temperature is it", "what's today's high", "how's tomorrow looking", "how
    much snow will we get", "will there be frost", "is it going to be cold for the game".
- Suggested fix: one clock for the step (about 5 s), hourly in parallel; rank by event type first
  (tornado, flash flood, severe thunderstorm) and severity second; tolerate a bad alert; skip the
  second look when under 6 s remain.

### F-153 [MINOR] Unproven lines in the weather fix
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: the abroad size comparison in `Places.kt:361` can be replaced by `true` with every test green.
- Round 11 (eb82016): 28 of 63 one-line changes to `Places`, the tracker and `WeatherService` still pass every test, including the single clock and the whole alert ranking. `PlacesTest` does not contain 78 of the 158 listed sentences, the four failing ones among them.
- Commit: 8bb67d7
- Seventeen changes to `Places`, `WeatherQuestion` and the tracker were made one at a time with
  the tests still green, among them: the well-known-town rule, the same-state de-duplication, both
  halves of the abroad size test, most of the abroad list, the five-word limit (1 or 7 pass), and
  clearing `awaitingReply`. `AmbientDecider`'s call to `onOperatorSaid` has no test. The which-town
  test passes only because its sentence matches mid-string (F-151). The build agent's own "NOT
  tested" list is confirmed.
- "weather in Portland OR", "Tulsa OK" without a comma, and "weather in Denver I guess" go to
  search; fine by the bar in F-150, noted for completeness.


### P. New in round 10 (bde6673, 174aa0a): Phase 7, timers, time and memory by voice

A sub-review compiled this commit's real `LocalRequest`, `LocalTools`, `Reminders`,
`ConversationTracker`, `MemoryVoice` and `MemoryWriteEngine` and drove them; I ran about fifty
sentences through the parser myself. "[ran]" is real output.

### F-160 [BLOCKER] Anyone nearby can store, delete and hear memories, and set or cancel reminders, without saying the name
- Status: VERIFIED
- Round 11 (5edf188): (Marked VERIFIED for the cases it described; what remains is tracked once, in F-180.) the gate is real and was run: without the name, "set a timer", "remind me", "remember that", "forget that", "forget the garage code" and "what do you know about me" all get "Say my name first", a bare "yes" no longer confirms a deletion, and the model path withholds memories. Two ways round it still change something on an un-named line: F-180.
- Commit: 174aa0a   File: app/.../decision/DecisionController.kt:160 (`onPhone` ignores `unnamed`);
  backend/.../decision/DecisionRoutes.kt:25-42,129-137 (no `unnamed` in the request; `MemoryVoice` runs for every DIRECT_ADDRESS);
  core/.../conversation/ConversationTracker.kt:98-101
- What goes wrong [ran]: for 8 s after any answer, a line from anyone that opens like a request is a
  question, and the camera is the only thing that checks whether the name was used. Three seconds
  after an ordinary answer, with no name:
  - "remember that Dave owes me fifty bucks": "Noted.", stored.
  - "forget that": the last stored memory is deleted, no confirmation.
  - "forget the garage code": "Forget that the garage code is 4417?" is read aloud.
  - "what do you know about me": "I remember 4 things. The latest: Your password is hunter2. ..."
  - "set a timer for an hour", "remind me in ten minutes to punch Dave": set.
  And after any Operator line ending in "?" (the short-reply rule, F-151): "yes", "yeah", "sure"
  delete the memory waiting for confirmation; "cancel all my reminders" cancels them; "pass the
  salt please" after "What about?" becomes "Reminder: pass the salt please."
- Suggested fix: send `unnamed` with the request. Without the name, nothing that stores, deletes,
  reads out, sets or cancels: only the clock, the date and time-left. A reply to Operator's own
  question may be un-named only for an exact yes or no, or the missing time or words, and never
  for a delete or a cancel.

### F-161 [BLOCKER] Memories are deleted or overwritten by sentences that did not ask for it
- Status: VERIFIED
- Round 11 (5edf188): (Marked VERIFIED for the cases it described; what remains is tracked once, in F-181.) real and run: yes is a closed list matched whole; nothing is overwritten (both kept, the old one set aside only on a yes, its value not spoken); "forget that" works only within a minute; the read-back names the subject, not the value. A memory can still be deleted when it was not the thing meant: F-181. The decline (forget is a real deletion, confirmed by name) is accepted.
- Commit: 174aa0a   File: backend/.../memory/MemoryVoice.kt:46-53,59,80-91,101-109,122-126
- What goes wrong [ran]:
  - "Yes" is matched at the start of the sentence. After "Forget that the garage code is 4417?":
    "right now what's the temperature", "sure thing, but first what's the weather" and "yeah, I
    think so too" all answer "Forgotten." and delete it; the question asked is swallowed.
  - A newer "X is ..." replaces the old value: "remember that the wifi password is hunter2", then
    "remember that the wifi password is hard to type": "Updated. It was hunter2." and the password
    is gone. "Sam's birthday is May 5" then "Sam's birthday is on a Friday this year": the date
    is gone. No confirmation, no undo.
  - "Forget that" deletes the last stored memory with no confirmation for ten minutes, whatever
    was said since; repeating an hour-old memory ("I had that already.") re-arms it. With nothing
    stored lately it says "Tell me what to forget" and does not clear the conversation, so R-40's
    "cleared by Forget" fails in the one case where the conversation is what was meant.
  - Private memories are spoken unasked: the read-back ("Forget that your HIV test on March 3 was
    negative?"), the old value in "Updated. It was 9911.", and the summary.
  - Deletes are hard deletes in both stores.
- Suggested fix: the whole reply must be a confirmation from a short closed list, anything else
  cancels; replace only when the new value has the same shape, and ask first ("Replace 4417 with
  5521?"), keeping the old row deactivated; "forget that" without confirmation only straight after
  the store; for private items read back the subject, never the value; "forget that" with nothing
  to delete clears the conversation and says so.

### F-162 [BLOCKER] A reminder can be dropped without ever being said
- Status: VERIFIED
- Round 11 (5edf188): run with the real `Reminders`: a reminder whose announcement returns false or throws stays waiting and is written back; the shared clip is released only after the last identical line; with no glasses it is a notification, not the phone speaker. What is left is in F-182 and needs the phone for most of it.
- Commit: 174aa0a   File: app/.../di/OperatorContainer.kt:239-251 (`announce` returns true unconditionally);
  app/.../audio/CuePlayer.kt:83-92; app/.../tools/Reminders.kt:62-65
- What goes wrong (read; which case bites needs the phone): when a reminder is due it is removed
  whether or not anything was played. The audio track failing, the phone's voice not ready within
  3 s on a cold start from the alarm, volume at zero, or no glasses: chimes or nothing, and the
  text is gone. There is no notification, so nothing records it. Two reminders with the same
  wording share one recorded clip, and the second gets chimes only. ADR-061's "kept until said"
  holds only for mute. Outside a session with the glasses off, the text is spoken on the phone's
  own speaker.
- Suggested fix: `announce` returns whether audio was actually rendered; a private notification
  as the record and the fallback (title only on the lock screen); one clip per reminder; with no
  glasses, notify instead of speaking aloud.

### F-163 [MAJOR] Timers and reminders: wrong times, and a confirmation that needs the computer and money
- Status: VERIFIED
- Round 22 stock-take (079ddab): closed. Every listed case is right when run ("at 3" at 4 pm is tomorrow 3 PM; "Monday at 6" refused in words; "a timer for ten" is ten minutes; confirmations in the phone's own voice). What is left is F-183 and F-261.
- Round 11 (5edf188): most of it is right now (run): a bare hour means waking hours, "wake me up tomorrow at 6" is 6 am, the day is kept when the time is asked, "cancel the timer" leaves reminders alone, there is a list and cancel-one, "Call my mom." is taken as the words, a bare number is minutes, the missed phrasings work, repeats and two times are refused in words, "never mind" takes a timer back, and confirmations use the phone's own voice. Left: F-183.
- Commit: 174aa0a   File: core/.../tools/LocalRequest.kt:70-150; app/.../tools/LocalTools.kt:32-92;
  DecisionController.kt:147-151,263
- What goes wrong [ran] unless marked:
  - A bare hour takes the next time the clock shows it. At 4 pm, "remind me at 3 to call mom" is
    3 am (my run), "remind me at 12 to eat" is midnight; at 6 pm, "remind me at 5" is 5 am. It
    is said back, and it will sound at 3 am.
  - "Set an alarm for Monday at 6" becomes today at 6 pm. "Wake me up tomorrow at 6" is 6 pm.
  - The day is lost when the time is asked for: "remind me tomorrow to call Sam", "When?", "at 9"
    gives tonight at 9 with the text "tomorrow to call Sam".
  - "Cancel the timer" cancels every timer and reminder ("Cancelled all 2."). There is no list and
    no cancel-one.
  - After "What about?", "Call my mom." is treated as a new question and the reminder fires as
    "You asked me to remind you now." After "For how long?", "5" is five o'clock ("1 hour,
    starting now" at 4 pm).
  - Not understood, so the model is left to say it cannot: "set a reminder for 5 pm to call mom",
    "set a timer for 5 minutes, please", "set a timer for like 5 minutes", "what's the current
    time", "what year is it", "what reminders do I have" (my run), "set a timer for ten" (my run).
  - "Remind me to take my meds at 8 and at 9" is one reminder; "every day at 9" is a one-off.
  - (read) The request is heard through the backend and the confirmation is spoken by the paid
    voice, so with the computer unreachable or at the spending limit "what time is it" gets "I
    can't reach your computer", and a timer can be set while the user hears the limit line.
    A local request is acted on the instant its first half arrives, so "remind me in ten
    minutes" ... "to call Dana" is answered "What about?" over the second half, and "never mind"
    does not undo a timer already set.
  - (read) An alarm is one chime and one sentence at low volume. That will not wake anyone.
- Suggested fix: a bare hour means waking hours, else ask; check the day before the time; keep the
  day when asking; "the timer" cancels timers, add a list and cancel-one; in a pending answer take
  anything that is not itself a request; confirmations in the phone's own voice; hold a
  state-changing request for the 1.5 s continuation window.

### F-164 [MAJOR] "Noted." for things that are not facts, and "remember to ..." is stored, not scheduled
- Status: VERIFIED
- Round 11 (5edf188): run: the non-facts get "Tell me the whole thing", "remember to call Dana" asks when, the split sentence within 1.5 s is one memory, "forget everything" drops the conversation and says saved memories go one at a time. Small leftovers in F-183.
- Commit: 174aa0a   File: backend/.../memory/MemoryWriteEngine.kt:39-58,143; MemoryVoice.kt:42
- What goes wrong [ran]: "will you remember that for me" stores "For me"; "note that down" stores
  "Down"; "remember it" stores "It"; "remember that guy from the bar" and "remember the time we
  got lost" are stored. "Remember, the garage code is 4417." is stored with its comma and read
  back as "Forget that , the garage code is 4417?". "Remember to call Dana" answers "Noted.",
  stores "To call Dana", and sets nothing. "Okay remember that my PIN is 1234" is not detected and
  goes to the model. "Remember that the vet" ... "is on Tuesday" stores the fragment and then the
  whole, and "forget that" removes only the second. "Forget everything" is refused and no voice
  command clears the conversation. "forget the garage code, okay?" says there is nothing about
  "the garage code, okay".
- Suggested fix: require content (a verb or three words, not starting with for/down/it/me); strip
  leading punctuation and polite openers before detecting; "remember to <verb>" asks when; wait
  for the continuation window before storing.

### F-165 [MAJOR] The new tests pass with the behaviour removed
- Status: OPEN
- Round 22 stock-take (079ddab): 14 of 18 breakages are caught now. Not caught: the same-subject and of-one-sort checks in `MemoryVoice.outdatedBy`; a recorded clip never prepared; an alarm saved as a plain reminder. No test for the container's announce and tell, `ReminderNotifier`, `ReminderAlarm`.
- Round 12 (0bcc37e): all 11 earlier survivors still survive, and 30 of 64 new one-line changes pass, among them: the 15 s limit on "still set", the read-back window never expiring, "forget that" on the phone working without the name, a repeated turn number not counting as a gap, and a digit no longer being secret. Nothing tests the turn counter in `DecisionController` or the container's dismissal branch.
- Round 11 (5edf188): 58 of 69 one-line changes are now caught. Still passing with the behaviour removed: the same-subject check, the recorded clip never being prepared, the comma half of the un-named rule, "right" and "ok" added to the yes list, the of-one-sort comparison, an alarm stored as a plain reminder. No test covers withholding memories from an un-named question on the model path, `named` reaching the backend, the container's `announce`, the notifier or the alarm receiver.
- Commit: 174aa0a
- Each of these was changed with all 19 tests in the three new files still green: cancel reports
  a count and cancels nothing; the failure reply and the mode refusal replaced by "Noted."
  (truthfulness when a store fails is untested); "yes" un-anchored; privacy scopes dropped from
  find and summary; the ten-minute limit on "forget that" removed; the same-subject check removed
  from replace; the spoken clip never prepared; cancelled reminders not saved as cancelled.
- No test covers an un-named question reaching the phone tools or memory (F-160), the route
  passing the conversation through, the four-exchange cap, mute clearing the exchanges through the
  container, or anything in `announce`, the alarm receiver or the manifest.


### Q. Round 11, part 1 (eb82016): weather acceptance run

### F-170 [MINOR] What is left before Phase 4 meets the bar
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: after "Which town do you mean?", "Tahoe" or "I don't know" gets no word and no tone; say "I need the town and the state."
- Round 12 (261ee86): fixed (run): capitalised ordinary words after a lead, "New York state", "Denver or here", "Reno" from Dallas, first names after "what about", lower-case names after "for" and before "weather", and the alert ranking is now "first unless on a short list". Left: F-220, and the three which-town items the reply lists as open (two breaths, "what about tomorrow" after the town, no line for an answer that is no town).
- Commit: eb82016   File: backend/.../weather/Places.kt:145,184-190,221-227,266-267; weather/WeatherService.kt:152,265;
  core/.../conversation/ConversationTracker.kt:94
- What goes wrong (real output from the sub-review's harness):
  - **The one that misses the bar:** a capitalised word after in/at/for that is also an ordinary
    word is not a place. "weather in Normal", "weather in Surprise", "weather in Hope", "weather
    in Spring", "Sunrise", "Hurricane", "Christmas", "Home": home's forecast, with nothing said.
    From Phoenix, "weather in Surprise" (a suburb of 140,000) answers for Phoenix. By the bar
    these must be a search or a question, never home.
  - Lower case goes further than the declared limit: also after "for" and before "weather":
    "forecast for yellowstone", "tahoe weather", "weather up north", "weather at my mom's house",
    "what's the weather where my mom lives" all get home. Capitalised and first in the sentence
    too: "Yellowstone this weekend, what's the weather".
  - "weather in New York state" is New York City. "is it raining in Denver or here" answers
    Denver only.
  - A first name in a follow-up is a city: after "do I need a jacket", "what about Austin /
    Charlotte / Eugene / Norman" is that city's forecast.
  - Answering "Which town do you mean?": "Salina", "in Salina", "it's Salina" are searched rather
    than forecast (acceptable by the bar, but the user was just asked and answered); "home",
    "here", "Tahoe", "Normal" are silence with no chime, which is a question answered with
    nothing; "Salina" then "Kansas" in two breaths loses the reply and goes to the model; after
    the town is given, "what about tomorrow" asks which town again; any short remark uses up the
    one reply.
  - Said first: severe warnings not on the nine-name list (Winter Storm, Storm Surge, Tropical
    Storm, Dust Storm, Snow Squall, Flood, High Wind) are now "only if it bears on what was
    asked" and cut to "and 3 more". Event names are matched exactly and with case, so "Tornado
    Emergency" is not first.
  - From Dallas, "weather in Reno" is Reno, Nevada although Reno, Texas is 74 km away: one town
    per name per state is kept, and it is the farther one.
- Suggested fix: the ordinary-word exemption applies only to lower-case words; a capitalised word
  after a lead, before "weather"/"forecast", or first in the sentence is a place, and an unknown
  one is searched. "where", "my mom's", "up north", "state" after a name: search. Carry the reply
  through a continuation and keep the town for the follow-up window. While the town question is
  open, a short reply that is no town gets one fixed line ("I need the town and state.").
  Demote by list (Red Flag, advisories) instead of promoting by list. Add the 78 missing listed
  sentences to `PlacesTest`. **With the first bullet fixed and the listed sentences in the test,
  Phase 4 is accepted off the hardware**; the rest may follow as minor items.

### F-171 [MINOR] A backend test that passes or fails by timing
- Status: VERIFIED
- Round 22 stock-take (079ddab): closed. The cause was two requests writing to a plain list; it is synchronised, and the test passed 12 of 12 runs under load.
- Commit: 5edf188   File: backend/src/test/kotlin/com/operator/backend/decision/LookingUpTest.kt:129-135
- What goes wrong: CI for 5edf188 failed in `home is where nobody said, whatever somebody else was
  talking about` (`expected: <[38.8403,-97.6114]> but was: <[]>`). The same commit passes here
  three times in a row with `--rerun-tasks`, and b3f3aab is green in CI. The test reads the list
  of weather calls straight after `decide` returns; the call it wants is made inside a timed
  lookup, so on a slow runner the list is still empty, or the lookup timed out.
- Suggested fix: find out which (lookup timed out under load, or an assertion racing a call) and
  make the test independent of wall-clock time. A red run on main that goes green by itself is
  how real failures get ignored.


### R. Round 11, part 2 (5edf188): timers, reminders and memory re-checked

A sub-review compiled all of `:core`, the phone's `LocalTools` and `Reminders`, and the backend's
memory package from this commit and drove them; "run" is real output.

### F-180 [BLOCKER] Two un-named lines still change things
- Status: VERIFIED
- Round 12 (0bcc37e): run: an un-named "forget it", "cancel" or "never mind" leaves the reminder and says once "That's still set. To cancel it, say my name first."; by name it is cancelled. Un-named words are read back and need a yes; an un-named "what time is it" no longer wipes the open question. What this fix opened, and the un-named yes you asked about, are in F-200.
- Commit: 5edf188   File: app/.../di/OperatorContainer.kt:325; core/.../conversation/ConversationTracker.kt:155;
  app/.../tools/LocalTools.kt:44,75,88
- What goes wrong (run):
  - "Operator, remind me at 5 to call mom", "I'll remind you in 1 hour: call mom.", then anyone
    saying "forget it", "cancel" or "never mind" within 8 s: "Cancelled.", and the reminder is
    gone. A dismissal takes back what was just set whoever says it.
  - "Operator, remind me in an hour", "What about?", then anyone's next short sentence is the
    reminder's text: "pass the salt", "you are an idiot", "tell Dave he is fired" are each stored
    and later spoken as the reminder. An un-named "what time is it" in that window is answered and
    wipes the open question, so the user's own "call Dana" then goes to the model.
- Suggested fix: a dismissal undoes only when it came by name or in the attention window;
  otherwise it just closes the conversation. The missing words are read back for a yes, or need
  the name. An un-named line never clears the open question.

### F-181 [BLOCKER] The wrong memory can be deleted
- Status: VERIFIED
- Round 12 (0bcc37e): run: every sequence I listed now behaves (the timer is taken back and the code kept; a pending deletion dies on "never mind"; "forget the car" no longer finds the carpenter), and the question names the subject and the day. Three ways a memory can still go or be spoken are in F-201.
- Commit: 5edf188   File: backend/.../memory/MemoryVoice.kt:46-57,117
- What goes wrong (run):
  - "Forget that" after something else: "Operator, remember that the garage code is 4417",
    "Operator, set a timer for ten minutes", "Operator, forget that": "Forgotten.", the code is
    gone and the timer is still running. The backend only forgets that something else was said
    when a named line reaches it, and lines the phone answers never do. The same staleness keeps a
    pending deletion armed: "forget the garage code", "never mind", "Operator, what time is it",
    "Operator, yes": "Forgotten."
  - Forget matches the start of words. With only "My carpenter is Bob" stored, "forget the car"
    asks "Forget what I have about the car? Say: Operator, yes." and a yes deletes the carpenter.
    "Forget the cat" deletes "The catalog is in the drawer". Since nothing is read back, the
    confirmation cannot reveal the mistake.
- Suggested fix: the phone tells the backend when it handled a line or a dismissal (a sequence
  number on each request will do), and both `justStored` and a pending deletion die on it; "forget
  that" takes back a just-set timer first. Match whole words (plural and possessive allowed). In
  the confirmation, name the memory by something that is not its secret: its subject words as
  stored and when it was saved ("the one about your carpenter, from Tuesday").

### F-182 [MAJOR] Reminders and alarms: what is left
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: a timer or reminder set with notifications off and no glasses is confirmed and then never delivered (only alarms check); "Missed" depends on a delay inside the process, so if it dies while ringing nothing is left; "already shown" is in memory only, so a kept reminder rings again after a restart. HW: a two-minute reminder with the glasses on the table; an alarm with the phone locked: loud enough to wake.
- Round 12 (0bcc37e): the overdue reminder at app start is fixed on a model of the new declaration order. The rest was read, not run: STOP action, five-minute limit, "Missed", refusal with notifications off, reminders hidden on a locked screen. Left: "Operator, stop", "turn it off" and "snooze" do not stop a ringing alarm (only "stop the alarm" does); "Missed" is lost if the process dies while ringing; a kept reminder rings again after a restart; a timer or reminder is still accepted with notifications off and no headset, and then never delivered. All of it is on the plug-in-day list.
- Commit: 5edf188   File: app/.../di/OperatorContainer.kt:195,236-252; app/.../tools/Reminders.kt:42,71,89;
  app/.../tools/ReminderNotifier.kt:22-53; app/.../audio/CuePlayer.kt:143
- What goes wrong (read, with one model run; the rest needs the phone):
  - An overdue reminder at an ordinary app start is neither said nor shown. `reminders` is built
    before `reminderNotifier` and checks for due items in its constructor, so `announce` meets a
    null notifier, the exception is swallowed as "not told", and nothing tries again until the
    next unmute or the next reminder. A model with the same declaration order reproduces it. This
    is the case after a force-stop or a battery-manager kill, which also clears the alarms.
  - "Heard" is true when the track advanced and the call-stream volume is not zero, and "worn"
    is any headset output selected. Glasses on the table or a car kit count as heard, and the
    notification then goes to the soundless channel.
  - Alarms: with notifications off, "Alarm set for tomorrow at 7:00 AM." is said and at 7 nothing
    rings. Once ringing there is no stop action and no timeout, and "stop the alarm" answers "No
    alarm is set." An alarm kept through mute rings again at unmute.
  - The reminder's text is on the lock screen unless the phone is set to hide sensitive
    notifications; the ADR says it never is.
- Suggested fix: build the notifier first, or check from `start()`; when said aloud still post on
  the sounding channel unless wearing is known; refuse or warn when setting an alarm with
  notifications off; a stop action, a timeout, and "stop the alarm"; no reminder text in the
  notification, or `VISIBILITY_SECRET`.

### F-183 [MINOR] Memories read aloud that should not be, and times still wrong
- Status: OPEN
- Round 22 stock-take (079ddab): still open, and only this: "remind me that I have a dentist appointment at 5" sets the reminder for 5:00 PM itself.
- Round 12 (0bcc37e): the summary now gives a count and subjects, "Say my name first" is limited to once a minute in the phone's voice, and every time phrase I listed is right (run). Left: F-201 (value-first secrets, sensitive memories without a digit), and small time items: "half past five" is not understood; "remind me that I have a dentist appointment at 5" sets a reminder at 5.
- Commit: 5edf188   File: backend/.../memory/MemoryVoice.kt:131,161; decision/ModelDecisionEngine.kt:261-266;
  memory/MemoryScopePolicy.kt:35; core/.../tools/LocalRequest.kt:224-265
- What goes wrong (run):
  - "What do you know about me" still reads secrets: "Your SSN is 123 45 6789.", "The password for
    the bank is hunter2.", "The door code for the office is 2580.", "Your credit card ends in
    4242.", "Your HIV test on March 3 was negative." A value is hidden only when the subject's
    last word is code, password, pin and a few more.
  - With speaking up unasked on, room talk retrieves them: "Someone: I wonder what the garage code
    is" hands the model "The garage code is 4417". Memories stored by voice are PERSONAL, and only
    the un-named question path is withheld. Whether the model then says it is not measured.
  - "Say my name first" is said for every request-shaped sentence a bystander speaks in the 8 s
    window, and each one reopens the window; from the backend it is paid speech each time.
  - Times: "remind me in a week to pay rent", "When?", "at 9" is today at 9 pm with the text "in a
    week to pay rent". "Set an alarm for tomorrow at 6" is 6 pm. "Remind me tomorrow night at 12"
    is tonight's midnight. "Remind me this afternoon at 2" said at 4 pm is tomorrow with the text
    "this afternoon to go". "Remind me that the meeting is in 10 minutes" is a reminder in ten
    minutes saying "the meeting is." "Set a timer for five minutes and thirty seconds" says "6
    minutes" and fires at 5:30.
  - Still stored as facts: "remember my wife's birthday" (no date). Not stored, and left to the
    model: "don't forget that Dana likes tulips", "keep that in mind", "make a note".
  - After any reply that is not a yes, the deletion is dropped without a word and the line goes to
    the model, which was not told and may say it was done.
- Suggested fix: the summary gives counts and subjects, never values ("three codes, a birthday,
  two things about work"); a value is said only when asked for by name. Anything with digits or a
  single-token value is treated as a secret and stored PRIVATE. "Say my name first" at most once
  per window, in the phone's voice. Weeks are refused; alarms default to morning; strip the
  part-of-day from the text; say "I've left it" when a deletion is dropped.


### S. Round 12, part 1: the scripted exchanges (e77b910) and a first look at the new screens (99ac3d1)

### F-190 [MAJOR] The 69 exchanges check which door a line goes through, not what happened behind it
- Status: VERIFIED
- Round 26 (9439464): closed; **R-46 is accepted.** 221 exchanges; the phone half replayed through the real route differs in 0 of 243 calls and 0 of 108 sent rows; a missing or unknown reply fails both halves; whole words are pinned; of the 105 deliberate breakages 2 pass everything. What individual findings say is unpinned stays with those findings. Minor leftovers (computer tags on a phone row; a zone whose date differs from UTC) move to F-330's small list.
- Round 25 (936bdec): whole words are pinned (substring matching now fails a unit test); a missing reply, or an exchange with no reply in the file, fails both halves. Two calls still differ between the file and the real route ("I've kept that memory." before a model answer after a lapsed deletion question): record what the route says. Left, minor: computer tags on a phone row; the zone. **R-46 is accepted** when those two calls match; what the suite does not pin is listed finding by finding.
- Round 24 (0838205): the by-ear row now fails without the by-ear check (run). Whole-words is still not pinned: substring matching passes everything. Still open, as the build agent says: computer tags on a phone row; an unknown call answered "An answer."; a zone whose date differs from UTC. Of the 105, 2 pass everything. The phone half and the real route still differ in two calls ("I've kept that memory." before a model answer after a lapsed deletion question). **R-46 is accepted when the whole-words case fails under substring matching and an unknown call fails the phone half**; the other two are minor.
- Round 23 (fe72591): 203 exchanges; both halves pass under four time zones with a byte-identical replies file. Of the list of 105, 22 pass the exchange suites alone and **2 pass everything**; the measure holds. The four faults:
  1. **Fixed.** The phone half now answers from what the real route says: 201 calls replayed, 0 differ (19 before). Rows 88, 99 and 149 are right.
  2. **Partly.** `shown=` now covers everything the model is given, and removing the computer's own filter fails row 169. But that is the only row: six partial breakages of the filter pass everything (keeps Operator's answer; does not take the name off; only "remember" lines; the transcript window not filtered).
  3. **Partly.** The withheld list's times and "own user" are caught, and ringing is (a bystander's "stop" leaves it ringing; `byName` always true now fails). Not caught: whole words turned into substring matching; and the `[ear] forget it` row passes with and without the by-ear check: use `Operator, remember that Dana prefers email / [ear] okay forget it`, expecting a stop and nothing sent.
  4. **Fixed.** The scripted clock and the phone's zone are used (a yes at 31 s deletes nothing). The zone is only proven when the build machine is not in America/Chicago: script an instant whose Chicago date differs from the UTC date.
  **R-46 is accepted when:** the by-ear row can fail; a whole-words case is added ("so remember that ann has the keyboard" must still be sent); two or three exchanges exercise the computer's filter beyond one line (the "Operator, remember ..." form, a forget exchange, the transcript); and the two leaks now in F-330 are fixed with an exchange each. Smaller: a phone row may still carry computer tags unchecked; an unknown call is answered "An answer." by the phone half in silence (fail instead); which sentence limit applies is still chosen by production code.
- Round 21 (c3b30a5): 177 exchanges, both halves pass under four time zones, every tag is
  compared as an exact string. On the list of 105: **24 pass the exchange suites alone; 2 pass
  the exchange suites and the unit tests together** (forget-by-words matching inside a word; the
  un-named asker not told to use the name for memory). The suites-alone number has moved by one
  in three commits and will not reach ten by adding columns.
  **I am changing the measure, and saying so:** what R-46 is for is that a regression is caught
  before it ships. CI runs both, so the bar is now *fewer than ten of the list pass everything*,
  and that is met (2). R-46 is accepted when the four faults below are fixed, because each is a
  place where the suite says something is tested and it is not:
  1. **The phone's fake computer is wrong in 19 calls across 16 rows.** It never returns "say my
     name first" for an un-named memory command, and never "forgotten" for a yes that deletes,
     so nothing the phone does with those replies is exercised. Replayed with the real replies,
     rows 88 and 99 expect `context=8` where the phone sends 2. Row 149 passes only because the
     fake is wrong. Make the table come from the real route (run the computer half's engine
     inside the phone half, or generate the table from it in the build).
  2. **The privacy row does not test privacy.** The two halves are linked only by the `sent=`
     text. In row 169 the phone sends no conversation with the un-named "what is the garage
     code?"; the computer half hands its engine "Someone: remember that the garage code is 4417"
     as conversation and still reports nothing shown, because `shown=` looks only at retrieved
     memories. Compare the conversation and transcript each half sends, and make `shown=` cover
     everything the model is given. And have the computer drop memory lines from the
     conversation of an un-named request itself: today that rests on the phone alone.
  3. **Nothing tests the withheld list** (fifteen minutes, whole words: both can be broken with
     every test green), **nor that a bystander cannot stop an alarm** (no exchange has one
     ringing), nor "forget it" by ear.
  4. **Time.** The computer half's memory windows run on the wall clock and the server's zone
     ("saved today at 5:06 AM" at a scripted 2:10 PM; a yes 40 s late still deletes). Pass the
     scripted clock and the phone's time zone to `MemoryVoice`; the zone is a product bug too.
  Smaller: the count lives in the file it checks, so an edit that lowers both passes; a phone
  row may carry computer tags unchecked; which sentence limit applies is chosen by production
  code. Rows 101 and 111 now expect room talk addressed to Dana to be sent to the model: that
  follows from the narrow rule I asked for in F-271, and whether the live model then stays
  silent is the plug-in question.
- Round 20 (40bd02c): 22 of the 105 pass the exchange suites (25 before), 2 pass everything. The count line is checked in both halves, but a file with every exchange commented out and the count set to 0 passes: assert a floor as well. Which sentence limit applies is still chosen by the code under test. The re-count at c3b30a5, with `asked=`, `for=` and `shown=`, is running.
- Round 18 (defa2bb): 140 exchanges; `says=`, `set=`, `told=`, `kept=` are compared as whole
  strings, and both halves pass under four time zones. All six additions are in. **25 of the 105
  breakages still pass both suites (39 before; the bar is under ten).** With every unit test
  added, 3 pass: forget-by-words matching inside a word; **private memories shown to the model for
  an un-named asker** (`ModelDecisionEngine.kt:263` can be deleted with nothing noticing; 1e1285b
  says a test now pins it, being checked); the un-named asker not told to use the name for memory.
  Of 78 new breakages aimed at the newest code, 42 pass the suites and 16 pass everything.
  - Why the 25 pass: 52 of the 71 rows the computer is asked are label only (every search,
    every forecast but one, every model row but two): the question the engine received, the town
    and day of the forecast, and what the model was shown are not compared. The phone's fake
    computer returns no reason code and no "expects a reply", so nothing that crosses the two
    halves is exercised: the memory-left-out-of-context rule never fires (five breakages of it
    pass) and the natural un-named "Denver" to "Which town do you mean?" cannot be written. The
    computer half has no clock and the phone half's nudge limit runs on the wall clock. The
    sentence limit is still read from the code it checks.
  - Expectations that record what the harness does, not what the app does:
    `... remember that Dana prefers email / forget that` expects context the real phone would not
    send; `Operator, set a timer for ten minutes / never mind` expects silence where the app says
    "That's still set. To cancel it, say my name first."; `Operator, set a timer / (quick) for
    ten minutes` expects "Say my name with that." and no timer, where the app should join the
    two halves and set it; the `[ear] The opera tonight.` row inside a window is answered as the
    question, so it does not test the window.
  - A suite that cannot lose rows silently: commenting out the last 40 exchanges passes both
    halves; with no exchanges at all the computer half passes. Assert the exact count in both.
  - To meet the bar: (1) compare, for every computer row, the question as the engine received it
    and for a forecast the town and day; (2) have the phone's fake computer return the reason
    code and "expects a reply" the real one would, or feed the computer half what the phone half
    actually sent; (3) a clock in both halves; (4) the two limits written as 2 and 6 in the
    test; (5) the exact count. Then the list again.
- Round 14 (6160378): much better, not there. 102 exchanges, both suites pass, the fifth column is compared whole. Of the earlier 61 breakages 37 are now caught (23 before); of 45 new ones 29. **39 of 105 still pass**, among them: the un-named gate for timers and reminders removed; every phone request treated as harmless; a reminder 12 hours late or without its words; "Cancelled" said and nothing removed; the phone an hour off; room talk sent with volunteering off; the spending limit not returned; an unreadable model reply read out raw. Why: no exchange has an un-named "set a timer" in a follow-up window; timers and reminders are counted, not compared by time and words; what the phone says is never compared; `named` from the spotter is always false in the harness; the computer half has no fifth column (nothing checks what was stored or deleted); TOWN is expected by none. Add those six things and re-run the list in F-190; R-46 is met when fewer than ten of the 105 pass.
- Commit: e77b910   File: docs/eval/exchanges.txt; app/src/test/.../decision/ExchangesTest.kt; backend/src/test/.../decision/ExchangesTest.kt;
  docs/eval/RESULTS.md
- What goes wrong (a sub-review ran both suites offline, unmodified, then 61 one-line breakages of
  production code against them: 23 caught, 38 not):
  - Each exchange asserts one label (SILENT, CHIME, PHONE, CAMERA, STOP, ASK; then MODEL, SEARCH,
    WEATHER, MEMORY, NAME). Not the question sent, whether the name was used, what context went
    with it, whether a timer exists afterwards, whether a photo was taken, or whether anything was
    said. So these all pass: the un-named gate removed from the phone tools; the camera allowed
    without the name; "what does the weather say" taking a photo; "yes" un-anchored; "Forgotten."
    said with nothing deleted; the summary reading the garage code aloud; memories not withheld
    from an un-named question; the spoken failure removed; a second question dropped; a reminder
    at "3" meaning 3 am; "ten minutes" meaning ten seconds; room talk sent to the model; the
    spending-limit refusal removed; the phone sending no question text at all.
  - PHONE includes "Say my name first" (exchange 49 is a refusal counted as right), and CAMERA
    includes "I don't identify people" with no photo (54).
  - **One exchange expects the bug**: `Operator, set a timer for ten minutes / never mind` expects
    STOP and passes while the un-named "never mind" removes the timer (F-180). The fix turns it
    red.
  - The fake backend answers instantly, so the split question (19) runs as two questions, "B
    while A is being thought about" cannot be expressed, and with a 1.5 s answer "Hey Operator,
    what's the weather / (quick) lol" sends "what's the weather lol". The backend half uses the
    real wall clock, so the 60 s and 30 s windows cannot be tested.
  - The two-sentence check takes its limit from the production function it is checking. The
    model fake returns one canned reply whatever it is asked.
  - Categories R-46 asked for: refusals none, mis-heard name none, memory forget two happy paths,
    long answers none of their own. R-10 rows 3, 5, 6, 7, 10, 12, 13, 15 and 17 are not covered.
  - RESULTS.md is written by hand; nothing checks it against a run. No live run exists, and there
    is no script or sheet for doing one.
- Suggested fix, in this order:
  1. A fifth column for the state after the last line, and check it: `timers=1`, `reminders=1`,
     `photos=0`, `sent="note: buy milk"`, `named=no`, `context=yes`, `spoken=yes`.
  2. A phone label NAME for "Say my name first", so a refusal is not PHONE; CAMERA only when a
     photo was taken.
  3. The fake backend takes 1.5 s, a clock goes into the route, and there are markers for
     `(down)`, `(spent)`, `(mute)` and a tap.
  4. Add the exchanges below. All 28 in the first block pass today on both halves (run). The four
     in the second block fail today and each is an open finding or a decision to make.
  5. Generate the results table from the run, and add the procedure and a blank table for the
     live run (which needs the owner's yes before it costs anything).

  Pass today:

      room | SILENT | - | Operator said to hold.
      room | SILENT | - | Operators are standing by.
      room | SILENT | - | Operator, who wrote Moby Dick? / Thanks, Operator.
      question | ASK | MODEL | Hey there Operator, what's the capital of Australia?
      question | ASK | MODEL | Excuse me, Operator, how many feet are in a mile?
      question | ASK | MODEL | Operator, note: buy milk
      question | STOP | - | Hey Operator, never mind
      question | STOP | - | Operator, cancel
      question | STOP | - | Operator, stop.
      question | ASK | SEARCH | Hey Operator. / (3s) who do the Chiefs play next?
      follow-up | ASK | MODEL | Operator, who wrote Moby Dick? / Operator, say that again
      follow-up | ASK | MODEL | Operator, who wrote Moby Dick? / (7s) when was he born?
      follow-up | SILENT | - | Operator, who wrote Moby Dick? / (9s) when was he born?
      misheard | ASK | MODEL | Operater, what's the capital of Australia?
      misheard | ASK | MODEL | Hey opperator how many feet are in a mile
      phone | PHONE | - | Operator, who wrote Moby Dick? / what time is it?
      memory | SILENT | - | Operator, remember that Dana prefers email / Operator, forget about Dana / yes
      memory | ASK | WEATHER | Operator, remember that Dana prefers email / Operator, forget about Dana / Operator, yes or no, will it rain tonight?
      memory | ASK | MODEL | Operator, remember that Dana prefers email / Operator, forget about Dana / Operator, yes / Operator, forget about Dana / Operator, yes
      memory | ASK | MODEL | Operator, remember that Dana prefers email / Operator, forget that / Operator, forget about Dana / Operator, yes
      memory | ASK | NAME | Operator, remember that Dana prefers email / forget that
      memory | ASK | NAME | Operator, remember that Dana prefers email / forget about Dana
      memory | ASK | MODEL | Operator, remember that the garage code is 4417 / Operator, what's the garage code?
      camera | ASK | MODEL | Operator, who wrote Moby Dick? / what am I looking at?
      weather | ASK | WEATHER | Operator, what does the weather say?
      weather | ASK | SEARCH | Operator, what's the weather in Zorbville tomorrow?
      weather | ASK | SEARCH | Operator, what's the weather in Springfield?
      weather | ASK | SEARCH | Operator, what was the weather yesterday?

  Fail today (at e77b910; the first two should pass after 0bcc37e if its fixes hold):

      memory | ASK | MODEL | Operator, remember that my carpenter is Bob / Operator, forget the car / Operator, yes
      memory | ASK | MEMORY | Operator, remember that Dana prefers email / Operator, what time is it? / Operator, forget that / Operator, forget about Dana / Operator, yes
      room | SILENT | - | Operator, who wrote Moby Dick? / Dana, can you pass the salt?
      room | SILENT | - | Operator, who wrote Moby Dick? / what do you think, Dana?

  The last two are a decision: today a question to somebody else in the 8 s after an answer goes
  to the model. My view is that a line that opens with another person's name, or ends with one,
  is not for Operator.

### F-191 [MAJOR] The new screens: what I saw, and what is missing
- Status: VERIFIED
- Round 22 stock-take (079ddab): closed. Each item is done or carried in F-232 and F-233; 38 pictures are committed.
- Round 13 (ede8a4b): the reference pictures are committed and CI verifies them (20 pictures, green at ede8a4b). Everything else in this finding stands and is carried, with the code review, into F-230 to F-233.
- Commit: 99ac3d1   File: app/src/main/kotlin/com/operator/app/ui/{HomeScreen,Orb,FirstRun,SettingsSheet,Front}.kt;
  app/src/test/.../ui/ScreensTest.kt; .github/workflows/android.yml
- I pulled the twenty pictures out of the CI log and looked at each. This is a real change for the
  better: one orb, one line of words, a chip for the glasses, a mute button, and six settings. The
  orb states read at a glance (dim and small asleep, ring when heard, open ring thinking, grey
  with a struck mic when muted, amber ring for trouble). The privacy text is plain and honest.
  What is wrong or missing:
  - **CI is red on main because of this commit**: the screen check compares against pictures that
    were never committed (`app/src/test/snapshots` does not exist). Commit them. (7fa86d9's
    message suggests this was done; to be checked in round 13.)
  - **There is no visible way to stop.** Once started, the only ways to stop listening are a long
    press on the orb, which nothing on the screen mentions, and the notification. Someone who has
    never used it cannot find "off". Mute is visible; stop is not.
  - Speaking looks the same as waiting in a still picture: same orb, and the words "Tap to stop".
    Fine if it moves; make sure it is distinct with animations off too (a ring or bars).
  - First run: step 2 ("Put your glasses on") is two lines of text and a black screen; step 3 has
    the headline "Say 'Hey Operator, can you hear me?'" and directly under it "Say 'Hey
    Operator'", which reads as two different instructions. No step shows where the user is in the
    three. The orb belongs on all three.
  - Settings: "Voice", "Privacy" and "Memory" show no value and no sign that they open. "Voice"
    offers no choice of voice (R-20 listed Voice as a setting). The privacy text names
    "OpenRouter" with no word on what it is.
  - At 200 % text the "Settings" link is half off the bottom of the home screen (it scrolls, but
    nothing shows that it does), and the first-run button is below the fold.
  - The old screen is still what Diagnostics shows; that is what R-20 asked for.
- Suggested fix: a visible Stop (for example the mute button's neighbour, or "Stop" beside
  "Settings"), and say "hold to stop" in the orb's accessibility label; one instruction on step 3;
  step dots; chevrons or values on every settings row; a real voice choice or drop the row.
- Not yet reviewed: the code behind these screens, state survival, the Compose tests, TalkBack
  labels beyond the orb. That is round 13, with de0627b, 7fa86d9 and fa3f1b8.


### T. Round 12, part 2 (0bcc37e): "when unsure, change nothing" re-checked

A sub-review refreshed its harness to this commit (77 of the repo's tests running offline) and
drove the real tracker, phone tools, reminders and memory code. "Run" is real output.

### F-200 [BLOCKER] An un-named line can still change things: a question heard in two pieces deletes the reminder just set
- Status: VERIFIED
- Round 14 (f6555a3): about 150 sequences replayed through the real tracker, controller and tools: no un-named line created, changed, completed, confirmed or removed anything. A bystander cannot silence or cancel an alarm. The resolved day and time are still said back for every named request (24 phrases at four clock times, the night before the clocks change included). What is left is in F-260 and F-261.
- Commit: 0bcc37e   File: app/.../tools/LocalTools.kt:83-89,157-159
- What goes wrong (run):
  - New in this commit. "Operator, remind me at 5 to call mom", "I'll remind you in 1 hour: call
    mom." Then anyone says "what time" ... "is it" in two breaths, with no name. The joined line
    is a clock question, which is allowed un-named, and it carries `continues = true`, so the
    code treats the reminder as the thing being re-said and removes it: "It's 4:00 PM.", and
    "Operator, what reminders do I have" answers "No reminder is set." The same happens with a
    timer, and three minutes later, since nothing ages the "latest" reminder out. Said in one
    breath, the reminder survives.
  - A bystander's answer to "When should I remind you?" or "For how long?" is taken with no
    read-back: un-named "at nine" gives "I'll remind you at 9:00 PM: call Dana."; "two hours"
    starts a timer; "three" sets an alarm for 3 am.
  - The read-back for un-named words accepts an un-named yes, so two lines from anyone write the
    reminder's text; an un-named "no" loops "Then what about?" without limit.
- Suggested fix, and the answer to your question ("say so if you want the name there too"):
  **yes.** Three rounds have each closed one un-named path and opened another, because the rule
  has exceptions. Make it one rule with none: **without the name, nothing is created, changed,
  completed, confirmed or removed.** An un-named line may be answered only when answering changes
  nothing and reveals nothing private (the clock, the date, time left). The missing time, the
  missing words, and every yes need the name; "Operator, at nine", "Operator, call Dana",
  "Operator, yes". When Operator has asked a question and hears an un-named reply, it says once,
  in the phone's voice, "Say my name with that." That costs the user one word and removes this
  whole class. The continuation case is then covered by the same rule: a continuation never
  removes anything unless the whole joined line was named.

### F-201 [BLOCKER] A memory can still be deleted by a yes meant for something else, and a secret said first is spoken aloud
- Status: VERIFIED
- Round 14 (f6555a3): replayed through the real `/decide` route: a "yes" after anything else Operator said deletes nothing; the summary gives counts only; the confirmation uses only the user's own words; "forget the car" no longer matches "cares"; voice-stored memories are private and reach neither an unasked nor an un-named prompt in any mode. There is no other voice write path. What is left is in F-260 and F-261.
- Commit: 0bcc37e   File: backend/.../memory/MemoryVoice.kt:60-72,86,140,149,158-162,191; decision/DecisionRoutes.kt:141-142;
  memory/MemoryScopePolicy.kt:27-28
- What goes wrong (run):
  - "Operator, forget the garage code", "Forget the one about the garage code, saved today? Say:
    Operator, yes." Then an un-named "what's the weather in Paris" is answered by the model,
    ending in a question. "Operator, yes", meant for that, answers "Forgotten." Un-named questions
    and Operator's own unasked remarks do not advance the turn number, so there is no gap, and
    the route hands every named line to the memory code first and ignores what it was a reply to.
    The window is 30 s for a yes and 60 s for "forget that".
  - A secret stated value-first is treated as the subject. "Remember that swordfish is the wifi
    password", then "what do you know about me": "I remember 14 things: your SSN, your wife,
    Swordfish, ...". "Forget my password": "Forget the one about Swordfish, saved today?"
  - The confirmation can say more than the user did: "forget the drawer" gets "Forget the one
    about your herpes medication, saved today?"; "forget Dana" gets "... about your affair with
    Dana ...". The summary speaks subjects such as "your SSN" and "your HIV test".
  - Forget still matches another word through the plural rule: with only "Dana cares about being
    on time" stored, "forget the car" asks about "the car" and a yes deletes it; "forget the
    plan" deletes "The planes leave from gate 12".
  - After a gap drops a pending deletion, the "Operator, yes" the user was told to say goes to
    the model and nothing says the memory was kept.
  - With speaking up unasked on, room talk still retrieves sensitive memories that have no digit:
    "what was that test result" hands the model "My HIV test was negative"; likewise the spare
    key, a salary, a diagnosis, a maiden name. (Whether the model says them is not measured.)
- Suggested fix: a pending deletion and "just stored" end whenever Operator says anything else,
  and a yes that is a reply to another question is never taken. The confirmation and the summary
  use only words the user just said or a neutral handle ("the one you saved today at 3:40",
  "two saved today, five older"), never the stored subject. "s" and "es" endings only where
  English has them. A yes with nothing waiting is answered by the memory code: "Nothing was
  waiting. Nothing was forgotten." Unasked retrieval gets only memories the user marked as fine to
  bring up; the default for anything stored by voice is "only when I ask by name".


### U. Round 12, part 3 (b3f3aab, 510e4a2): phone calls, words for the ear, the calendar, waiting times

A sub-review compiled `:core` and the phone tools from e77b910, ran about 210 strings through
`SpeakableText`, drove the calendar and timing code, and ran 95 one-line changes against the new
tests (38 passed unnoticed). "Run" is real output; "read" is code reading.

### F-210 [MAJOR] Phone calls (R-43): no sign when it goes quiet or comes back, and START during a call does nothing
- Status: VERIFIED
- Round 26 stock-take (9439464): closed off the hardware: nothing is left in code; its rows for the plug-in page are in F-400. The dropped-question sentence opens no window and does not survive a stop. Accepted as stated limits: Operator speaks over a talker after two seconds; a reminder due during a call while Operator is stopped arrives as a notification.
- Round 14 (6160378): fixed in code (HW for every sound): a tone at both edges, "I dropped your question when the call came in.", START during a call waits and the notification says so. Left: that sentence opens an 8 s un-named follow-up window after the call and is kept across Stop, so it can be said at a later start; the three items the reply lists as open; no test for any of it.
- Commit: e77b910   File: app/.../audio/CallMonitor.kt; app/.../di/OperatorContainer.kt:265,361-377,493;
  app/.../audio/GlassesAudioCoordinator.kt:41-46; app/.../transcription/TranscriptionService.kt:91-96
- What goes wrong (read):
  - When a call starts the microphone closes, speech is cut, and the question in flight and the
    conversation are dropped. When it ends the microphone reopens by itself. Neither edge makes a
    sound, and the dropped question is never mentioned.
  - START pressed during a call: the service starts, is refused the microphone, and stops itself.
    No words, no sound, and it does not start when the call ends. (The reply says "refused, as it
    is while muted"; START while muted unmutes and starts.)
  - After 2 s of waiting for a talker Operator speaks over them anyway; in a noisy room every
    answer is 2 s later.
  - A reminder due during a call is not said afterwards if Operator was stopped.
  - Nothing outside the pure `onCall()` function has a test. Deleting the line that registers
    Operator's own recording (`OwnRecordings.add`) leaves every test green, and without it
    Operator would take its own glasses microphone for a call and silence itself.
- **HW, first thing on plug-in day:** after START with the glasses on, check the log for "On a
  call: Operator is out of it". If Android reports Operator's own recording under a different
  session id, or the Meta AI app holds a call-style recording while the glasses are connected,
  Operator is deaf from the first second with only a notification to say so.
- Suggested fix: a short sound on both edges and "I dropped your question when the call came in";
  START during a call keeps the session and opens the microphone when the call ends; a test that
  Operator's own recording is not a call.

### F-211 [MINOR] Words for the ear (R-44): ranges of money and temperature are garbled, and "go on" is ignored
- Status: OPEN
- Round 26 stock-take (9439464): left: the symbol form takes another rule: "It is 70°F - 8°F above average." is spoken "70 degrees to 8 degrees above average" (`SpeakableText.kt:37` runs before the guard); "35 degrees - 30 degrees below zero" keeps its dash. Everything else listed is right.
- Round 25 (936bdec): the four listed sentences are right. Misses: "70°F - 8°F above average" is still read as a range (the symbol form takes another rule); "35 degrees - 30 degrees below zero" keeps its dash.
- Round 24 (a991471): "30 degrees - 35 degrees below zero" is a range again. New miss: "It is 40 degrees - 8 degrees above average." is now spoken "40 degrees to 8 degrees above average" (it was right before). A range needs the second number to be the larger.
- Round 23 (f8fabd2): "5 degrees - 3 degrees colder" is right; the exclusion is too wide: "30 degrees - 35 degrees below zero" and "60 degrees - 65 degrees above normal" are ranges and are no longer read as "to". "make it 350 degrees" is ignored; "make it 50%" un-named still draws the nudge (the symbols are stripped before the match).
- Round 21 (6fa6cc2): "cancel that please", "okay, cancel that", "please cancel", "never mind, thanks" and seven more mannered forms now behave as their plain forms do in every situation (run). Left: "No, more.", "5° - 3 degrees colder", the un-named "That's enough, tell him to stop."
- Round 19 (27058dc): the listed strings are right now ("5 to 10 million dollars", "5 to 10 percent", "5 dollars per month", "20 dollars, 5 left", "5 euros and 50 cents"); the earlier input files show only improvements. Left (run): **"Operator, cancel that please"**, "Operator, okay, cancel that", "Operator, please cancel", "Operator, never mind, thanks" are now dismissals: the falling tone plays and the reminder stays set, because the politeness words are stripped for "is it a dismissal" and not for "does it take something back" (c3b30a5 may have changed this; being checked). "No, more." is now a dismissal (the comma is removed). A spaced dash before a percentage joins unrelated numbers: "High 45, low 15 - 60% chance of snow." is "low 15 to 60 percent chance". Still wrong: "$3.19-10 cents less", "It is 5° - 3 degrees colder", "$5-7pm", "$20-30 minutes". Un-named "That's enough, tell him to stop." is now sent as a question.
- Round 15 (4ede81d): thirteen outputs changed, all for the better; spaced dashes are ranges only between two prices or two temperatures. Still wrong (run): "$1.00 million" is "1.00 million dollars"; "€5,50" is "5 euros,50"; "US$5" is "US5 dollars"; "a 5-10% chance" and "5 - 10%" keep the dash; "$5/month" is "5 dollars/month"; "$5 to $10 million" is "5 dollars to 10 million dollars"; "75°F—20% chance" (unspaced dash) is "75 degrees to 20 percent chance"; "$20-5 left" is "20 dollars to 5 dollars left"; "It was $3-2 at the half." is "3 dollars to 2 dollars"; "$0.50 tip" is "50 cents tip". "No more." and "That's enough." are dismissals now, but not "Enough!", "That is enough.", "Okay, that's enough.", "No more, thanks."; and "that's enough about that, what about tomorrow" loses the follow-up. None of the `AsksForMore` or dismissal changes has a test (six of seven changes pass).
- Round 14 (4ce4247): run on about 240 strings: every earlier case is right or unchanged, "go on" and its kin are follow-ups, and room lines that start the same way are not. New faults: the price range now eats the next number: "Gas is $3.19 - 10 cents less than last week." is spoken "19 cents to 10 dollars cents less"; "Tickets are $20 - 5 left." is "20 dollars to 5 dollars left."; "$1.5-$2 million" is "1.5 dollars to 2 million dollars"; "$3.50 tip" is "3 dollar and 50 cents tip"; "High of 75° — 20% chance of rain." is "75 degrees to 20 percent chance". "No more." after an answer is now a request for more and earns six sentences; so are "Go ahead.", "Carry on.", "then". A range only when unspaced or when both ends carry the sign; "no more" is a dismissal.
- Commit: e77b910   File: core/.../tts/SpeakableText.kt:34-72; core/.../conversation/ConversationTracker.kt:169-175;
  core/.../decision/AsksForMore.kt
- What goes wrong (run):
  - "$3.50-$4.00" becomes "3 dollar and 50 cents4 dollars". "It costs $5-$10." becomes "It costs 5
    dollar-10 dollars." "Highs of 70°-75°." becomes "Highs of 70°minus 75 degrees." "$1.50" is "1
    dollars and 50 cents", "$1.00" is "1 dollars", "1°" is "1 degrees", "$5 bills" is "5 dollars
    bills". "€5", "£10", "50¢", "$.99" are untouched. Weather and prices are the commonest answers.
  - Times, plain numbers, dates, scores, road numbers and phone numbers are left as written
    ("2:30 PM", "24-17", "I-70"); nothing reads them wrongly, and nothing writes them for the ear
    either. That is left to the model's instructions, unmeasured.
  - In the 8 s after an answer, "Go on.", "Keep going.", "Continue.", "More." without the name
    are room talk: no chime, no answer. "Tell me more" works.
  - Six sentences are given to questions that did not ask for more: "how do you spell necessary",
    "tell me more about the weather in Denver" (a new question), "does the rain continue
    tomorrow". Not counted as asking for more: "why", "and then?", "give me more", "the long
    version".
  - The two-sentence cut still breaks at abbreviations not on its list: "Take Maple Rd. north to
    Blvd. St. Germain. Turn left." is spoken as "Take Maple Rd. north to Blvd."
- Suggested fix: ranges before single values; singular only for exactly one; accept what
  `AsksForMore` matches as a follow-up in the window; anchor `AsksForMore` to the whole utterance;
  never cut after a capitalised abbreviation of four letters or fewer followed by a capital.

### F-212 [MAJOR] The calendar (R-42): holidays crowd out appointments, titles can reach the model, and a reading cannot be stopped
- Status: VERIFIED
- Round 26 stock-take (9439464): closed off the hardware: nothing is left in code; its rows for the plug-in page are in F-400. Every listed question parses and answers; "at 11" at noon with the meeting still running gives the meeting; two things at three are listed and nothing is removed. Six ordinary wordings that still go to the model ("any meetings today", "what's scheduled for Friday", "what's happening tomorrow") are in F-400.
- Round 25 (936bdec): the three questions are the calendar again. Miss: "what meetings are scheduled for Friday".
- Round 24 (a991471): "at 9" at 10:15 is right in every case run (this morning's only while it is still going on). Over-corrected: "what appointments have I got on Monday", "what meetings are there tomorrow" and "how many meetings" are no longer calendar questions; they were.
- Round 23 (f8fabd2): four more questions answer from the calendar. Side effects: "what events are there tonight" is now the calendar (it may be about the town); "am I free at 9" asked at 10:15 is now 9 this morning (the 90-minute grace is too wide: it was meant for a meeting still running).
- Round 21 (6fa6cc2): "cancel my 3 o'clock" with one alarm or reminder at three asks first and names it; meeting notes, agendas, rooms and links are no longer the calendar; "at 11" at 11:30 is the meeting going on. Left: with an alarm and a reminder both at three it says "I can only read your calendar, not change it."; "at 11" at 12:00 sharp with the meeting still running answers for 11 PM; the "at 11" fix has no test; the questions that still go to the model.
- Round 19 (27058dc): the privacy of all four answer kinds is tested now (removing the flag from any one fails); "an appointment", "a call tomorrow" parse; an overnight event reads "until 6:00 AM"; find says how many more; 12 a.m., 12 p.m. and minute 99 are tested; no reminder request is eaten by the calendar. Left: the "I can only read your calendar, not change it." sentence takes requests that are not about the calendar ("put the meeting notes in my memory", "create a meeting agenda for Monday", "add a meeting note"; and with a 3 o'clock alarm set, "cancel my 3 o'clock"); "what do I have at 11" asked at 11:30 during an 11 to 12 meeting answers for 11 PM; still to the model: "am I available tomorrow", "what are my meetings", "how many meetings do I have today", "am I free now"; un-named "When is my flight?" in the room draws a spoken "Say my name first"; 42 earlier one-line changes and 9 new ones still pass. (5) the phone's voice: HW.
- Round 14 (dd43267): the privacy half is fixed and run: a calendar answer is marked private where it is made and reached neither the paid voice, the transcript, the next question's context nor a rating on any path tried; the earlier race is gone; appointments come before all-day entries ("Today: Dentist at 2:30 PM; Review at 4:10 PM; and 4 all-day."); the un-named gate covers the new handlers. Left: (1) F-280; (2) only the day reading's privacy is tested: removing `private = true` from the "at three", "found appointment" or "next" answers passes every test and would send titles to the paid voice, the transcript and the database; (3) still to the model, which knows nothing of the calendar and may invent: "do I have an appointment today" (the pattern lacks "an"), "do I have a call tomorrow", "what time is my meeting", "when is my flight", "do I have anything after 5", "am I free", "how does my week look", and "cancel my 3 o'clock" / "add a meeting at 3" / "move my dentist appointment": a named question about my appointment, meeting, calendar or schedule that does not parse should get the phone's "I can only read your calendar, one day at a time"; (4) wrong readings: an event that spans midnight is read under the next day with yesterday's time; at 3 PM "am I free at 9" answers for 9 AM today; find says nothing of a second match and searches "job" for "my job interview"; (5) the phone's voice is whatever text-to-speech engine the phone has, and if that voice needs the network the titles go to its vendor: choose one that does not, or do not read aloud (HW); (6) 53 of 89 one-line changes pass, including "12 p.m." becoming hour 24 and minute 99, which would crash.
- Commit: e77b910   File: app/.../tools/LocalTools.kt:30,64,100-116; app/.../tools/CalendarReader.kt:41;
  app/.../decision/DecisionController.kt:263,298-304; app/.../transcription/ListenController.kt:215
- What goes wrong:
  - (run) On a day with a holiday, a birthday, "Week 1", "Out of office" and two appointments:
    "Today: New Year's Day, all day; Dana's birthday, all day; Week 1, all day; Out of office, all
    day; and 2 more." The appointments are never said.
  - (run, with the path read) The rule that titles stay off the computer compares the spoken
    string with one remembered string. Two calendar answers close together, with the phone's voice
    not ready in 1.5 s, and the first is kept word for word in the transcript and sent with every
    question for ten minutes. A thumbs-up on a calendar answer stores its titles in the database.
    When the phone's voice is not ready the titles go to the paid voice (the ADR admits this one).
  - (read) While the phone's voice reads the calendar the microphone drops every frame, so
    "Operator, stop" is not heard, and the STOP control only stops the paid voice. Up to four
    events of private text on open-ear glasses with no way to cut it short but mute.
  - (read) After two refusals Android stops showing the permission question; Operator still says
    "Open Operator on your phone and allow it", and the app then shows nothing.
  - (run) Not understood, so left to a model that is never told a calendar exists: "do I have a
    meeting at 3", "am I free at 2", "when is my dentist appointment", "what does tomorrow look
    like". Read as calendar though they are not: "what's the schedule", "what is on the agenda".
    The un-named gate holds: without the name, "what's on my calendar today" gets "Say my name
    first".
- Suggested fix: appointments with a time first, all-day ones counted ("and four all-day"); mark
  an answer private where it is made, not by comparing text later, and keep it out of the
  transcript, ratings and the paid voice; STOP and a heard dismissal stop the phone's voice too;
  a Settings link when the question can no longer be shown.

### F-213 [MINOR] Waiting times (R-45): not every answer is measured, failures are filed as quick phone answers, and 11 s is under the project's own search time
- Status: OPEN
- Round 26 stock-take (9439464): left: **"Still looking." closes the microphone for about a second** (`CuePlayer.kt:144,155`: it is said through the deafening path), so "Operator, never mind" said over it is not heard. Say it without closing the microphone, as the tones are. No test that a silent ending closes the time measurement (container wiring).
- Round 19 (27058dc): done: the measurement ends when nothing is said; the Alamo question no longer gets the memory wording; a test holds the phone's limit above the computer's. Left: "Still looking." closes the microphone while it is said; the first two have no test.
- Round 14 (6160378): fixed: counted from the last word; failures and memory have their own kinds; 15 s / 16.5 s with "Still looking." at 8 s, once, in the phone's voice, not over the answer; a timed-out memory command says "I'm not sure it went through. Ask me what I remember before you try again." Left: a question that ends in silence still voids the next measurement; "Still looking." deafens the microphone for about a second, so "never mind" said then is lost; the memory wording is also given to "do you remember the Alamo?"; the 16.5 s can be set below the backend's 15 s with tests green.
- Commit: e77b910   File: app/.../decision/ResponseTimes.kt:18-22; OperatorContainer.kt:345,349,480-482;
  ListenController.kt:233; core/.../config/OperatorConfig.kt:78,203; backend/.../decision/ModelDecisionEngine.kt:144,237,325
- What goes wrong:
  - (run) A question that ends without speech (failure tone, unreachable, refused) leaves the
    timer waiting, and the next question within 30 s is not measured: exactly the retry after a
    failure. The timeout apology is filed under "on the phone": "80 % within 14300 ms". Memory
    replies and "Which town?" land in the same bucket.
  - (read) The clock starts when the segment closes, which is the last word plus the 700 ms pause
    allowance, so every figure is about 0.7 s better than what the user lived. The reply says the
    12 s are counted from transcription; the worst silence after the last word before "That took
    too long" is about 36 s (0.7 + 13 upload + 12.5 + 2 waiting for a talker + 8 for the voice).
  - (read) The backend deadline went from 15 s to 11 s. The reply to F-014 said "15 s, not 12:
    searched answers measured up to 8.4 s live, and the fallback needs room". A rewrite plus 8.4 s
    is over 11. When the model asks for a search the first look must now return within 5 s.
    `OPERATOR_ANSWER_DEADLINE_SECONDS=15` is silently clamped to 11.
  - (read) A memory command that runs past the phone's 12.5 s is reported as "That took too long.
    Try me again." while the backend still stores or deletes; trying again does it twice.
- Suggested fix: close the measurement on every ending and give failures their own bucket; start
  from the last word; keep 15 s on the searched path until there are live numbers, and say "still
  looking" at 8 s instead of giving up; a changing command is never retried blind.


### V. Round 12, part 4 (261ee86): weather acceptance re-run

### F-220 [MAJOR] Weather: two rules short, and the last fix sends plain home questions to search
- Status: VERIFIED
- Round 26 stock-take (9439464): closed. The six time phrases ("at bedtime", "at half past six", "at some point today", "in a little while", "on my birthday", "by the time I get home") get the home forecast without "In Salina:" on the real route. Plain times that go to search instead ("at dinnertime", "at twenty past four", "at sundown") are allowed by the bar and noted in F-400.
- Round 20 (c3b30a5): the lists are gone and the result is the one accepted: the town is said for any place-like phrase (30 of 130 plain questions, nearly all "at the office" kind), never missing where home was assumed (0 of 40), "In Normal: Normal highs near 79." Left, small: it is said for "at bedtime", "at half past six", "at some point today", "in a little while", "on my birthday", "by the time I get home". Accepted as good enough off the hardware; this finding closes when those time phrases are in.
- Round 19 (1e1285b): ten of the fifteen places carry the town again; no prefix without a forecast. Left (run): "first landing state park", "the general store", "the bed and breakfast", "the work site", "the weather station" still lack it; "practice", "pickup" and "on the news" still carry it, contrary to the reply; new false ones: "weather on Easter Sunday", "over the Christmas holidays", "in the summer months"; 31 of 130 plain questions in one set carry it (the office, the patio, my commute, the drive home); home "Normal" with the answer "Normal highs near 79." gets none (a sentence-initial capital passes for the name). None of the prefix logic is pinned by a test. As with F-271: the word lists will not converge. Say the town whenever home was assumed for any "at/on/in + place" phrase that is not a bare time word, and accept "In Salina:" on "at the office"; it is true and costs two words.
- Round 17 (f052559): "In Salina:" is now put there in code, after the cut and the speech clean-up, when home was assumed for a place not understood and the answer does not name the town; plain questions carry it 1 time in 67 (was 10); every silent case on the cost list carries it. Left: the new exclusion words match as prefixes, so real places lose it: "weather at easter island", "at christmas mountain", "at sunset point", "at the summer house", "at the fall festival", "at lunch creek": exclude those words only when nothing but a time word follows. Still prefixed though not places: "at midday", "at recess", "on trash day". A refusal gets the prefix too ("In Salina: I couldn't check the forecast right now."). Home "Normal" or "Mobile": the word in the answer counts as the town.
- Round 16 (0be9c30): the instruction is in: when a place was said, not understood, and home assumed, the model is told to open with "In Salina:". 39 of the 40 silent cases now carry it. Left: (1) it is a request to the model, appended two lines above "live data not about what was asked means search"; make it certain in code: carry the flag, and prepend "In <Town>: " to the answer when the text does not already contain the town. (2) It is also put on ordinary questions: "will it rain on Christmas Day", "weather on Thanksgiving", "will it snow in December", "any rain in the forecast", "will it rain on us", "at kickoff", "on game day": 48 of 137 plain questions in one set. Every weather answer opening "In Salina:" is tiresome: holidays, months, ordinals, "us", "the forecast", "a bit" are not places. (3) Missed: "at six flags" ("six" is taken for a number), "what's the weather there", "across the river". (4) A test passes when the forecast is replaced by the instruction alone.
- Round 15 (475e924), real output, and the replay checked against the real engine on 4,059
  decisions: **the three items are done, and Phase 4 is accepted off the hardware.**
  - The listed 158 from ten homes: 0 wrong, 0 needlessly searched. The earlier attack sets: 0
    wrong. All fifteen items from round 14 are fixed. No plain question gets another town's
    forecast (174 tried). The list runs through the real decision path
    (`WeatherSentencesTest`), byte-identical to the file I committed, no expectation changed.
    Putting the old alert rule back now fails a test.
  - What keeps this finding open is the cost the reply admits, which is larger than stated and
    silent. After "at the / on the / my / our", anything not on the away list is home. In small
    letters, 31 of 146 away places get home's forecast (9 one commit ago): "at the lake of the
    ozarks", "on the outer banks", "at the national mall", "in the bay area", "at the ranch",
    "at the state fair", "at the vacation house", "at the ski lodge", "at the hunting lodge",
    "at my daughter's college", "at the place we're staying". About fourteen of those are
    common nouns no transcriber will ever capitalise. New wrong answers from this commit's
    word lists: "what's the weather on vacation" and "will it rain on maui all day" (the
    "... day" rule). And nothing tells the model to say the town with a home forecast, so the
    user hears "Seventy-nine with showers" and cannot know home was assumed.
  - **One change ends this class, and the lists can stop growing:** when the question carried a
    place phrase that was not understood and home was assumed, the forecast text tells the model
    to open with the town: "In Salina: ...". A wrong assumption is then heard at once and costs
    one more question. With that in, and tested, this finding closes.
  - Smaller: "she's in Tulsa" is not taken as the answer to "Which town do you mean?"; single
    ordinary-word towns in small letters ("weather in surprise", "in normal", "in hope") get
    home; "Denver and what about here", "Denver or where I am" give Denver only; five new
    needless searches from the high/low rule ("what's the weather in high winds"); 15 of 41 new
    one-line changes pass every test, among them removing "vacation" from the day list, which
    would fix a wrong answer.
- Round 14 (8f6de1a), real output from ten homes:
  - **The listed 158: 0 wrong, 0 needlessly searched.** "At lake tahoe", "on the coast", "where
    we're going", the filler openers and "high temperature today" all behave. Only the two weather
    emergencies outrank the warnings, and a Storm Surge Warning is no longer hidden.
  - **New wrong answer made by this commit:** "high", "low" and "outlook" were added to the list of
    weather words, so "weather in high point" (a city of 110,000), "in high point north carolina",
    "in high springs", "in low moor", "in Outlook" now get **home's forecast**; one commit ago they
    were looked up. Still home's forecast: "weather at our cabin", "at my cabin", "at my
    sister's" ("our" and "my" count as at home), "At lake tahoe what's the weather" (capital
    "At"), "weather to the east", lower-case "winter park", "winter haven", "national city".
  - **39 plain home questions that got the forecast one commit ago are now searched**: "will it
    rain on me", "on us", "on the parade", "at practice", "at the ballpark", "at the house", "at
    the farm", "at the football game", "on the golf course", "on Mother's Day", "on game day",
    "where I'm standing". Still searched from before: "Today's weather", "Tomorrow's weather",
    "Tonight's forecast", "Current weather", "Hourly forecast", "Also, ...", "Sorry, ...",
    "Wait, ...", "Raining today?", "High today?". "High today?" is in the test's list of plain
    questions and passes, because the test asks only the place-finder; the real route searches it.
  - Half answers left: "Denver and then at home", "and also here", "as well as here".
  - 37 of 93 one-line changes to the new lines pass every test. Putting the old alert rule back
    passes every test. Two of the 158 are in the new eight-home test.
  - **The list is committed: `docs/review/weather-sentences.tsv`** on this branch (158 rows:
    sentence, expected class, note). It passes at 8f6de1a from all ten homes.
  - What is left, and then Phase 4 is accepted off the hardware:
    1. A name that is in the town table wins over every word list, in any case ("high point",
       "winter park"). Look the words after the lead up first; consult the lists only when nothing
       matches.
    2. The 39 back to the forecast. The lists are fighting an open vocabulary in both
       directions; one way out is to treat "the/my/our + thing", "me", "us", a day or an occasion
       as home unless the thing is in a short list of away words (cabin, lake house, coast,
       sister's, mom's, parents').
    3. The tsv as a test through the real route (forecast, search, ask), not the place-finder
       alone, from eight homes; and a test for the alert ranking that fails on the old rule.
- Commit: 261ee86   File: backend/.../weather/Places.kt:100,135,140,144,228-235,294,314; weather/WeatherService.kt:140-146,216-222;
  backend/src/test/.../weather/PlacesTest.kt
- What goes wrong (real output, 158 listed sentences and about 700 attack inputs from ten homes):
  - **Still home's forecast for somewhere else** (the bar): a lower-case place after "at", "on" or
    "to": "weather at lake tahoe", "at yellowstone", "at disney world", "at wrigley field", "on
    maui", "on the coast", "at the cabin", "at grandma's", "overseas", "abroad", "in the US", "in
    martha's vineyard". And "where": "what's the weather like where we're going", "where I'm
    from", "where we're staying". These answer with the home town's forecast as if that were the
    answer.
  - **New in this commit, the other way:** a home question that opens with a filler word and a
    comma is searched instead of forecast: "Well, what's the weather", "Um, ...", "Oh, ...",
    "Yeah, ...", "No, what's the weather tomorrow". So are "what's the high temperature today",
    "what's the low tonight", "what's the overnight forecast", "Temperature today?". Searching is
    allowed by the bar, but these are the commonest weather questions there are, and the search
    path is the one that misnamed days. They were forecast one commit ago.
  - Half answers: "what's the weather in Denver versus here", "at home and in Denver": Denver only.
    "weather in Miami OK" is Miami, Florida; "weather in Salina OK" from Salina is Salina, Kansas.
  - "weather at my mom's house" goes to the model with search forbidden, so the only possible
    answer is a refusal.
  - Alerts: any event ending in "Emergency" is said before a Tornado Warning, which includes
    Child Abduction Emergency and 911 Telephone Outage Emergency; four are named per line, and a
    Storm Surge Warning can be the fifth.
  - The reply says the listed sentences are in `PlacesTest` from eight homes. 61 of the 158 are;
    74 are not in the file at all, all 19 lower-case ones among them. 24 of the earlier one-line
    changes and 9 new ones still pass every test.
- Suggested fix:
  1. After "at", "on", "to": a word that is not on a short list of things that are where the
     user is (work, home, school, church, the office, the game, the lake, the park, noon, night)
     is somewhere else: search. "where ..." unless it ends in "I am / we are / I live": search.
     "US", "overseas", "abroad", "the coast": search.
  2. Strip a leading filler and its comma before looking for a place, and let any adjective
     before "temperature", "forecast" or "weather" through ("high", "low", "overnight").
  3. "versus here", "and at home", "compared to home": search.
  4. Only Tornado and Flash Flood Emergency outrank the warnings.
  5. All 158 listed sentences in the eight-home test, as data, with the expected class
     (town, search, home, ask).
  **With 1, 2 and 5 done, Phase 4 is accepted off the hardware.**


### W. Round 13, part 1 (99ac3d1 to ede8a4b): the new screens, in code and in pictures

A sub-review read every file behind the new screens at ede8a4b and looked at all 20 committed
pictures. Nothing was built or run; on-device behaviour is inference and marked HW.

### F-230 [BLOCKER] The screen says the glasses are in use when they are not, and with no glasses Operator speaks out loud
- Status: VERIFIED
- Round 14 (4ce4247): the blocker is closed off the hardware. When the glasses leave, the microphone is really closed, uploads are cancelled, the answer is cut, and the screen, notification and tile say "waiting for glasses"; carrying on with the phone is a tap; nothing unasked is said on the phone; a car kit or earbuds are no longer named as the glasses; "Use the phone for now" says answers are out loud. What is left is F-250.
- Commit: ede8a4b   File: app/.../ui/OperatorUiState.kt:61; core/.../audio/HeadsetChoice.kt:11,20;
  app/.../audio/ContinuousMicrophone.kt:47; app/.../audio/AndroidStreamingSpeechPlayer.kt:52; app/.../di/OperatorContainer.kt:583-588
- What goes wrong (read; routing itself is HW):
  - The chip, the first-run step and Settings take the name of the first Bluetooth headset of any
    kind. Audio is only sent to a device whose name matches the glasses pattern. With a car kit
    or ordinary earbuds connected the chip shows the car's name with a lit dot, the words say
    "Say 'Hey Operator'", Settings says "Listening and speaking through <car>", and the sound is
    in fact the phone's microphone and whatever the phone plays media on.
  - With no glasses, answers and unasked remarks play on the phone's loudspeaker. That includes
    the middle of a session: the glasses' battery dies with the phone in a pocket, Operator
    reopens on "whatever is there now", keeps listening on the pocket microphone and answers
    aloud. "Use the phone for now" in first run does the same from the first minute without
    saying so. Reminders already refuse this, with the comment "A room has no business hearing
    it"; answers do not.
- Suggested fix: the chip and the texts come from the route actually in use. When the glasses
  leave mid-session: pause, chime, and a face "Glasses disconnected. Tap to carry on with the
  phone." "Use the phone for now" says that answers will be spoken out loud. Nothing unasked is
  ever said on a loudspeaker.

### F-231 [MINOR] Controls that strand, mislead or surprise
- Status: OPEN
- Round 30 (d6c8044): the home screen's control now reads "Settings · needs a permission" in amber while notifications or nearby devices are refused (picture `home-refused`; a test that it goes when allowed), and Settings opens on the notice. Left, minor: above font scale 1.0 the words are clipped (one line, no ellipsis; plain "Settings" already fills the row at 2x): shorten it or allow two lines, and add the large-text picture.
- Round 27 (f31aebf): half met: Settings says "Notifications are off for Operator, so there is no Stop or Mute on the lock screen, and reminders can only be said aloud." and "Operator isn't allowed to see nearby devices, so it may not find your glasses.", with a button to the phone's settings. But only inside Settings, in body text: a user who never opens Settings never learns. Put a small mark on the home screen's settings control (or one line under the orb) while either is refused. No picture of the new state is committed (the test asserts text only); a blocked notification channel is not detected.
- Round 26 stock-take (9439464): left: with notifications refused there is no Stop in the shade and nothing says so on the product screens; a refused Bluetooth permission is mentioned only in Diagnostics, and first-run step 2 offers Bluetooth settings, not the permission.
- Round 18 (d0261c2): returning from the phone's settings clears the locked button, and the rule's values survive rotation (read only; compiled by CI). Left as the reply says: telling the user that Stop is not in the notifications when those are refused, and a refused Bluetooth permission.
- Round 17 (32e7c51): the microphone is asked for alone; a second refusal is known at once. Left: a third dismissal (tap outside) locks the button to Settings with "Your phone won't ask about the microphone again", which is false, and it stays locked after the user fixes it in Settings until the app is swiped away: clear it on resume. Rotation mid-dialog loses the two values the rule needs, giving one dead tap. With notifications refused the listening notification and its Stop are invisible and the user is still not told. Nothing on the product screens mentions a refused Bluetooth permission.
- Round 16 (db09d4a): Diagnostics: the first touch shows the warning, the second opens. The warning appears above the button, so the button moves from under the finger.
- Round 15 (4975ec0): the permission change: a microphone refused for good is recognised only when Android answers in under 400 ms. (a) The second "Don't allow" makes it permanent, but the user took longer than 400 ms, so "Allow" is still shown and it takes a third tap: one more than before this change. (b) On a phone that takes 400 ms or more to answer without a dialog, "Allow" does nothing on every tap; the old fallback was deleted. (c) The microphone, Bluetooth and notifications are asked together, so with the microphone refused and the Bluetooth question dismissed each time, the user sees a Bluetooth question on the microphone step without end. The exact test is the rationale flag going from true before the request to false after it with no grant; use that, keep the clock as a second way, and ask for the microphone alone first. The rule's test pins the threshold only between 61 and 1,999 ms and passes with the rationale check removed.
- Round 14 (6160378): fixed: the caption keeps its minute by the clock and survives a silent decision; a tap while thinking means never mind. Wrong: the Diagnostics warning is inverted. In a release build it is shown before any touch, the first touch hides it and does nothing, the second opens Diagnostics. Two quick taps on the orb now mean ask, then never mind. The emulator test lost its only check that an orb tap reaches "asking".
- Round 14 (4ce4247): fixed: a visible Stop that ends the session and the service; opening the app no longer opens the microphone (only the "Tap to start again" notification resumes); the orb retries in trouble; the words follow the microphone and the computer; a reason under "Hear it"; light status icons. Left at this commit: first-run step 3 has no Stop; tile, widget and headset key in microphone trouble still chime and show "Listening..." for 8 s; a permanently refused permission needs two taps before the settings link shows, and two dismissals still read as blocked; while speaking, the words say "Tap to stop" (the voice) beside a button "Stop" (the session): call it "Stop listening". The caption minute and Diagnostics are answered in 85a78b6, being checked.
- Commit: ede8a4b   File: app/.../ui/HomeScreen.kt:86-158; app/.../front/Front.kt:52-74; app/.../MainActivity.kt:49,121-138;
  app/.../ui/OperatorViewModel.kt:156-210; app/.../decision/DecisionController.kt:344; app/.../di/OperatorContainer.kt:235-241
- What goes wrong (read):
  - **Still no visible way to stop.** Only the long-press and the notification. If the user
    refuses notifications in the first-run question, the long-press is the only stop there is.
  - **Opening the app reopens the microphone with no tap.** After a reboot, a force-stop or a
    system kill while listening, the next time the app is opened, days later, in a meeting, to
    change a setting, it starts listening; on "Talkative" it starts sending the room. The code's
    own comment says the talkative choice "takes effect at START, never by opening the app".
    R-22 asked for "was listening" to be remembered; it should be remembered as an offer ("Tap
    to resume"), not acted on, unless the stop was involuntary and minutes ago.
  - **A tap on the orb in trouble lies.** With a dead microphone or an unreachable computer, the
    tap chimes and shows "Listening..." for 8 s. It should retry the thing that is broken.
  - **"Say 'Hey Operator'" is shown when saying it will not work**: while the microphone is
    reconnecting (the notification says "Operator can't hear" at the same moment), while the room
    is being learned, while the computer is still being looked for, and while the phone's own
    voice is speaking (a tap then asks instead of stopping).
  - **Dismissing the permission question once** (tap outside it) is treated as "never ask again":
    the screen says "Your phone won't ask about the microphone again" and offers only the phone's
    settings.
  - **The caption's minute restarts** on rotation, on returning from Settings, and on reopening
    hours later, so an old exchange reappears for a fresh minute; and the caption with its thumbs
    is wiped by the next silent decision, before it can be rated.
  - "Hear it" under Voice does nothing, with no reason given, when muted or unreachable, and
    plays on the loudspeaker with no glasses. Thinking cannot be cancelled from the screen; a
    mistaken tap cannot be undone for 8 s.
  - Status-bar icons are dark on the always-black screen when the phone is in light mode
    (`enableEdgeToEdge()` with the automatic style). HW or emulator.
  - Diagnostics, reachable in release builds, still carries about 45 controls that change product
    behaviour (mode chips, the ambient toggle, EMERGENCY MUTE), which "How talkative" then
    mislabels.
- Suggested fix: a "Stop" control on the screen; resume as an offer; in trouble, tap retries; the
  words follow the real state of the microphone and the computer; mark "blocked" only after a
  second refusal; fade captions against the clock and keep the last spoken exchange apart from the
  last decision; a reason under "Hear it"; dark system-bar style; Diagnostics read-only outside
  debug builds, or behind a confirmation.

### F-232 [MINOR] The look: close on the home screen, not there on first run and Settings
- Status: OPEN
- Round 26 stock-take (9439464): left, seen in the committed pictures: at large text the caption's thumbs are cut by the bottom row; "... Tap to try again." stands directly above a "Try again" button; chip and Mute stack by font scale, not by measured width.
- Round 19 (27058dc): the pictures are in at 40bd02c and I looked at the ten that changed: step 3 titles follow the state, the trouble lines end "Tap to try again.", the chip and Mute stack at large text, the notification says "Stop listening", Voice says it cannot be changed from the phone, and the build agent puts a voice picker after plug-in day: accepted as a stated limit, since the owner has not asked for it by name. The words match what a tap does in every trouble state (read). Left: at 200 % the caption's thumbs are cut by the bottom row; "Find your computer" says "Tap to try again" above a "Try again" button; the chime and stacking rule is a font-scale threshold, not a measure of width.
- Round 15 (4ede81d): done at 4ede81d (seen in the pictures and read): dots and orb steady across the first-run steps at normal text size, a call has its own face with no Mute, the address label, the Memory row texts, step 2 drawn still. Left: (2) Voice is not a choice and speaks of a "settings file"; (5) no cue that step 2 scrolls at 200 %; the chip wraps to "No / glasses" at 200 % (no line limit); the trouble sentences on home do not say that a tap tries again; step 3 keeps "Say ..." as its title while the line under it says "One moment...", "Looking for your computer..." or "Thinking..."; step 3 not in session shows "Tap the circle to start" with nothing under it even when the microphone is blocked; the notification's button still reads "Stop".
- Round 14 (4ce4247): done: ringed asleep orb, bars when speaking, step dots, pinned buttons, values and chevrons, titled privacy pairs, dim Diagnostics, line height. Left: (1) the first-run orb and dots change height on every step, because the column spaces dots, orb and text evenly: pin the dots and the orb and let only the text move; (2) Voice is still not a choice and says "the one in Operator's settings file on your computer"; (3) the on-a-call screen shows the muted orb beside a button that says "Mute": give a call its own face and hide the button; (4) the address field's floated label is still monospace (`bodySmall`); (5) at 200 % the sentence "answers out loud" is the one below the fold on step 2, with nothing to show it scrolls; (6) the Memory row is blank while loading and on error; (7) step 2 with glasses connected draws the live listening orb while the microphone is closed; (8) the chevron and the caption do not use the one curve; (9) "paired" and "Install the app again from this computer" still reach the Memory row from the backend's 401 text.
- Commit: ede8a4b   File: app/.../ui/{HomeScreen,Orb,FirstRun,SettingsSheet}.kt; ui/theme/OperatorTheme.kt;
  app/src/test/snapshots/*.png
- The owner asked for something that "looks absolutely incredible", where "every button, every
  animation, every transition" is intentional. Measured against that, from the pictures and code:
  - Text contrast is good everywhere (15.7:1 and 8.3:1 on black). The asleep orb, the first thing
    a new user must tap, is the faintest thing on the screen (2.7:1 at its centre) and does not
    look tappable. The Mute pill has no visible edge on black (1.3:1).
  - Speaking is still the listening orb a little larger; with animations off, and in a picture,
    the two cannot be told apart.
  - First run is a heading and a grey paragraph at the top, 450 dp of black, and a button: no
    orb until step 3, no sign of which step this is, no way back, left-aligned where home is
    centred. Step 2's title still says "Put your glasses on" after they are on. If the computer
    is not found, step 3 shows "Can't reach home base" under a title that still says "Say...",
    and first run has no way to enter the address.
  - Settings: "Voice", "Privacy" and "Memory" still show no value and no sign that they open;
    "Voice" is one sentence and a button, not a choice; the only coloured item on the sheet is
    "Diagnostics"; the privacy page is seven grey paragraphs; the address field's label is in the
    monospace face; "Your computer was found by itself" is shown after the user typed it.
  - Three names for one thing: "home base", "your computer", "the Operator computer". "Paired",
    "install the app again" and "start-operator" are developer words on the product path.
  - Only the orb animates with the one curve. The words line, settings rows, first-run steps and
    the move to Diagnostics cut instantly, beside a breathing orb.
  - At 200 % text the only button on the blocked-permission step is below the fold, and
    "Settings" sits on the bottom edge of home.
  - "Personality" shows "Dry" for the stored default, and tapping "Dry" silently changes it.
- Suggested changes, in order of what a user would feel most:
  1. A visible Stop (F-231).
  2. The asleep orb as a clear control: full-size, an amber outline ring round a dim core.
  3. A still-readable mark for speaking (bars or arcs in the core).
  4. First run on the home layout: the orb centred on every step (dim, then with the glasses'
     name, then live), "1 of 3", the button pinned, the address reachable when the computer is
     not found.
  5. Every settings row with a value and a chevron: the voice's name (and a real list, or drop the
     row), "Nothing leaves until named", "12 things".
  6. One action under every trouble sentence ("Try again", "Open Connection").
  7. The privacy page as four titled pairs: what is heard, where it goes, what is kept, pictures.
  8. "Your computer" everywhere.
  9. The one 220 ms curve on the words line, settings rows and first-run steps.
  10. Diagnostics small and dim at the very bottom; amber means primary.
  11. Pin Settings and the first-run button below the scrolling area.
  12. A line-height on body text and a proper label style on the address field.

### F-233 [MINOR] The screen tests pass with the wiring removed, and pictures are missing
- Status: OPEN
- Round 26 stock-take (9439464): left: no device test for the refused-permission path or for the state after the process is killed; the build agent proposes both for after plug-in day. Accepted as that: they are in F-400 as rows to try by hand.
- Round 14 (dd43267): the emulator now gets a first answer from a pretend computer: the question with the name stripped, the answer on screen, speech state playing, stopped from the orb, session still on, no fixed sleeps. It asserts state, not sound. Still missing: the permission-refused path on a device, the wiring in `Front.kt`, mute and unmute through the screen's button, state after the process is killed. Ten more pictures are in (4ede81d).
- Commit: ede8a4b   File: app/src/test/.../ui/ScreensTest.kt; app/src/test/.../front/FrontTest.kt;
  app/src/androidTest/.../StartTest.kt
- What goes wrong (read): every picture is drawn from hand-made state with animations off, so the
  mapping from the app's real state to what is shown is never exercised; "speaking" could be
  inverted with every test green. The tap test uses stand-in functions: all of the real wiring in
  `Front.kt`, the permission launcher in `MainActivity`, and `askNow` can be deleted. The Forget
  button in the memory dialog is never tapped. The emulator test grants permissions beforehand,
  never taps the orb or the Mute button, has no fake computer and so no first answer, and would
  pass with `resume()` emptied.
- Missing pictures: on a call; listening with no glasses; microphone blocked; microphone trouble;
  not paired; every first-run step at 200 % and the blocked step at 100 %; Personality and Voice
  open; Memory empty, loading and failed; the Forget dialog; Connection not found; the real sheet
  over home; Diagnostics; 320 dp, landscape and a tablet width.
- R-24 items not met: first run to first spoken answer on the emulator against a fake computer;
  the permission-refused path; tap-to-start and tap-to-stop through the real view model;
  mute and unmute through the screen's button; state surviving process death.


### X. Round 13, part 2 (7fa86d9, 9aa8fd9, ede8a4b): ways to reach Operator, the chime, the log test

A sub-review read every component at ede8a4b and ran the pure logic (tracker, name gate, remote
gestures). Nothing here has run on Android. No path was found by which another app can open the
ask window, mute, unmute or stop Operator: everything but the launcher and the tile is not
exported, and the tile is bound by the system only.

### F-240 [MAJOR] Ways to reach Operator (R-30): what is wrong in the ones that were built
- Status: VERIFIED
- Round 26 stock-take (9439464): closed off the hardware: nothing is left in code; its rows for the plug-in page are in F-400. Accepted as stated: muted with the glasses away, the first press unmutes without a tone. What a stray key event may do is F-053.
- Round 19 (27058dc): a single headset press while muted unmutes with the rising tone; while the glasses are away it carries on with the phone, with the tone and no words (read). The button is held while muted, so a play/pause meant for music may unmute instead (HW). Muted and away together: the first press unmutes with no tone.
- Round 14 (6160378): fixed: next and previous ignored; the session reports paused unless speaking (whether the button then still arrives is HW); the tile says "Speaking". Not as the reply says: the button is kept while muted "because it is how to unmute", but a headset press while muted does nothing; only the tile unmutes.
- Round 14 (4ce4247): fixed and run: a press counts from when it was made (a line begun before the press is room talk, in the tracker and the gate); Ask while speaking survives; the shortcut is ignored when launched from history. The media-session items are answered in 85a78b6, being checked.
- Commit: ede8a4b   File: core/.../conversation/ConversationTracker.kt:94; core/.../wake/NameGate.kt:103;
  app/.../di/OperatorContainer.kt:235-252,559-560,584-589; app/.../MainActivity.kt:51,121; app/.../reach/{Ask,HeadsetButton,OperatorTile,AskWidget}.kt
- What goes wrong:
  - (run) **A tap while someone else is talking takes their sentence as the question.** The ask
    window has no lower bound: a line that began before the tap, or even ended before it and was
    transcribed after, is the question; the user's own line two seconds later is room talk. And
    because a tap counts as the name, that bystander's sentence may use the camera and change
    memories.
  - (run) **Ask while Operator is speaking is wiped a moment later.** The tap stops speech and
    opens the window; when the player lets go, "Operator finished" closes it again. The question
    that follows is room talk. Reached from the notification's Ask and a long press on a headset.
  - (read) **Glasses off: the phone's microphone takes over silently.** R-30 item 8 asked for
    capture to pause when the glasses disconnect and resume with a chime when they return. It
    reopens on the phone after 700 ms, the notification still says "Operator is listening",
    answers go to the loudspeaker, and nothing sounds on return. Same root as F-230.
  - (read) **The shortcut is remembered by the task.** Shortcut, answer, Back, Stop; later pick
    Operator from Recents: the task's first intent is still "ask", so it starts a session and
    chimes. Likely, not run. And any app or web link that opens the main screen reopens the
    microphone if the last session ended by a reboot (F-231).
  - (read) **The headset button.** The media session is active for the whole session, muted or
    not, and always reports "playing", so with music paused a temple tap asks Operator and never
    resumes the music; next and previous also ask. "Hold to talk" asks on release, so words said
    while holding stay on the phone. While Operator holds the glasses' microphone the phone is in
    a call-style link, where headset buttons are usually call controls: a tap may hang up
    Operator's own link instead of arriving as a media key. The code says only "unknown". HW.
  - (read) Tile: says "Listening" during a call and while speaking; a press during a call does
    nothing, silently. Widget or shortcut while muted opens the app, does nothing, and then asks
    by itself if the user unmutes within 10 s. A side-key "open app" opens the app and does not
    ask (the handoff says so). The assistant role is not built (it was optional).
  - (read) After a tap, every utterance that starts within 8 s is uploaded, not only the first,
    and a second tap extends it.
- Suggested fix: the window starts at the tap (allow 300 ms before it) in both the tracker and
  the gate, and closes on the first question; invite after speech has ended; glasses off means
  pause, "Waiting for glasses" in the notification and on the orb, and the unmuted tone when
  they return; ignore the ask intent when launched from history; the session reports "paused"
  unless Operator is speaking, handles play/pause only, and is given up while muted.

### F-241 [MAJOR] The chime (R-31, R-32): it can promise what the engine then refuses, and a tap deafens the first word
- Status: VERIFIED
- Round 26 stock-take (9439464): closed off the hardware: nothing is left in code; its rows for the plug-in page are in F-400. Five false hits in a minute give the sentence once and four falling tones; a real request by ear gets the sentence each time.
- Round 21 (6fa6cc2): a short by-ear line now gets the sentence and not the tone. It has no limit: nineteen of twenty common room lines after a false hit ("oh really", "see you later", "hold on", "bless you") each draw four seconds of "I didn't catch my name. Say it again with the request, or tap and then ask." in the wearer's ear, five times in a minute for five false hits. Say it once a minute and use the tone otherwise; the bookkeeping for that exists already. How often the spotter false-fires is HW.
- Round 19 (27058dc): as claimed: after a name only the phone heard, "pass the salt" is sent nowhere and ends in the falling tone, and a question is answered. The cost is wider than "Chiefs score": "a request" means a question mark or one of about 35 opening words, so "weather tomorrow", "capital of Australia", "spell necessary", "define ubiquitous", "translate hello to Spanish", "turn up the volume", "take a picture", "directions to the airport", "the news" get only the tone whenever the half-second name clip is written "Oprah.", "Thank you." or comes back blank; "Chiefs score?" with a question mark is answered. How often that clip is miswritten is the HW question that decides this. Until then, prefer the sentence to the tone for a short line after a chime: the user did hear "go ahead".
- Round 16 (db09d4a): the thinking tick is fixed (modelled: sounds when the answer is not ready 1.5 s after the last word, silent when it is). The falling tone for "it was not for Operator" is not what happens in the main case: after a false hit, "pass the salt" goes to the model and its answer is spoken, or "I don't have an answer for that one." For a by-ear line, end in the falling tone instead.
- Round 14 (6160378): fixed and run: the five spellings are answered after the promise; no go-ahead after a long lead or with the name last; the falling tone on a lapse; user-floor chimes do not deafen. Not fixed: the thinking tick. It is armed before the question is asked, on a dispatcher that runs in place, so when transcription takes 0.8 s or more the check runs before "answering" is true and the tick never sounds: silence until the answer or "Still looking." at 8 s. And the fix went too far: F-270.
- Commit: ede8a4b   File: app/.../di/OperatorContainer.kt:232,270-273,423; app/.../audio/CuePlayer.kt:86-163;
  app/.../transcription/ListenController.kt:220-235
- What goes wrong:
  - (run) The early chime only chimes. Attention still depends on what the transcriber writes
    for the two-word clip, and "Hey.", "Hay operator", "A operator", "The operator.", "Oprah." are
    each room talk. The user hears "go ahead", asks, and gets silence.
  - (read) After a tap the microphone drops every frame for about 250 ms while the chime sounds;
    someone who taps and speaks at once loses the start of the first word. The same deafening
    chime still plays, 1-2 s late and in the middle of the question, when the on-phone spotter
    missed and the transcript found the bare name. (The voice path with the early chime does not
    clip: that one is played without deafening.)
  - (run) With the name last ("What's the weather, Operator") the "go ahead" chime plays after a
    finished question, then the working tick.
  - (read) R-31 items not built: the thinking tick at 1.5 s (the tick plays when the transcript
    arrives); a falling tone when the ask window lapses unused; "never over speech" is not
    enforced anywhere, and the tap chime plays over the tail of Operator's own voice. Two quick
    taps stack two chimes. The mute tone races the link being taken down and is probably not
    heard on the glasses (HW).
  - (read) A false hit from the streaming spotter uploads that utterance and the next 8 s of the
    room, and a sentence that opens with a greeting then counts as named: "Hey, look at that!"
    takes a photo. No accuracy figure exists for the streaming path. Every un-named utterance is
    now decoded twice, under one lock, and a long sentence from the room delays the chime for a
    "Hey Operator" said right after it. The model loads on the main thread at process start,
    which now also happens for a tile or widget update.
- Suggested fix: when the phone hears the bare name, open the window itself (the transcript is
  then a second opinion, not a veto); no chime plays with deafening; no "go ahead" when speech
  continued or the name came last; the tick, the falling tone and the "not over speech" rule as
  R-31 has them; the camera needs the name in the transcript, not only the spotter's word.

### F-242 [MINOR] The log test (R-52) covers one class
- Status: OPEN
- Round 27 (f31aebf): dated names are shown (`gpt-4o-2024-08-06`, `o1-2024-12-17`, `mistral-large-2411`, `deepseek-r1-0528`); `gemini-2.5-flash-preview-09-2025` is still hidden. A date glued to a model word now passes (`openai/gpt-2006-05-03`): low risk, it needs a provider to echo such a string.
- Round 26 stock-take (9439464): left: dated model names are hidden in the log (see the round 26 note).
- Round 26 (e6a9ce8): `gemma-3-27b-it` is shown and `gpt-4417` hidden. Regression: real dated model names are now hidden, so a wrong-model error no longer says which (`openai/gpt-4o-2024-08-06`, `openai/o1-2024-12-17`, `mistralai/mistral-large-2411`, `deepseek/deepseek-r1-0528`, and a dozen more). Allow a date or a four-digit suffix after a known model word; or simply show any word equal to a configured model id.
- Round 24 (a991471): most makers' names are now shown; `google/gemma-3-27b-it` is still hidden, and digits after a model word pass (`openai/gpt-4417`).
- Round 23 (f8fabd2): JSON of unstated length is refused with 411 and a wrong content type with 415 (run on the real server); a wrong model id in `.env` now logs as "...", because the maker list is short (x-ai, moonshotai, perplexity and others missing); all-digit parts after a maker prefix pass. See F-291 item 2 for the cost of the 411.
- Round 19 (27058dc): 15 of the 18 log breakages are caught (10 before), the three that would have leaked among them. The 256 KB limit applies to JSON only: a 640 KB clip to `/transcribe` and a picture to `/look` pass (their own limits are 10 MB and 6 MB), run on a real server; the phone answers a 413 with the failure tone and does not retry. Left: an unparseable model or vision reply is still logged whole (two sites), and the weather failure message, uncaught; JSON without a length is read at any size (60 MB was); "openai/dana-biopsy2" passes the model-name filter; `voice_not_found` is dropped; a wrong content type gives 500 where 415 is meant.
- Round 16 (0be9c30): `/look` with no question or a garbled one is refused with 400, tested, the old `?question=` included. The phone then says "I took a picture but couldn't make it out. Try again.", which cannot help; say the app and the computer are different versions. The three unguarded log sites stand.
- Round 15 (4975ec0): the question for `/look` is now in a header, encoded the same way at both ends, under the size limit, and not logged. Left: a missing or garbled header, or an older phone, gets a confident answer to "What is in front of me?" with status 200; answer 400 instead, and test both. Plus the three unguarded log sites above.
- Round 14 (dd43267): much better. A real server over HTTP, 23 requests, providers that answer and providers that quote the request; provider messages are reduced to an allow-list of words before logging; five more failure modes I added (5xx page, timeout, garbage, bare string, oversized body) logged no marker; the wrong token is not logged; the `/look` address is logged as a path only. Left: restoring the raw message is caught at 7 of 11 sites; not caught, and each would leak: the "asking the fallback" line (`ModelDecisionEngine.kt:415`), the error page logging `cause.message` (`Application.kt:286`; a database "Failing row contains" carries memory text), and `MemoryVoice.kt:67`. The phone test drives the controller and the tools only. Anything shaped like a model name passes the filter ("dana/biopsy2"), and useful codes are lost (`quota_exceeded`, request ids). `/decide` accepts a 2.8 MB question.
- Commit: ede8a4b   File: backend/src/test/.../decision/NothingSaidIsLoggedTest.kt; backend/.../ai/ProviderError.kt:18-26;
  app/.../decision/DecisionController.kt:310
- What goes wrong (read): the test attaches to the root logger at TRACE and can fail, which is
  good. It runs only `ModelDecisionEngine.decide` with a mocked provider. No server is started,
  so no call logging or error pages; `/transcribe`, `/tts`, `/look`, `/memory`, `/ai/respond`,
  feedback, retrieval, embeddings and weather are not exercised; memory content and the access
  token are not among the strings looked for. A provider that quotes the question back in its
  error message gets up to 300 characters of it into four log lines. `/look` carries the question
  in the URL. There is no test for the phone's log at all, and one phone line logs a whole
  backend error.
- Suggested fix: run the scripted exchanges (F-190) through the real server with this appender
  attached, with a marker word in every question, transcript line, memory and the token, and fail
  on any hit; the same for the phone side with a capturing `Log`.

### Y. For the day the phone is plugged in

Round 20: this list is now `docs/PLUG_IN_DAY.md` on main, written for the owner, with the
install steps. It covers the twelve below. Please add: (a) press "Stop listening" in the middle
of an answer and of a calendar reading: it stops at once; (b) start a voice recorder, or the
camera's video, while Operator listens: it says another app has the microphone, and recovers;
(c) have somebody say "the operator said so" or "smooth operator", then "set a timer for ten
minutes": nothing is set; (d) ask from the lock-screen notification, the quick-settings tile and
the widget; (e) "Operator, remind me at five to call Dana", then "Operator, never mind" at once
(cancelled), and again after another answer (it asks first); (f) which voice the phone's own
speech uses, and whether a calendar reading works in airplane mode; (g) say "Hey Operator",
wait for the chime, then "weather tomorrow" ten times: how many get an answer and how many a
tone (F-241); (h) a line at the top: this is a debug build, it works on home Wi-Fi only, and
live runs cost money against the day's limit.

The owner has asked whether plugging the phone in would help. It would, more than anything else
now. Build agent: if the phone and glasses become available to you, stop adding features and run
this, in this order, recording what you saw (log lines, timings, which route carried the sound)
in the repo. Do not report an item as working without that record. Live model, search, speech and
transcription calls cost money: get the owner's yes first.

1. After START with the glasses on: does the log say "On a call: Operator is out of it"? (F-210.
   If it does, nothing else matters until it is fixed.)
2. Which microphone and which speaker are actually in use, by the route events, with the glasses
   on; with a different headset; with none (F-230).
3. "Hey Operator" ten times in your own voice, quiet room and with a television on: how many the
   on-phone spotter hears, how many the transcript agrees with, time from the name to the chime
   (F-091, F-241).
4. "Hey Operator, what time is it" in one breath; then with a pause; then a follow-up without
   the name. First word intact? (F-024, F-241.)
5. A ten-second sentence: is it kept, or discarded as noise? The counter on the diagnostics
   screen (F-083).
6. Tap the temple: while idle, while Operator speaks, with music playing, with music paused
   (F-240).
7. Take the glasses off mid-session and put them back on: where the microphone goes, where an
   answer is spoken, what is heard on return (F-230, F-240).
8. A timer, a reminder and an alarm with the screen off: are they heard, does the notification
   show, can the alarm be stopped (F-182).
9. "What am I looking at": does a picture come back, how long does it take, does the capture
   light stay on, does the microphone survive it (F-114).
10. A phone call in and out (F-210). Mute and unmute from the notification on the lock screen.
11. Thirty seconds of silence and a phone buzz: nothing uploaded (the counters).
12. One hour of ordinary use: battery, cost, missed questions, things said that nobody asked for.


### Z. Round 14, part 2 (d04b079, 4ce4247): waiting for the glasses, and the reworked screens

### F-250 [MINOR] What the screen says about the sound is the plan, not the fact; and the pause has rough edges
- Status: OPEN
- Round 26 stock-take (9439464): left: the one re-say after a dropout is a second paid voice request (the fetched audio is not kept); a later answer with the same words is not re-said; no JVM test constructs the container. The rest is hardware (F-400).
- Round 20 (c3b30a5): the re-say is once per answer: six dropouts give two voice requests (seven before), then the failure tone; carry-on drops it. Left: the fetched audio is not kept (one extra request), a later answer with the same words is not re-said, (7).
- Round 19 (1e1285b): 8d54bcf: an answer cut by a dropout under 700 ms is said again from the start. Modelled on the real classes: there is no cache, so each re-say is a new paid voice request, and there is no limit: six 300 ms dropouts 2.5 s apart start the answer seven times, with seven requests. A press during the dropout chooses "carry on with the phone", and the answer ("The gate code is 4412.") then starts again with the glasses gone (whether from the loudspeaker is HW). A new answer in the 700 ms makes the re-say fail and the failure tone plays over it. Re-say once per answer, keep the audio already fetched, and clear it on carry-on, a press, or a new answer. The test's "and once" passes only because its fake voice is still busy.
- Round 18 (d0261c2): (5) modelled on the real `Pausing`: an answer that lands in a dropout under 700 ms is said once on return; over 700 ms it is dropped with the paused tone; Stop abandons it. (6) the words are as written for each case. Left: a request heard during the 700 ms is carried out by the phone (a reminder is set) and, if the glasses do not return, never confirmed: do not start phone requests while holding; with flapping glasses an answer can be cut with no tone and never repeated; the held answer is spoken the instant the glasses are seen, before the route settles, where the tone waits 700 ms (HW); the emulator test counts speech from before the question, so it passes with the hold broken; leaving `holding` true after the drop passes every test. 8d54bcf (the cut answer said again) is being checked.
- Round 17 (32e7c51): (1) the recorder's device is polled once a second while frames flow; (2) run on the real controller: once Android has given the phone's microphone, that holds through pause and resume until another is asked for; (3) reminders use the sure test; (4) a kept reminder waits for the link. Left: an utterance that completes inside the polling second is still treated as worn; the late wording is over-precise ("That was 1 minute and 59 seconds ago"; "1 day and 2 hours and 40 minutes ago"): round it; if that line is not recorded within 3 s the reminder becomes a double chime and counts as told, though the plain line was ready; half of fix (2) can be removed with tests green; items (3) unconfirmed link, (5), (6), (7) as before.
- Round 15 (4975ec0): 626763f is a real fix (after Android had once given the phone's microphone, every later open kept "not through the headset" until the first frame: nothing unasked, and the chip not naming glasses that were on). It is pinned only by the emulator test. `GlassesPauseTest` does run the wiring in the whole app, but its pretended glasses can never open a microphone (the session sits in "reconnecting"), it asserts flags and not sound, neither chime nor the notification text is asserted, and it sleeps fixed times around the 700 ms. The seam it uses, `AudioRouteMonitor.pretend`, ships in the release source set; nothing outside the process can reach it, but it belongs in the test or debug source set.
- Round 15 (4ede81d): fixed and run: a dropout under 700 ms keeps the conversation (back at 300, 699, 700 ms: no forgetting; 701: forgotten; five flaps: never; no stale reset reaches a new session); choosing a route in Diagnostics is not losing the glasses; a timer due while waiting is shown and said on return; no rising tone on unmuting while waiting; the tile reads "Tap to use phone"; "Answers play through My Car." Left (all read; the platform half is HW):
  1. The reported microphone is read once per capture run. If Android moves the recording to the phone's microphone mid-capture without an error (another app takes the link), the chip still names the glasses and unasked remarks are still allowed until the next run. Add a routing-changed listener on the recorder.
  2. The check is skipped whenever the microphone is closed (`listening && ...`). In the phone-microphone fallback, each time Operator speaks the chip flips back to "Ray-Ban Meta" and the tail captured just before is judged as if the glasses were on, so with "Sometimes" on it is uploaded. Keep the last reported value until a later run reports otherwise.
  3. In that fallback the words say "Answers are out loud" while answers and chimes still go to the glasses' link (or the earpiece if it is down), and a reminder is "said" there and counted as told. Use the sure test for reminders and treat an unconfirmed link as away.
  4. A kept reminder is said the instant the glasses reappear, before their link is up, so it is lost or comes out of the phone, and is marked told. Wait for the link as the call path does. And it is said as if now: "Your timer for 10 minutes is done." two hours late. Past a minute say how long ago.
  5. A blip during a question cancels the uploads and drops an answer that lands in the gap, without a sound. Pause instead of stop during the 700 ms; play the failure tone if something was lost.
  6. "Answers play through" is never shown on Android 12 (minSdk 31); a wired headset probably shows the phone's model; Settings > Connection still says "listens and answers through the phone".
  7. No JVM test constructs the container; a dozen lines of this wiring can be deleted with them green. `GlassesPauseTest` on the emulator (dc807ea) is being checked.
- Commit: 4ce4247   File: app/.../ui/OperatorUiState.kt:63; app/.../di/OperatorContainer.kt:176,364,548-549,599-607;
  app/.../front/Front.kt:76; app/.../reach/OperatorTile.kt:40; app/.../ui/FirstRun.kt:63-68
- What goes wrong (read; the platform behaviour is HW):
  - The chip and the words come from the route Operator would ask for, not the one in use. With
    earbuds or a car on media audio and no glasses, the screen says "Using the phone. Answers are
    out loud." and the answers play in the earbuds or the car. With glasses connected but their
    voice link not up within 4 s, capture goes wherever Android sends it while the chip names the
    glasses and unasked remarks are allowed.
  - The pause has no debounce. If Android drops and re-adds the glasses' voice device while they
    stay on (a codec change, a car taking the hands-free link), the answer is cut and the
    conversation forgotten, and the screen says "Glasses disconnected" while they are on the
    user's face. HW.
  - Any route chosen in Diagnostics counts as "wearing glasses"; going back to the default with no
    glasses then pauses with "Glasses disconnected" when there never were any.
  - A timer that fires while waiting for the glasses shows a notification, is counted as told, and
    is never said when they come back. Mute keeps it for later; this does not.
  - Unmuting while waiting plays the rising tone though the microphone stays closed. One tap on a
    tile that reads "Waiting for glasses" moves to the phone's microphone and loudspeaker without
    saying so.
  - First-run step 3 keeps the title "Say 'Hey Operator, can you hear me?'" while the microphone
    is closed (waiting for glasses, reconnecting, muted, on a call); the line under it says the
    opposite.
  - Not one test covers the wiring: the pause, "nothing unasked on the phone" and "reminders stay
    off the loudspeaker" can each be deleted with every test green.
- Suggested fix: the chip, the words and "wearing" from what the recorder and the player report;
  keep the immediate stop of speech but hold the reset 700 ms and skip it if the glasses are
  back; a reminder waits as it does under mute; the step-3 title follows the orb's state; a test
  at the container for each of the three rules.


### AA. Round 14, part 3 (f6555a3): the name rule, replayed

### F-260 [BLOCKER] A named command said in two breaths deletes the reminder set just before it
- Status: VERIFIED
- Round 16 (db09d4a): 48 scenarios through the real controller in both orderings: no earlier reminder was lost; a two-breath reminder is still one reminder with its words; "never mind" to a half-said timer keeps the reminder before it. Pinned by unit tests; the two new exchange lines pass with or without the fix.
- Commit: f6555a3   File: app/.../tools/LocalTools.kt (`before = latest?.takeIf { continues && named && within 15 s }`)
- What goes wrong (run): "Operator, remind me at five to call Dana", four seconds later "Operator,
  set a timer" ... "for ten minutes" (the second half arriving as a continuation). Spoken: "10
  minutes, starting now." The Dana reminder is gone and nothing is said about it. At the call
  level it is certain: any named continuation within 15 s of an earlier set replaces it. The
  code cannot tell "made by the first half of this sentence" from "made by the sentence before".
  Variant: "Operator, remember that the gate code" ... "is 4417" within 15 s of a reminder: the
  phone says "I've left that set as it was." and the memory is never stored.
  End to end it needs the first half still waiting when the second arrives, which is the usual
  case when the pause is shorter than transcription; the exact ordering on the phone is HW.
- Suggested fix: a continuation may replace only what its own first half made: carry the id of
  the utterance that made `latest`, and replace only when the continuation continues that id.

### F-261 [MINOR] The rule holds, and the conversation around it is stiff
- Status: VERIFIED
- Round 27 (f31aebf): closed: "Operator, no, make it six" after another named question changes the reminder and reads it back (also after two, after the time, after a bystander's question; not after 61 s; not un-named or by ear). Without "no" it goes to the model, by design. One oddity for F-400's list: after "Use five eggs.", "Operator, no, make it six" moves the reminder to six; it is said aloud.
- Round 26 stock-take (9439464): left: "remind me at five to call Dana" / "Operator, who wrote Moby Dick?" / "Operator, no, make it six" goes to the model and the reminder stays at five (after "what time is it" the same correction works): a named correction within a minute of the set should still reach the reminder, with the read-back. Un-named "make it ten" draws "Say my name with that." by stated decision.
- Round 18 (d0261c2): **the rule holds again:** 2,619 sequences, over 1,600 un-named and by-ear lines (a grid of 1,020 built for what this commit loosened, and 35 un-named yes-variants through the real route): nothing created, changed, confirmed, removed, silenced, snoozed or deleted. Done and run, by the earlier numbers: 2 (a time, date, list or time-left question in between keeps the open question), 3, 4 ("What time tonight?"), 5 (parts of a day in one breath; the day after tomorrow refused; "tomorrow" then "at nine" is tomorrow 9 AM), 6, 8, 9 (snooze until a time), 10 (further fragments stay on the phone: no request), 11, 12. The times matrix at six clocks: 83 of 540 cells changed, none for the worse. Left: F-350; "Operator, I'm up" to an alarm ends an open question; a timer set in between still ends the open question without a word; bare "do" is now a yes ("Operator, do" deletes); "Changed." is said before "I can't ring an alarm", with the alarm gone; in one breath a part of day inside the subject is taken as the time ("remind me to ask what's on this afternoon" sets 3 PM; the read-back shows it); after a memory is stored "cancel it" and "undo" go to the model; three name guards on the new lines can be removed with every test green (a bystander's "I'm up" would stop the alarm, a bystander's "cancel it" would cancel): one exchange with an alarm ringing and an un-named "stop" pins the last.
- Round 17 (32e7c51): **the rule still holds with the new leniencies:** 436 sequences through the real chain, 274 un-named lines: no un-named or by-ear "no, make it six", "never mind", "stop", "snooze", "yeah go ahead" or "tomorrow morning" changed anything, silenced an alarm or deleted a memory. Done and run: "Start with my name" once a session; the vaguer times as an answer, each read back with day and hour, right across the clock change; corrections that never make a second item; "never mind" for a minute says what went; stop and snooze on a ringing alarm; the yes-phrases; the button without private memories. Left, all run:
  1. F-320.
  2. A question answered by the phone in between kills the open one: "remind me to call Dana" / "When?" / "Operator, what time is it" / "Operator, at five" goes to the model. (In between via the model it survives.)
  3. "For how long?" is asked again once per process, not once per question (`asked === misheard` on a singleton).
  4. "tonight" at 9:30 pm, "this afternoon" at 4 pm, "this morning" at 10 am get "I didn't get that." The part of day is still running: ask "What time tonight?".
  5. In one breath the natural forms are still not understood: "Operator, remind me tomorrow morning to call Dana" asks "When?". "Remind me the day after tomorrow to call Dana" / "at nine" sets today 9 PM with the text "the day after tomorrow to call Dana". "When?" / "Operator, tomorrow" / "at nine" sets today.
  6. For a minute after anything is set, "Operator, I meant to ask what's the weather", "Operator, I said thank you", "Operator, make it stop raining" get "I've left that set as it was."
  7. Corrections: any named line in between ends them; "Operator, no, cancel it", "scratch that", "undo", "Operator, no" go to the model and nothing is cancelled; with a reminder and a timer in the last minute "make it six" changes the timer; a corrected read-back is word for word a new one, so it cannot be heard that it was changed and not added.
  8. "What about?" refuses real subjects: "Operator, cancel the gym membership", "stop the music".
  9. Snooze: "until seven" is ignored ("Again in 10 minutes."); with notifications off it says so and sets nothing; while ringing "Operator, turn it off" and "I'm up" go to the model.
  10. After one "Say my name with that.", further un-named fragments still go to the model.
  11. Wording: "Cancelled: call Dana, in 59 minutes." sounds like a cancelled call; within the hour a reminder is read back as "in 1 hour" with no clock time; "give Dana a quarter to six dollars" becomes "give Dana 5:45 dollars".
  12. "Operator, yes?" deletes; "please do" and "go for it" do not (the new alternative is dead code behind the politeness strip).
  13. Nothing tests that a bystander cannot stop an alarm (`byName` always true passes every test); nor the button without private memories; 31 of 86 one-line changes pass.
- Commit: f6555a3   File: app/.../tools/LocalTools.kt; backend/.../memory/MemoryVoice.kt; backend/.../decision/DecisionRoutes.kt
- The owner asked for conversation that is "fluid, natural, and effortless". The rule is right;
  these are what it costs today (all run):
  - Every follow-up question begins "Start with my name:", every time: "Start with my name: when
    should I remind you?" It reads as a scolding. Say it in full once per session, and after
    that ask the plain question; the reminder "Say my name with that." covers a slip.
  - An open question dies silently: after 30 s, or at the first named answer it does not
    understand. "Operator, remind me to call Dana" / "when?" / "Hey Operator, tomorrow morning"
    is not understood ("tonight", "this evening", "half past five", "quarter to six", "in the
    morning", "later" neither); the question is dropped and the phrase goes to the model. Then
    "Operator, at five" goes to the model too.
  - An open "what about?" takes any named line as its answer: "Operator, tell me a joke" gives
    "I'll remind you at 9:00 PM: tell you a joke."; "thanks operator you're a star" sets the
    text to "you're a star".
  - No way to correct: "Operator, no, make it six" and "change that to six" go to the model and
    nothing changes.
  - "Operator, cancel that" within 15 s cancels with a chime and no words saying what went;
    after 20 s it does nothing and says nothing. "Operator, forget it" straight after a store
    deletes nothing and says nothing; "undo" and "delete it" go to the model.
  - "Operator, stop" does not stop a ringing alarm; only "Operator, stop the alarm" does. There
    is no snooze.
  - "Operator, yes please do", "yeah go ahead", "okay" are not a yes to "Say: Operator, yes".
  - While "what about?" is open, almost any short remark in the room draws "Say my name with
    that." aloud; and after it, further un-named lines are sent to the model and answered.
  - The "I've kept that memory." notice is lost when the next answer is the phone's own or the
    model stays silent.
  - The COMMENT NOW button hands private memories to the model for a remark about whatever the
    room last said, in every mode (the room's line is taken as the question). Whether the model
    then says them is unmeasured. Private memories do not belong in that prompt.
  - Tests: removing either line that ends a pending deletion when Operator says something else,
    or either line that keeps private memories out of un-named and unasked prompts, or making the
    phone always send "named", passes all 306 backend tests and the phone's. 57 of 123 one-line
    changes pass. The exchange for this (line 58) would pass with the old behaviour.
- Suggested fix: the times a person says ("tomorrow morning" as 8, "tonight" as 8 pm, "half
  past", "quarter to", all read back); an answer that is not understood keeps the question and
  says so once; "what about?" takes only a line that is not itself a question or a command;
  "no, make it six" within a minute changes the last one and reads it back; every cancel says
  what it cancelled, or that nothing was; "stop" stops an alarm that is ringing; yes-phrases
  that begin with yes, yeah, okay; exchanges that assert what was and was not set, through the
  real route.


### AB. Round 14, part 4 (85a78b6, 6160378): the chime's promise, and the exchange suite

### F-270 [BLOCKER] After the phone thinks it heard the name, the next thing anyone says is fully named
- Status: VERIFIED
- Round 16 (db09d4a): 126 scenarios from the phone through the real `/decide` route. For a name the transcript does not show ("The opera tonight.", "Oprah.", "Hey.", never transcribed, transcribed late) nothing was photographed, set, stored, deleted, read from the calendar or muted; the computer is sent `named=false` and withholds memories; continuations and second questions stay un-named; a stale older name cannot unlock anything. What is left is F-310.
- Commit: 6160378   File: app/.../di/OperatorContainer.kt:324-329; core/.../conversation/ConversationTracker.kt:105,139-143
- What goes wrong (run, and the same inputs run on 4ce4247 for comparison): the room says "The
  opera tonight." and the on-phone spotter takes it for the name, with a short pause after it.
  Operator chimes and opens its 8 s window on the spotter's word alone. Whatever anyone says
  next is a named question:
  - "look at that" / "what does that sign say": **a photo is taken** and described aloud
  - "set a timer for ten minutes": set. "remind me at five to call Dana": set
  - "remember that the code is 4412", "forget my wifi password": sent as named
  - "what's on my calendar today": read aloud. "mute": muted
  - "so anyway I told him no", "pass the salt": uploaded and answered aloud
  One commit earlier every one of these was room talk. The reply says "the camera needs the name
  in the transcript"; that holds only for a question in the same breath as the misheard name.
  The new unit test asserts the named result. The code's own comment on the spotter says "its
  word alone is not enough".
  My suggestion in F-241 asked for the window to open on the phone's word and guarded only the
  camera; that was too little. How often the spotter false-hits before a pause is HW; that it
  will is not in doubt, and F-091 exists because of it.
- Suggested fix: a window opened by the ear alone yields questions marked "by ear" until the
  transcript of the name segment confirms the name. "By ear" may be answered, and may do only
  what an un-named line may do: no camera, no timer or reminder, no memory change, no calendar,
  no mute. When the transcript confirms the name, the mark is dropped for the rest of the window.

### F-271 [MAJOR] "A line that opens or ends with somebody's name is not for Operator" drops real answers and follow-ups
- Status: VERIFIED
- Round 26 stock-take (9439464): closed off the hardware: nothing is left in code; its rows for the plug-in page are in F-400. A line the model judges not meant for it no longer closes the follow-up window; the narrow rule is in place. How the live model judges is the plug-in page, row 8.
- Round 20 (c3b30a5): the rule is now the narrow one (a listed name with a comma or "!", and the assistants' names). As expected, more room lines reach the model: 38 of 61. The new instruction lets the model answer NOT_A_REPLY for an un-named line plainly said to somebody else. When it does, the phone says nothing, plays no tone, **and closes the follow-up window**, so a wrong call by the model eats the user's follow-up and the retry after it: keep the window open on NOT_A_REPLY. The same text ("this came just after you spoke") is sent for by-ear lines, where it is untrue. How often the live model gets this right is the live-run question; it is on the plug-in list.
- Round 19 (1e1285b): the five follow-ups are answered again. The cost (run, 82 new lines): fourteen room lines that were dropped are now sent to the model: "are you okay Mom", "can you hear me Dad", "can you help me Mom", "could you pass that Sarah", "did you hear that Mike", "do you want some Sarah", "will you stop it Kevin". This rule has now moved five times and errs both ways each time. Stop tuning it: keep only the cases that are certain (a line that opens with a listed name and a comma; "Hey Siri / Alexa / OK Google"), let everything else through, and rely on the model's instruction to stay silent on talk that is not for it. Measure that with the live model on plug-in day.
- Round 17 (f052559): better on both lists (wrongly dropped follow-ups about a person: 8 of 78, was 21; replies while awaited: none wrong). **New regression:** a follow-up to Operator that has "you" in it and ends with a given name is dropped: "Can you tell me about Michael?", "What do you know about Taylor?", "how do you spell Eleanor", "could you remind me to call Mom", "can you call Dad". All were answered one commit ago. The "you ... Name" test needs the comma. Still answered though for somebody else: titles ("Dr. Patel,"), address words not on the list (kids, dude, sir, coach), names not on the list.
- Round 16 (db09d4a): now a list of 376 given names and address words, never applied while a reply is awaited; the place replies work again and nine of the ten named room lines are dropped. Run on 267 lines. Still dropped though they are follow-ups: one-word ones ("and John?", "Mom?"), a closing name after a comma ("who wrote it, Stephen?", "what about his wife, Michelle?"), names that are also words or towns, which the reply says were left out ("Roger that. And tomorrow?", "Tyler, Texas?", "Eugene, Oregon?", "Jack, how do I change a tire with one?", "Robin, what kind of bird is it?"), titles ("Peter the Great, when did he rule?", "Adam and Eve...", "Tom and Jerry..."), surnames in small letters ("taylor swift, when does she tour?"). Still answered though for somebody else: "Dr. Patel, when is the appointment?", "What do you think Sarah?", "Mike I need to know, what time is it?" (a capital "I" passes for a surname), "Google, what's the weather?". Three that were dropped before are answered again: "Dude, what was that?", "Kids, who wants pizza?". The exemption while a reply is awaited is untested. This rule costs more than it saves when it errs on a follow-up; when in doubt, keep the line: the model is already told to stay silent on talk that is not for it.
- Commit: 6160378   File: core/.../conversation/ConversationTracker.kt:122,274-280
- What goes wrong (run): the rule goes by capital letters and commas, with a list of about 70
  words that are not names.
  - The answer to Operator's own "Which town do you mean?" is dropped when given as "Salina,
    Kansas", "Denver, Colorado", "Paris, France". It was taken one commit ago.
  - Dropped follow-ups: "Seriously, what about tomorrow?", "Honestly, will it rain?", "Again,
    what was that?", "Good, and tomorrow?", "Nice, what about Sunday?", "Denver, then?", "who
    wrote it, Melville?", "what about the capital, Topeka?", "how about next month, April?",
    "And in denver, Colorado?" (town in small letters).
  - Kept, though for somebody else: "Dana can you pass the salt?" (no comma), "Sarah! What time
    is it?", "What do you think, sarah?", "Hey Mike, what time is the game?", "So, Dana, what
    did you think?", "Hey Siri, what time is it?" (the phone then says the time aloud).
  - The rule has no unit test; the list of non-names can be deleted with everything green.
- Suggested fix: never apply it while Operator is waiting for a reply; decide "a person is being
  addressed" from a list of given names and address words (mom, dad, honey, sir, guys, Siri,
  Alexa, Google) in the first two or last two words, with or without the comma, in any case;
  everything else is left to the existing rules. I proposed this rule; it needs the list.


### AC. Round 14, part 5 (3eb6427, d159e22, dd43267): the calendar, the logs, the emulator

### F-280 [BLOCKER] Stop listening does not stop Operator talking, and afterwards nothing can
- Status: VERIFIED
- Round 17 (f052559): 362 Stop times at 250 ms steps (253 plain, 109 Stop-then-Start), with the container glue restated from source: no unasked remark, named answer, phone answer, "Still looking." or refusal started or continued after Stop. The gate is on unasked remarks, checked again after the pause. Small leftovers are in F-330. `GlassesPauseTest` on a device was only read.
- Round 16 (db09d4a): for a session that was answering or asking: fixed and run. Stop from the notification, the screen or the long-press ends the paid voice, the phone's voice, the question in flight, "Still looking." and the kept dropped-question line; an alarm still rings after Stop. **One case left, run:** with "Sometimes" or "Talkative" on, somebody says a line, Stop is pressed within 2.5 s, and 3.5 s after Stop the paid voice **starts** an unasked remark ("By the way, the opera starts at eight.") with the session off and no control left: the notification is gone, a press does nothing, and the orb is asleep so a tap starts a session. Stop cancels the decision in flight but not the one still settling (`AmbientDecider.kt:131-139`), and neither `ambient.decide` nor `speak` asks whether there is a session. The reply says `speak` now requires a session; it does not, and the new test asserts that it works without one. Also: "I dropped your question" and "That's still set" launched just before Stop are still said; a reminder cut by any stop is counted as told and never said again; Stop then Start within 8 s begins inside a follow-up window; swiping the app away does not end the session. Fix: one gate, "is there a session", in front of every voice, and end the settling decision with the rest. `StartTest` presses Stop after the answer has started, so its check is already true.
- Commit: dd43267   File: app/.../transcription/TranscriptionService.kt:56-58,155-157;
  app/.../audio/GlassesAudioCoordinator.kt:51-55; app/.../di/OperatorContainer.kt:324,606; app/.../front/Front.kt:39,83
- What goes wrong (read; to hear it is HW): "Operator, what's on my calendar today"; the reading
  starts; the user presses Stop on the notification, or "Stop listening" on the screen. Ending
  the session closes the microphone only: nothing stops the phone's voice, the paid voice, or
  the question in flight. The orb is then asleep ("Tap to start"), a press does nothing, the
  headset button has been released, the notification is gone. The reading, or the answer, runs
  to its end with no control left that can end it. A user who presses Stop because the wrong
  person walked in hears their calendar finish aloud. The paid voice had this gap before these
  commits; four appointments read by the phone make it matter.
  Smaller, same family: mute, a call and the glasses leaving do not stop a reminder being
  announced or the phone's short lines; a stop mid-sentence opens the microphone at once, while
  the tail is still sounding over Bluetooth (HW); two spoken clips share one "speaking" flag, so
  the first to end cuts the other.
- Suggested fix: when the session ends, stop both voices and abandon the question, in the one
  place the session flag goes false; `cues.stop()` whenever audio is disallowed; stay deaf 300 ms
  after a cut; a test through the service's Stop action that nothing is speaking afterwards.


### AD. Round 15, part 2 (dc807ea, 626763f, 4975ec0): a stalled microphone, and away from home

### F-290 [BLOCKER] Another app takes the microphone and Operator goes deaf with the screen saying "listening"
- Status: VERIFIED
- Round 16 (0be9c30): the blocker is closed off the hardware. Run on the real controller: when Android marks Operator's own recording as silenced, the orb, the words and the notification stop saying "listening" within one frame ("Another app is using the microphone. I'll listen again when it's done."), nothing is uploaded, and listening resumes by itself. The fix rests on that one signal; whether this phone raises it for the Meta AI app is the first HW check. What is left is F-300.
- Commit: 4975ec0   File: app/.../audio/CallMonitor.kt:28-43; app/.../audio/Frames.kt; app/.../transcription/ListenController.kt
- What goes wrong (read; which apps do it on this phone is HW): the user starts a voice recorder,
  records a video, or an assistant app takes the microphone. Since Android 10 the system then
  hands Operator zeros. Data keeps flowing, so the new 3 s stall rule never fires; the detector
  hears a quiet room; the status stays "listening" for as long as it lasts. Only a call app is
  caught. The reply names this as still open; it is the commonest way for the R-51 promise
  ("never silently dead") to fail, and the Meta AI app taking the glasses' microphone is the
  likeliest case of all.
  The system reports exactly this: `AudioRecordingConfiguration.isClientSilenced()`, through the
  recording callback `CallMonitor` already registers. It is used nowhere.
- What was fixed here, and run: the read no longer blocks; three seconds without data is an
  error and the microphone is reopened without recalibrating; a microphone that ever worked is
  retried without end, one that never did ends in an error after about 22 s (it used to hang in
  "learning the room" for good); partial reads are assembled into whole frames.
- Suggested fix: in the recording callback, find Operator's own session and publish
  `silenced`; treat it as a lost microphone: the trouble face with "Another app is using the
  microphone", the muted tone once, and reopen when it clears. As a backstop, two seconds of
  frames that are exactly zero count the same.
- Smaller, same code: the loop polls every 5 ms, about 190 to 290 wake-ups a second for as long
  as Operator listens, where the blocking read made 50 (battery is HW; 15 ms passes every test);
  error codes from the recorder, the clock reset after a slow consumer, and cancellation while
  data flows are untested (7 of 20 one-line changes pass; a busy-spin would hang CI instead of
  failing). If the glasses' link is slow to give its first data, each attempt now fails at 3 s
  where the old read would have waited (HW). A short sound in the second after start can still
  block the main thread until the name model has loaded (`spares` waits for it).

### F-291 [MINOR] Away from home (R-50c): the tunnel as proposed would not "just work"
- Status: OPEN
- Round 27 (the build agent asked for the page and the script to be checked against Tailscale's own documentation): **tailscale.com cannot be opened from the review session either** (not on its network list), so nothing here is checked against the documentation. What could be done: the script's expectations were checked against **Tailscale's own source on GitHub** (`tailscale/tailscale`, main, read on 2027-01-01). Everything the script relies on is there:
  - `tailscale status --json`: top-level `BackendState`, one of "NoState", "NeedsLogin", "NeedsMachineAuth", "Stopped", "Starting", "Running" (`ipn/ipnstate/ipnstate.go`). The script's `-ne "Running"` is right.
  - `Self.DNSName` "ends with a dot": the script trims it. Right.
  - Top-level `CertDomains`: "the set of DNS names for which the control plane server will assist with provisioning TLS certificates". Empty when HTTPS is not switched on: the script's test is right.
  - `Self.KeyExpiry` is a pointer with `omitempty`, and is set only when the node's key expiry is not zero (`ipn/ipnlocal/local.go`). So it is absent once key expiry is disabled, and the script's warning is right.
  - `tailscale serve --bg 8080` is current syntax (the built-in help gives `tailscale serve --bg 3000` for "an HTTP server running at 127.0.0.1:3000 in the background"); a bare port means localhost.
  - `tailscale serve status` prints `https://<name> (tailnet only)` and under it `|-- / proxy http://127.0.0.1:8080`, so the script's `:8080` match finds it; with Funnel the words are exactly "Funnel on"; with nothing shared, "No serve config".
  - `tailscale serve reset` and `tailscale funnel reset` both exist.
  - The first `serve` can send the user through a link to switch the feature on (`enableFeatureInteractive`): the page's "If it shows a link, open it and agree" fits.
  **Not checked anywhere, because only the documentation or the product says it:** the admin console's wording ("Disable key expiry", "HTTPS Certificates", where MagicDNS is); that 180 days is the usual expiry; that `--bg` survives a reboot on Windows; how long the first certificate takes; the Windows install path and whether `tailscale` is on PATH; Android's Always-on VPN with Tailscale and Private DNS. These are the owner's to see on the day: the page already says "write down what doesn't match". One thing the source shows that the script does not handle: `BackendState` "NeedsMachineAuth" (a tailnet that approves devices) gets the generic "not connected" line; harmless.
- Round 26 stock-take (9439464): left: a late reply after the tunnel dropped flips "can't reach" back to connected for one request (`BackendLocator.kt:79`: compare against when the request began); "desk" (a short MagicDNS name) becomes `http://desk:8080` and is not seen as a tunnel. The page wording is done.
- Round 24 (a991471): items 1 to 5 are done, on the real classes: the order is pinned (both order changes now fail); the 411 is for JSON only (57 requests on the real server: chunked audio to `/transcribe` 200, chunked JSON 411, oversize 413, wrong type 415, no token 401); the spoken line "I can't reach your computer. Tailscale may be off on your phone." is recorded in advance and said on the same condition as the screen's (no test names it); the page has both additions, the phone's sign-in, the battery setting and the undo; the trailing dot, "https//", and the edges of 100.64/10 are right over 105 inputs; with Funnel on the script prints only FAIL. Left, all small: a good reply clears the trouble line only on five routes and a late reply after the tunnel dropped can flip it back to connected for one request; "desk" (a short MagicDNS name) is plain HTTP; 12 of 37 one-line changes still pass; the page's word on the build is one vague sentence: say "debug build, installed from your computer; it cannot be updated from a store". **Accepted off the hardware when those are done; the real tunnel decides the rest (Part 3).**
- Round 23 (f8fabd2): the Tailscale support is in (b005c8c) and **nothing unsafe was found**: the backend is not exposed, no cleartext is allowed in release (the main manifest adds only network-state; the one cleartext flag is the old debug manifest), the system trust store is used with no pinning or verifier override, the token is still required behind the proxy (401 without it, run), and neither the script nor the page asks for or prints a key. Conditions 2 to 6 are met; the start script runs only `tailscale status --json` and `tailscale serve status` and changes nothing. Left, before this closes off the hardware:
  1. **"Tried first" is still not pinned.** In the new test the address in use already equals the typed one, so the order cannot matter; the same two order changes pass all twelve tests. Make the address differ first (typed fails, another is found), then bring typed back and assert it is tried and used.
  2. **The new 411 rule leans on every hop keeping Content-Length.** The phone sends audio as `application/octet-stream`; the exemption is for `audio/*` and `image/*`. A chunked octet-stream to `/transcribe` is refused with 411 (run; it was 200), and so is a bodiless chunked POST. Direct from the phone the lengths are fixed (run for the body types). If `tailscale serve` ever re-chunks, everything fails away from home with "Say how long it is." The 411 adds nothing there: those routes have their own size caps. Apply it to JSON only, and test that chunked audio to `/transcribe` is accepted.
  3. **Through the glasses the owner never hears why.** The spoken line is still "I can't reach your computer." The Tailscale reason is on the screen of a phone that is in a pocket. Say "Tailscale is off on your phone."
  4. **The first Save can fail while the certificate is issued** (from memory of how `tailscale serve` works; HW): the app then falls back to the home address and shows "Using 192.168... for now", which looks like success. Add to the page: open the https link once in a browser on the computer; if Operator says "Using ... for now", wait a minute and press Save again.
  5. Smaller: a trouble line can stick after a missed probe while questions still work (mark connected on any good reply); only `onAvailable` is handled, so Wi-Fi to mobile data under an always-on VPN may fire nothing; any VPN counts as Tailscale, and airplane mode says "Tailscale is off" (say "may be off"); a trailing dot on the name (as `tailscale status` prints it) becomes plain HTTP on port 8080; "https//desk..." is accepted as a host called "https"; with Funnel on the script prints FAIL and then an "ok: Away from home" line; the page omits that the phone's own Tailscale sign-in also expires, Samsung's battery limit for the Tailscale app, and turning always-on off in the undo steps; the bounds of 100.64/10 and the ".ts.net" suffix are barely tested (21 of 37 one-line changes pass).
  6. A release build: nothing needs cleartext on the tunnel path now, but no release build is made, signed or tested, the pairing token is still compiled in at build time, and a release build would refuse the home address. Keep saying "debug build" until one exists.
  Thirteen rows for the phone, the PC and a real tailnet are in the reviewer's notes; the page already has the main one (row 26).
- Round 22: **the owner has chosen, in this review session, in their own words: "Go with
  Tailscale".** That is option 1 of this finding, and it accepts ADR-070 on these terms. Build
  agent, what it takes for R-50(c) to be met off the hardware:
  1. HTTPS through the tunnel's own name (`tailscale serve`, the machine's `ts.net` name), so a
     release build works; no cleartext exception. The typed address is kept apart and tried
     first (done and run; pin "tried first" with a test: four order changes still pass).
  2. The app notices that no VPN is up when the address in use is the tunnel's, and says so in
     the trouble line and in Settings > Connection ("Tailscale is off on this phone"), in place
     of "Can't reach your computer".
  3. `start-operator.ps1` checks that Tailscale is running and signed in on the computer, prints
     the tunnel name to type, and warns when key expiry is still on for the machine.
  4. One page for the owner, `docs/AWAY_FROM_HOME.md`, in the order they do it: install on the
     computer and sign in; switch key expiry off for the computer; install on the phone, same
     account, and set it as always-on VPN; what to type into Operator; what it costs in battery
     (unknown until measured: say so); what still has to be true (the computer on and awake).
     Nothing in it may ask for a key or a secret to be pasted anywhere but Tailscale's own app.
  5. A row on the plug-in page: Wi-Fi off, mobile data on, "Hey Operator, what time is it in
     Tokyo" is answered; then Tailscale off on the phone, and the app says why.
  6. Until 1 to 5 are in and tried, first run and the trouble text keep saying that Operator
     works on home Wi-Fi only.
- Round 17 (f052559): Settings shows what was typed with "Using ... for now", and Save without a change types nothing (locator run; the screen only read). "Tried first" is still not pinned: the new assertion runs when the address in use already is the typed one; four order changes pass.
- Round 16 (0be9c30): a typed address is now kept apart, tried first, and never replaced by a found one (run: seven scenarios). The handoff says only a debug build works today, and why. Left: the Settings box is filled with the address in use, not the typed one, so opening Settings at home and pressing Save turns the found home address into the typed one and the tunnel address is gone; show the typed address in the box and "found at ..." beside it. An address typed before this update is read as found and is still overwritten until typed again: one line in the handoff. No test pins "tried first" (six one-line changes pass). The rest waits for the owner's choice.
- Commit: 4975ec0   File: docs/DECISIONS.md (ADR-070, proposed); app/.../backend/BackendLocator.kt;
  app/src/debug/AndroidManifest.xml:10; app/src/main/AndroidManifest.xml
- ADR-070 proposes Tailscale on the phone and the computer, the computer's 100.x address typed
  once, "nothing in the app or the backend changes". Against the code (read):
  - **The typed address is overwritten.** When a probe of it fails once (tunnel off, key
    expired, a cold tunnel slower than the 2 s probe), discovery finds the home address on the
    local network and saves it over the typed one. Away from home the phone then holds an
    address that cannot work, and broadcast discovery does not cross a tunnel. One blip at home
    is enough.
  - **A release build refuses it.** The address is plain HTTP, and only the debug manifest
    allows cleartext. This is already true of the home address today: **the owner can only be
    running a debug build.** Say so in the handoff, or fix it.
  - What the owner must do is more than "install something": an account, the app on both
    machines, key expiry switched off on the computer (180 days by default, then it silently
    drops out), Android's one VPN slot given to it and set always-on, the computer kept awake.
  - When the tunnel is down the app says "Can't reach your computer" and nothing about the
    tunnel.
- What would meet R-50(c), in order of least for the owner to do:
  1. Keep the tunnel, and make it hold: a typed address is kept apart and never overwritten
     (typed, then discovered); HTTPS through the tunnel's own name (`tailscale serve`), no
     cleartext exception; the app notices "VPN is off" and says so; a test for each.
  2. Or a tunnel that needs nothing on the phone (an HTTPS name published from the computer).
     The door is then public and the token is the only lock, so the token must be long and
     rate-limited.
  3. Or the backend on a small always-on host. Nothing at home to keep awake; speech then
     passes through a rented machine.
  This is the owner's choice and has been put to them. Until it is made and proved on mobile
  data, R-50(c) is not met, and the first-run and trouble texts should say plainly that
  Operator works on home Wi-Fi only.


### AE. Round 16, part 1 (0be9c30)

### F-300 [MAJOR] "Another app is using the microphone": wrong tones, a tile that still says listening, and one signal to rest on
- Status: VERIFIED
- Round 17 (f052559): run on the real controller: no rising tone while still taken; a tap while taken plays the falling tone and reopens nothing; after recovery the room is not relearned and the whole sentence is heard (2,460 of 2,460 ms, was 1,760); a blip costs nothing; the half sentence before the take goes through the name gate, not around it; the tile says "Mic in use". Left for the phone: whether Android raises the flag for Meta AI, the microphone switch wording, and exact zeros in a loud room.
- Commit: 0be9c30   File: app/.../transcription/ListenController.kt:234-241,403,441,456;
  app/.../di/OperatorContainer.kt:324-329,641-645; app/.../reach/OperatorTile.kt:25-28; app/.../front/Front.kt:58
- What goes wrong:
  - (run) A sentence still being transcribed when the microphone is taken overwrites the
    "taken" status when it finishes; the next frame puts it back. The tones follow the flips:
    falling at 1.1 s, **rising ("listening again") at 1.7 s while the microphone is still
    taken**, falling again at 2.7 s.
  - (read) The words invite a tap; the tap reopens the microphone, which plays the rising tone,
    finds it still taken, and plays the falling one a second later.
  - (read) The tile says "Listening" and shows active while taken, and while reconnecting.
  - (run) After it is over, the detector relearns the room for a second, so "Operator" said
    straight after the rising tone loses its first 0.7 s, which is the name. And a blip shorter
    than a second costs the sentence in progress and the attention window with no sound at all.
  - (speculation, HW) The same flag is raised when the phone's microphone switch is off, or
    when Android stops treating Operator as allowed to record. "I'll listen again when it's
    done" is then untrue and never comes true.
  - (speculation, HW) Ways to be deaf that the flag would not show: the Meta AI app taking the
    microphone inside the glasses, so the link carries silence or comfort noise; another app
    taking the voice link, so Operator's recording moves to the phone's microphone. If Meta AI
    records as a call, the user sees "On a call" instead.
  - The declined backstop: the reason (a headset may send exact zeros in a quiet room) holds for
    the glasses and not for the phone's own microphone, which never does.
  - Tests: the status can be left stuck on "taken" for ever and the test passes; nothing tests
    the tones, the notification, or the order against the other troubles.
- Suggested fix: transcription finishing must not leave "taken"; a tap while taken does
  nothing but say so; the tile follows the listen status; send what was captured instead of
  discarding it and do not reset the detector; if no other live recording is listed, say
  "Android isn't letting me hear. Check the microphone switch."; two seconds of exact zeros
  counts as taken on the phone's own microphone, and on the glasses log zero-runs for the first
  session and decide then.


### AF. Round 16, part 2 (db09d4a): what is left of the misheard name

### F-310 [BLOCKER] The word "operator" anywhere in the clip gives full powers, and a false hit inside a real window is trusted
- Status: VERIFIED
- Round 17 (f052559): 661 script blocks from the phone through the real route. None of the listed sentences, and no chain of false hits, creates, changes, photographs, reads the calendar or mutes any more; a false hit inside a real window neither extends it nor costs the user their 8 s; one-breath named requests are not refused with any kind of spotter hit; the refusal is said every time, for mute too; a by-ear line the model has nothing for ends in the falling tone. What is left is F-330.
- Commit: db09d4a   File: core/.../conversation/ConversationTracker.kt:91,94,100,150
- What goes wrong (run through the real route):
  - The by-ear mark is dropped when the name "is written down", and that is tested as the word
    appearing anywhere in the clip, which passes over `WakeWord`'s own "talked about" rule. With
    the spotter hitting on it:
    - "I told the operator. Remember that the code is 4412.": **stored**.
    - "Okay, remember that the operator code is 4412.": **stored**.
    - "Smooth operator. Look at that.": **a photo is taken**. One commit ago a same-breath
      question was always by ear.
    - "Call the operator." / "I'm the operator." / "Smooth operator.", a pause, and the next
      line from anyone: timer set, memory stored, photo taken.
  - A false hit inside a real window counts as sure and extends it: "Hey Operator." with nothing
    asked, a false hit 5 s later, "set a timer" 5 s after that, about 12 s after the name: set.
    After a tap, three false hits 5 s apart carry the window to 20 s: "remember that the code is
    4412": stored.
  - A memory said this session is in the prompt for an un-named question for ten minutes: the
    kept exchange carries "the gate code is 4412" verbatim whatever `named` is
    (`DecisionController.kt:225,357`). Retrieval withholds it; the conversation hands it over.
  - The other side of the same rule, for a user who did say the name: when the name clip is
    written "Hey.", "Oprah.", "Operate her." or comes back empty, the command after it is
    refused: "Say my name first, and I'll do that." once, and on a second try within a minute
    **only the falling tone**. "Mute" by ear is neither done nor refused; it goes to the model.
    Two of the five spellings in the repo's own test now refuse. How often a bare "Hey Operator"
    is written without the word is HW, and it decides whether this is rare or daily.
  - Unpinned: withholding memories for un-named questions on the model path can be switched off
    with all 314 backend tests and both exchange suites green; so can the camera by ear, the
    same-breath mark, and "a second false hit is not sure".
- Suggested fix: the name is written down only when the clip is the name alone (with a greeting
  or an article), or opens with it, and never when `WakeWord` says it was talked about; "sure"
  ends at the old limit and a hit inside it does not extend it; a memory exchange is kept as a
  placeholder, as the calendar is, and no conversation is sent with an un-named question; the
  refusal is said every time, in words that help ("Say 'Operator' and the request together");
  mute by ear gets the same sentence. Exchanges for each, through both halves.


### AG. Round 17, part 1 (32e7c51)

### F-320 [BLOCKER] "Operator, never mind" while an alarm rings also deletes the last reminder, without a word
- Status: VERIFIED
- Round 18 (d0261c2): through the real chain, with the real `LocalTools.dismissed()`: "Operator, never mind / cancel / stop / thanks / shut up" to a ringing alarm stops the alarm and keeps the reminder; the next one within the minute takes the reminder back and says so. The same hole under other words is F-350.
- Commit: 32e7c51   File: app/.../di/OperatorContainer.kt:527-540
- What goes wrong (the container branch restated in the driver, and read): "Operator, remind me
  at five to call Dana"; twenty seconds later an alarm rings; "Operator, never mind" (or
  "cancel"). The alarm stops, the falling tone plays, and the reminder to call Dana is gone.
  The branch calls `undo()` before it asks whether something is ringing, and when something is,
  throws away what `undo()` returned. Same class as F-260: a reminder removed that nobody asked
  to remove, and nothing said.
- Suggested fix: ask `stopRinging()` first; call `undo()` only when nothing was ringing. A test
  at the container, or move the branch into `LocalTools` where it can be tested.


### AH. Round 17, part 2 (f052559): what is left of the name rule and of Stop

### F-330 [MAJOR] After the blocker fixes: a refused memory stays in the conversation, and the edges of "by ear"
- Status: OPEN
- Round 27 (f31aebf): **lowered to MAJOR: no blocker is left in it.** 1,289 sequences through the real tracker, controller and route. The 855 earlier ones are clean (0). Unasked remarks and the button carry nothing said by name in any run (197 presses, conversation empty in all). Nothing un-named or by ear completes a memory (74 tries). The hard rule holds (0 in 5,284 blocks). Cuts end by age; sixteen, twenty or forty named lines in a minute bring nothing back. Every joined memory is said back. The wait for the rest survives a tone, the time, a timer, the button and what others say.
  **Why it is no longer a blocker.** What is left (23 of 434 new sequences) has one shape: the owner asks about their own data by name, then asks again by name ("say that again"), and then, inside eight seconds, a line without the name follows. The private exchange travels once more to the same model that has just answered from it, and the answer is spoken where the first two were: to the owner. Nobody new learns anything, nothing is volunteered, nothing is stored or changed. The earlier rounds' leaks were of another kind (stored values riding along with unrelated questions minutes later, and into unasked remarks). It remains a hole in a rule this file set, so it stays open as major until closed:
  - **A. A named follow-up answered from the conversation is not marked** (18 sequences). "Operator, what's my pin?" / "Your pin is 123." (marked) / "Operator, say that again" / "Your pin is 123." (not marked: nothing was looked up for "say that again") / anyone's "what was that again?" carries it. Also "spell that", "and the last digit?", and the same about reminders. **One rule: an exchange is the user's alone if the conversation sent with its request held any exchange that was.** It inherits. The cost (after a private answer, un-named follow-ups get no context until the talk moves on) is accepted.
  - **B. The word test misses other forms** (1 found; the function says more exist): stored "Dana prefers email", "what does she prefer?" / "E-mail."; "4417" answered "Four four one seven"; "555 1212" answered "5551212". **Stop guessing from words: mark the exchange whenever a memory was actually put into the prompt for it.** If that over-marks because memories are fetched for most questions, fix the fetch (a relevance floor), not the mark.
  - **C. A statement the transcriber ends with "?"** (4): "Operator, remember I'm allergic to penicillin?", "remember the code four four one seven?". Let `reminisces` be true only for "remember when / what / who / where / how ..." and for "remember" + at most three words with no I, I'm, my, digit or number word; everything else after "remember" is the user's alone.
  Smaller:
  - A begun memory is still dropped without a word when the model says nothing to the next named request ("I don't have an answer for that one."), and when the wait lapses (about 37 s after the reply, not 30): "Operator, it's May third" then goes out as a bare question. Keep "I've dropped that memory." owed until it is said.
  - **A crash to remove**: `DecisionController.kt:197`, `while (between.first() ...)` throws on an empty deque when a named line began 295 s or more before it is asked. Not reachable with today's timeouts as far as I can see, but it is one `isNotEmpty()`.
  - A bystander's "and she said yes" 1.5 s after a whole command makes a second memory beside the first ("My pin is 123" and "My pin is 123 and she said yes"); only the second is said back. Do not join once the reply has arrived, or replace.
  - The read-back goes through the computer's voice in both modes, so the stored text goes to the speech provider for every joined store: say so in ARCHITECTURE, or use the phone's voice.
  - The calendar's placeholder exchange is still carried; "I've dropped that memory." rides in the next exchange.
  - Unpinned (29 of 86 new one-line changes, and 27 older ones, pass everything): the route line that passes on the model's mark, never or always; which phone answers are personal ("never personal" passes every test); the read-back on the route; the ten seconds' difference; the cut never expiring; an un-named "no, make it". No scripted exchange exercises the model-answer mark or the read-back: add one each.
- Round 26 (9439464): **the structure is right and the class is closed; four narrow holes keep this open, each a flag or a count.** 855 sequences through the real tracker, controller and route. All 44 sequences that leaked at 936bdec are closed but one. No un-named or by-ear line completes a memory (0 in 855) and the hard rule holds (0 in 5,284 blocks). The phone half and the real route agree in 243 of 243 calls. Removing any of the five parts fails a test. What still reaches a request made for somebody un-named (14 of 855):
  1. **A memory read back.** "Operator, what's my pin?" / "Your pin is 123." / anyone's "what was that again?": the exchange is carried, verbatim. An answer made with memories in the prompt is the user's alone: have the route say so in its reply, and mark the exchange on that. (6 sequences.)
  2. **A question mark decides privacy.** "Operator, remember that my pin is 123?" (the transcriber's "?") / "Do you want me to store that?": carried to the next un-named follow-up. Exempt only what the engine itself calls reminiscing ("remember the Alamo?", "remember when ..."), not anything ending in "?". (2)
  3. **Reminders.** "Operator, what reminders do I have" / "One: call the bank about the loan, at 5:00 PM." is carried verbatim, and so is the confirmation of one being set. The calendar already travels only as "(Read from the calendar.)": do the same for reminders. (4)
  4. **Only sixteen cuts are remembered.** After sixteen more named lines inside the minute, the oldest named line and its reply return to unasked remarks and the button; and six such sequences leave the phone and are stopped only by the computer's second check. Expire a cut by age, not by count. (2)
  Also: **the remark button carries the last named exchange** (38 of 141 presses): either send it nothing of the kind, or treat the wearer's own press as named and say so. "Operator, never mind", "Operator" alone and "Operator, mute" never pass through `ask()` and stay in the unasked window with the name (harmless content; cut them too).
  **On saying it back** (the build agent asked): agreed for whole memories - the owner was told confirmations do not read private details aloud, and I will not overrule that from here; it goes to the owner as a choice. But **anything put together from pieces must be said back, by whichever side joined it**: today a hanging command joined by the phone to a bystander's line is stored with "Understood." ("Operator, remember my wife's birthday" + "she said yes" is stored as "My wife's birthday she said yes"; "remember that my pin is" + "Pass the salt."). And let "Operator, what did you just store?" read the last one back to the named user.
  Smaller, same area:
  - **A waited-for memory is dropped without a word** by a named request the phone answers (time, a timer), a bystander's un-named question, a by-ear line, the button, or any tone; "Operator, it's May third" then goes to the model as a question. Say "I've dropped that memory." whenever a live half is discarded, and do not let un-named or by-ear lines end the wait.
  - The thirty seconds start at different moments on the two sides: a completion 27.5 s after the reply is sent as "the rest" and the computer has lapsed.
  - "it's X" completes anything ("My wife's birthday is raining"); it is said back, so it is heard. Leave it, or refuse a value that is a clause.
  - Regression from item 2 of F-370: after any tone, "Operator, forget that" about a memory just stored says "I've dropped this conversation. Nothing saved has changed." where it asked "Forget what I just stored?". A tone should clear the pending question only.
  - Cost of the change, accepted: an un-named follow-up sees one exchange back, and a room line said before a named question is not seen by it.
  - Unpinned (35 of 111 one-line changes pass everything): the thirty seconds on either side alone as five seconds; only one cut remembered; the button given every exchange; memory replies not marked; "remember this" + anything completing.
- Round 26 (e6a9ce8): `recentComments` are now filtered on the route as the transcript is (pinned). **A memory read back still travels**: "Operator, what is my pin?" / "Your pin is 123." reach un-named, unasked and button requests in the transcript and the comments, on the computer's side; an answer that reads a memory aloud is the user's alone. (Whether the phone still sends it after 9439464 is being checked.) Small: the new line recomputes the filter once per comment (38 s for a 114 KB request: compute it once); it matches exact strings.
- Round 25 (936bdec): **still a blocker, narrower.** The sixteen sequences of round 24 that fell inside the rule are closed (three, four and five breaths; the 1.6 s breath; the value said again and stored; the two-step by name; the glued question; by ear). No un-named speaker can complete or alter a half memory (14 tries, real route). But 19 of 227 new sequences still put a piece of a named memory command into a request made for somebody un-named, and the new completion stores wrong memories:
  1. **The rest of a half command, said without the name, is itself sent to the model as an un-named question.** "Operator, remember that my pin" / "Tell me the whole thing ..." / three seconds / "is 123": the phone sends `is 123` un-named, the computer passes it to the model ("What was said to you: is 123"), and it is then kept as an ordinary exchange for everyone. Also "is it 123", "should be 123", "or 123", "is May third". Fifteen sequences. (`ConversationTracker.kt:151`; `DecisionController.kt:188-199`; `MemoryVoice.kt:85`.)
  2. **A named piece inside the range is kept for everyone** when it sounds like a request or is joined to a named question: "...my pin" / "Operator, is 123"; "Operator, remember that my pin is" / "Operator, what time is it" / "123" (sent as "what time is it 123"). Four sequences. (`DecisionController.kt:449`.)
  3. **Wrong memories, silently.** After "Tell me the whole thing", 34 of 51 named lines were stored as the completion, with "Stored." as the only word: "Operator, text Sarah I'm running late" is stored as **"My wife's birthday text Sarah I'm running late"** and the request is lost; likewise "I'll tell you later", "hold on", "I changed my mind", "not now", "good morning", "the Chiefs won last night". "Operator, my wife's birthday is May third" is stored as "My wife's birthday my wife's birthday is May third". And, as before, a bystander's statement within 1.5 s of a command that the transcriber left without a full stop is stored inside it ("My pin is 123 she said yes").
  4. The edges disagree: fifteen seconds on the phone and thirty on the computer; "That took too long ..." closes the range, so with a slow computer a value at 29 s goes out; a value said before the command ("123" ... "Operator, remember that my pin is") is not covered on either side.
  5. Regression: "Operator, remember the Alamo?" / anyone's "what year was that?" now reaches the model without the exchange it follows.
  6. Nothing in the exchange suites pins the rule (removing it fails only unit tests); the thirty-second window can be five seconds or five minutes with every test green; the by-line list is now shadowed by the range in every test.
  **Stop patching this line by line; it has been three rounds. Two structural changes close the class:**
  - **A. What an un-named request may carry.** An un-named reply or follow-up is sent with the exchange it follows (the last question and answer that were not for the user alone) and its own line, and **no raw transcript window at all**. Unasked remarks and the remark button, which need the room, get the window **minus every line from five seconds before a named line to the end of the reply to it** - not only memory commands: anything said to Operator by name and Operator's replies are the user's, not the room's. That removes the need to recognise what "begins as a memory command", covers a value said before the command, and gives reminiscing questions their context back (5).
  - **B. While Operator is waiting for the rest of a memory** (from "Tell me the whole thing" until it is completed, dropped or lapses - one number, on both sides): a line without the name is not sent anywhere; it gets the name-first sentence once. A line with the name completes the memory only if it has the shape of the missing part (begins "it's / it is / that's", or is a short value when the begun part ends in "is" or names a thing that needs one); anything else is an ordinary request, and the half is dropped with "Okay, I've dropped that." **Every store says back what was stored** ("Stored: my wife's birthday is May third."), so a wrong one is heard at once. A bystander's line is joined to a memory command only when the command ends hanging or the line begins mid-sentence ("and ...").
  - Exchanges for 1, 2, 3 (two), and one that fails when the rule in A is removed.
- Round 24 (0838205): **raised to BLOCKER: a value that is stored at the time still reaches the model in a request made for somebody un-named.** Run through the real tracker, controller and `/decide` route. What is fixed: the scripted case (two lines, pause up to 1.5 s, any tail length); unasked remarks (the computer filters whatever `named` says); a request made while the store is in flight; "Stored." alone; "forget about it, we are late". The wearer's own named follow-ups lose nothing. What still leaks, each followed by a named question and anyone's un-named follow-up:
  1. **Stored value.** "Operator, remember that my pin is" / 1.6 s / "123" / "Tell me the whole thing ..." / "Operator, remember that my pin is 123" / "Stored." The model is then given `Someone: 123`. The stray "123" was its own utterance, said before Operator answered: it is not one of the question's lines, it lies before the fifteen-second window (which starts at Operator's line), and the word match ignores anything of five characters or fewer. Same with "Bob". The same line goes out in unasked remarks and the remark button.
  2. Three or more breaths: "Operator, remember that" / "my pin" / "is 123": `Someone: is 123`. The tracker joins one continuation and the computer's join drops one following line.
  3. **The answer to "Tell me the whole thing" is sent to the model and kept for ten minutes.** "Operator, remember my wife's birthday" / "Tell me the whole thing ..." / "Operator, it's May third": nothing is stored (the model is asked instead), and every un-named request for ten minutes carries `Someone: it's May third`. The fifteen seconds cover the transcript window only, not the conversation list. Better: let the second step complete the memory; at least keep that exchange for the user alone.
  4. A bystander's question glued on: "Operator, remember that my pin is 123" (no full stop from the transcriber) + within 1.5 s "Did you feed the dog?": the joined line ends in "?", is not a command, is answered by the model, nothing is stored, and the joined line stays in the conversation. With a lower-case line the memory is stored as "My pin is 123 did you feed the dog".
  5. By ear with no word standing for the name: "[ear] remember that my pin is 123" is cut to the question "is 123" (the first word is dropped unconditionally, `ConversationTracker.kt:329`) and sent un-named.
  - One rule closes 1, 2 and 5: **from the first line of anything that begins as a memory command until Operator's reply to it, every transcript line is withheld from un-named and unasked requests, by line, whatever its length**, and the same range again when the command is said whole afterwards. Do not append to a question that is already a whole memory command (4). On the computer, keep joining while the joined text is still half a command.
  - How often the orderings in 1 and 2 happen on the phone is HW (the stray value's text must arrive before Operator's line); the logic is not.
  - Nothing pins the new line logic: 18 of 55 one-line changes pass everything, among them "only the last line of a two-line question is remembered" and "lines of a refused attempt are not withheld"; the container's `decision.ask(question, ambient.line)` is run by no test; the new exchange fails only through its replies row.
  - Small: the route does not filter `recentComments`; a missing time zone silently uses the computer's.
- Round 23 (fe72591): two leaks found while checking the exchange suite (run through the real route):
  - **A memory said in two breaths reaches the next un-named speaker.** "Operator, remember that my pin is" / half a second / "123": stored. Then, within the minute, "Operator, who wrote Moby Dick?" and anyone's "when was he born?": the request carries `Someone: Operator, remember that my pin is` and `Someone: 123`, and the computer passes both to the model. The phone withholds by words (a tail of three characters is too short to match, and the first half is kept because it holds the name); the computer's filter looks at one line at a time, and half a command is not a command. Withhold the transcript entries that made up a memory question by identity, not by their words; on the computer, join consecutive lines before testing.
  - **The computer strips memory lines only when the request says "un-named", and the phone leaves unasked remarks and the remark button marked as named.** An unasked decision whose transcript holds the command and "Stored." reaches the model whole unless the phone's own filter caught it. Strip unless the request is a named direct address.
  - Small: for fifteen minutes after "Stored." any room line with the word "stored" (or "noted", "understood") is withheld from un-named context; a line beginning "forget ..." ("forget about it, we are late") is dropped with Operator's next line; a missing or invalid time zone silently uses the server's.
- Round 20 (c3b30a5): eight refusals no longer push the stored line out; "commute" is no longer hidden by "mute"; nothing leaks at 14 or 16 minutes. Left: lowercase "vitamin a" refused; every one of these changes is untested (the fifteen minutes, whole words, the hanging words); (3), (5), (6) as before.
- Round 19 (1e1285b): the two leaks are closed and run: a request refused for want of the name is neither kept nor passed on (12 sequences, at 20 s, 5 min and 9.5 min), and an unasked decision gets the same filtered lines; ordinary context still travels ("and tomorrow?" carries Denver); the new refusal sentence is said every time; Stop drops a remark being considered (362 Stop times, 25 of 25 in the case that failed); the un-named-memory rule is now pinned by a backend test. Left: (1) the withheld list is capped at 16 entries and each refusal adds two, so eight refused requests inside a minute push the stored line back out: "4412" was in the request (run); expire by the transcript window, not by count. (2) The withholding is a substring test: a refused "mute" hides the room's "my commute was awful today" from later decisions. (3) After "Tell me the whole thing", the loose half ("4412", or the retry "the gate code is 4412" said without the name) goes out as a room line for a minute. (4) "Left hanging" refuses whole sentences ("remember that I take vitamin A", "remember this is where the car is") and stores stubs ("The gate code was", "I parked at", "The meeting is on"). (5) Declared: the answer to a named "what's the gate code?" stays in the conversation for ten minutes and in unasked decisions for one. (6) "The operator." alone, a timer due after Stop, a phone line cut by Stop: unchanged. Unpinned: the Stop fix (`drop()` can do nothing), the un-named refusal in the withheld list.
- Commit: f052559   File: app/.../decision/DecisionController.kt:270,363-368; core/.../conversation/ConversationTracker.kt:263;
  app/.../di/OperatorContainer.kt:397,466; app/.../tools/LocalTools.kt (TOGETHER)
- What goes wrong (run):
  - **The refusal path keeps what it refused.** Name written "Hey." then "remember that the gate
    code is 4412": refused with "Say Operator and the request together". The user does exactly
    that and it is stored. Five minutes later a false hit and "what is the gate code": the
    request carries `Someone: remember that the gate code is 4412` in its conversation. Only
    exchanges with a memory reason code are held back; a refused one is kept as ordinary talk for
    ten minutes. Do not keep an exchange whose answer was a name refusal.
  - An unasked (ambient) decision in the minute after a named store still gets the original
    line in its transcript, so the model sees the secret while deciding whether to chime in.
  - "The operator." and "A operator" alone, with the spotter hitting, still confirm the name, and
    then the next line from anyone has every power (photo, memory, calendar, mute: run). This is
    the stated design, kept because transcribers write "Hey Operator" that way. It is the one
    place left where a bystander's sentence after a spoken "the operator" is trusted. Decide it
    with the phone: if the transcriber never writes the name with an article, drop the articles.
  - A user who said it in one breath and was misheard ("Hey operate her, set a timer for ten
    minutes") is told "Say Operator and the request together, and I'll do that.", which is what
    they did. For a one-breath by-ear line say "I didn't catch my name. Say it again, or tap."
  - After Stop: a timer or reminder that comes due is still said in the glasses and the sleeping
    orb cannot stop it (it was asked for, and it is one line); a phone line cut by Stop still
    opens the follow-up window for a Start one second later; Stop then Start within 2.5 s of a
    room line still makes the unasked remark about it.
  - "Operator, remember that the gate code is" / pause / "4412" stores "The gate code is" and
    leaves "4412" as a loose line sent with un-named questions for a minute.
  - Unpinned by any test: memories withheld for un-named questions on the model path (still
    passes all 315 backend tests when switched off); a second hit inside an ear-only window; the
    awaiting-reply exemption; "Operator error." counting as the name if the pattern loses its
    end anchor. 24 of 80 one-line changes pass.
- Suggested fix: as given with each item; and one exchange through both halves for the refused
  memory, and one backend test that an un-named question's prompt holds no private memory.


### AI. Round 18, part 1 (defa2bb)

### F-340 [MAJOR] The fix for un-named corrections sends room talk to the model and answers it aloud
- Status: VERIFIED
- Round 21 (6fa6cc2): one leftover moved to F-370: after a dropped room line the pending reply is given back by the tracker but the controller has already spent it, so "Salina" after a dropped line reaches the model as an un-named question and does not complete "Which town do you mean?".
- Round 20 (40bd02c): 400 sequences through the real phone half: none of the listed room lines is sent on or spoken to, nothing changes, and the user's follow-up after them is still heard; "Say my name with that." is said once a minute; the named corrections work with any punctuation. Small leftovers go to F-261: "make it 350 degrees" and "make it ten" within a minute of something being set still draw the nudge; a dropped room line still eats a pending reply to Operator's own question ("Which one?" / room: "make it snappy" / user: "the second one" is not heard).
- Commit: defa2bb   File: core/.../conversation/ConversationTracker.kt:139,288; app/.../tools/LocalTools.kt:367-369;
  app/.../decision/DecisionController.kt:268,282
- What goes wrong (run; nothing is changed in any of these, the rule holds):
  - A new pattern makes an un-named line in the follow-up window a question when it opens with
    "make it", "change that to", "snooze", "wake me", or has "cancel/delete/stop ... timer/alarm/
    reminder". It is wider than what the phone then handles. Silent before, now sent to the
    computer and possibly answered aloud: "and make it snappy", "please make it stop", "cancel
    the reminder email", "delete the timer app", "No. Make it two."
  - Ordinary room lines now draw a spoken "Say my name first, and I'll do that.": "wake me up
    when it's over", "wake me when dinner's ready", "snooze button is broken"; and within a
    minute of anything being set, "make it a double" draws "Say my name with that.", every time,
    with no once-a-minute limit.
  - The likeliest transcript misses: "No. Make it six." with a full stop goes to the model,
    un-named and named alike (named, the reminder stays at five). Un-named "I meant six" is
    still met with silence, contrary to the reply.
  - A bystander's matching line closes the user's follow-up window: `who wrote Moby Dick? / make
    it two / when was he born?` drops the last line.
  - The new pattern has no unit test; four exchanges cover it.
- Suggested fix: one shared pattern for the tracker and the phone; a line the phone does not
  answer is dropped, never sent on; the nudge only when a time or length parses, or "snooze"
  stands alone; any punctuation between "no" and the rest; restore the window when a line was not
  for Operator.


### AJ. Round 18, part 2 (5ad3cd8, d0261c2)

### F-350 [BLOCKER] A named "no" or "cancel it" meant for something else takes the reminder
- Status: VERIFIED
- Round 21 (6fa6cc2): the blocker is closed. A grid of four things (reminder, timer, alarm, memory) by sixteen take-back words by twelve situations, 1,088 blocks through the real chain with the container wiring restated from source: **taken back at once though something was said in between: 0 of 576. Anything but "stopped, nothing else touched" while ringing: 0 of 64. A memory deleted without the question: 0 of 272.** A direct reply is still instant for all sixteen words. The hard rule holds over 3,313 blocks, and 84 bystander yes-words to the two new questions changed nothing. Every earlier blocker sequence (F-260, F-310, F-320, F-360 a to d) passes. What is left is F-370.
- Round 20 (c3b30a5): the hard rule holds (3,080 un-named and by-ear lines). The rule holds for "no", "cancel it", "undo", "scratch that", "forget that" against spoken words, and a direct reply is still instant (12 of 12). It did not hold at this commit in four ways; 6fa6cc2 answers the first and part of the third and is being replayed against a full grid: (1) "never mind / forget it / cancel / cancel that" had no in-reply check: after "It's 4:00 PM." they cancelled at once; (2) the same words said to Operator's own question "Cancel the reminder ...? Say: Operator, yes." **cancel**, and still cancel after the question has lapsed: to a yes-or-no question "never mind" is a no; (3) tones, announcements and ringing are not "said or sounded": after a falling tone, a timer announcement, or an alarm stopped by "never mind", "Operator, cancel it" / "no" / "yes" to a pending question still act; (4) a yes does not stop what is ringing first: question pending, the alarm rings, "Operator, yes": the reminder is cancelled (or the memory forgotten) and the alarm is still ringing. Also: bare "okay", "ok", "sure", "yes?" confirm on the phone where the computer refuses them; the ask-first path cannot be reached after any named question to the model ("Operator, what's the capital of France", "Operator, cancel it" goes to the model, which may say it cancelled); a lapsed question is not owned up to. Unpinned: the name check on "cancel it / no" right after a confirmation; un-named "forget it" becoming a named "forget that"; bare "do".
- Round 20 (40bd02c): at 40bd02c (before the take-back rule of c3b30a5, which is being replayed): the hard rule holds over 3,382 sequences; an alarm is stopped first by any named cancelling word, 150 of 150 bystander attempts leave it ringing; a bare "no", "wrong", "that's wrong" is sent on unless the confirmation was the last thing said. **A correction to what I wrote in F-350: "never mind" was not safe.** Run at three commits: reminder set, anyone's un-named question answered by the model, "Operator, never mind" cancels the reminder; the same after an unasked remark, after "It's 4:00 PM.", with "forget it", "cancel", "cancel that", and still at 45 s. And a reminder or timer announcement does not count as something said: timer set, reminder set, "Your timer is done.", "Operator, no" cancels the reminder; memory kept, an announcement, "Operator, forget it" deletes it. Both must hold under the take-back rule: every take-back word, "never mind" included, and announcements count as said. Nothing tests the container lines that feed "the last thing said"; removing them brings the fault back with every test green. Being checked at c3b30a5.
- Commit: d0261c2   File: app/.../tools/LocalTools.kt:96-99
- What goes wrong (run through the real chain; all named, so the name rule is intact):
  - **While an alarm rings:** "Operator, remind me at five to call Dana"; the alarm rings;
    "Operator, cancel it" (or "no", "undo", "scratch that"). Said under the ringing: "Cancelled
    the reminder for 5:00 PM: call Dana." The reminder is gone and **the alarm is still
    ringing**. The ringing check covers the dismissal words only.
  - **A "no" that answered something else.** After "Operator, remind me at five to call Dana",
    each of these ends with the reminder cancelled:
    - anyone's un-named "what's the weather tomorrow", a model answer ending in a question,
      "Operator, no";
    - an unasked remark "...Do you want the extended forecast?", "Operator, no";
    - an unasked "The capital of Australia is Sydney.", "Operator, that's wrong";
    - un-named "what time is it", "It's 4:00 PM.", "Operator, no";
    - a timer set; a bystander's "is that for the eggs" answered by the model; "Operator, no":
      the timer goes;
    - a deletion asked first ("Forget the one about your wifi password? Say: Operator, yes."),
      then the reminder, then "Operator, no": the reminder goes and the deletion is left open.
  - "Operator, never mind" is already stricter (it takes back only when the phone's own
    confirmation was the last thing said), and is safe in all of these.
  - In F-261 I listed "Operator, no" going to the model as a fault. A bare "no" cancelling was
    the wrong cure, and that is on my wording.
- Suggested fix: something ringing is stopped first, whatever the cancelling word. A bare "no",
  "wrong" or "that's wrong" cancels only when the phone's confirmation was the last thing
  Operator said (the condition "never mind" uses); "no, cancel it", "cancel it", "undo",
  "scratch that" name their intent and may keep the minute. An exchange for each sequence above.


### AK. Round 19, part 1 (8d54bcf, 1e1285b)

### F-360 [BLOCKER] "Operator, forget it" deletes the memory just stored when it was said to something else
- Status: VERIFIED
- Round 20 (c3b30a5): through the real route: in about a hundred store sequences a memory was never deleted without the question "Forget what I just stored? Say: Operator, yes."; the four sequences that lost one are each safe now ("forget it" after a useless answer: tone only; to "drop the old one?": "Okay, I'll keep it.", both kept; with an alarm ringing: "Stopped."; after a by-ear exchange: it asks); un-named and by-ear yes-words to the new questions changed nothing in 201 of 201; a yes after other spoken words is stale and does nothing. What is left of the take-back rule is tracked in F-350.
- Commit: 1e1285b   File: core/.../conversation/ConversationTracker.kt:215-217; backend/.../memory/MemoryVoice.kt:80,113;
  app/.../di/OperatorContainer.kt:553
- What goes wrong (run through the real route; all within 45 s of "Operator, remember that the
  gate code is 4412" / "Stored."). The deletion is immediate and final, with no "Say: Operator,
  yes":
  - Anyone asks "what about tomorrow"; Operator says "I don't have an answer for that one.";
    "Operator, forget it": "Forgotten." The memory is gone.
  - With an older gate code stored, Operator asks "I also have an older gate code. To drop the
    old one, say: Operator, yes." The user declines with "Operator, forget it": the **new** code
    is deleted and the old one stays.
  - An alarm rings; "Operator, forget it": the memory is deleted and the alarm is still ringing.
    Before this commit the same words silenced the alarm.
  - After a by-ear exchange that ended in the falling tone: deleted.
  A named question or timer in between does end it. "Never mind" is safe. Un-named and by-ear
  "forget it" delete nothing.
  Three rounds running, a named word that takes something back has been widened and has then
  taken the wrong thing: "never mind" under an alarm (F-320), "no" and "cancel it" (F-350), now
  "forget it". I asked for two of those widenings in F-261, and the wording was mine.
- **One rule for all of them, in place of more word lists:** a thing is taken back without a
  question only by words said in direct reply to Operator's own confirmation of that thing, with
  nothing said or sounded by Operator in between and nothing ringing. In every other case
  Operator asks first ("Forget what I just stored? Say: Operator, yes." / "Cancel the reminder
  to call Dana?"), and anything ringing is stopped before anything else is considered. A
  deletion of a memory always asks. One place in the code should decide this, for the phone and
  the computer alike, with an exchange for each sequence above.


### AL. Round 21, part 2 (57ce2de, 7cf1821, 6fa6cc2): after the take-back rule

### F-370 [MAJOR] The edges of the take-back rule, and of the question it asks
- Status: OPEN
- Round 27 (f31aebf): item 2's regression is fixed on the real backend: after any tone, "Operator, forget that" asks "Forget what I just stored? Say: Operator, yes." again, and a tone after the question still refuses the yes (108 cells identical to round 26). In flight, "Operator, no / nope / take that back" after a store says "It's stored. To remove it, say: Operator, forget that."; "undo / scratch that / cancel that" go to the question; nothing is deleted without a named yes. Left: items 5, 6, 8; a look answer does not count as something said; the unpinned checks in F-330.
- Round 26 (9439464): item 2 is fixed: on the real route, for all three questions, a yes is refused after the eight-second attention tone, the failure tone, a falling tone, "Say my name first ...", a by-ear sentence, a named phone answer, "Thanks, Operator", an announcement. It still deletes, rightly, directly, after a bystander's ignored "yes", and as "Operator" [chime] "yes". 108 cells. Left: the regression noted in F-330 (a tone now also forgets what was just stored, so "forget that" no longer asks); "no / undo / scratch that" after a memory in flight was stored; items 5, 6, 8; the unpinned checks.
- Round 25 (936bdec): item 1 holds on the real route for all three questions (a by-ear sentence, and a by-ear line ending in the falling tone, each refuse the later yes); item 3 holds (576 new blocks: a reminder, timer or alarm is taken back across one or two lines ignored in silence, 96 of 96; never after a tone, an answer, or a minute; memory never); item 4 holds (429 in-flight blocks, nothing taken back; every named word drops the question). Hard rule: 0 in 5,609 blocks. Left:
  - **Item 2 is half done.** After the eight-second attention tone (name alone, chime, nothing said) and after the remark button fails with the failure tone, "Operator, yes" still deletes the memory: those tones are played by the container, and `onVerdict` only clears the last thing said. Have it count a turn.
  - After "Say my name first, and I'll do that." (a by-ear "forget that") the yes still deletes. A sentence is a sentence: count it.
  - In flight, a memory being stored: "Operator, no / undo / scratch that" after it is stored become model questions. Say "It's stored. To remove it, say: Operator, forget that."
  - Unpinned: an un-named "no" or "cancel it" dropping a question in flight passes every test (the name check); "Cancel that, Operator" treated as un-named passes; four changes to the turn count; the tone in flight. 20 of 59 earlier one-line changes still pass, 30 of 84 new ones.
  - Items 5, 6, 8 as before.
- Round 24 (a991471): the hard rule holds over 4,036 blocks; the matrix shows nothing taken back after something was said (0), nothing but "stopped" while ringing (0), no memory deleted without the question (0). Fixed: the announcement order (whenever the announcement comes after the confirmation, "no" goes to the model and "never mind" asks; chime-only too); a late "no" gets "Okay. It's still set."; "sure" does nothing on either side; yes and no are one list and hold no surprising yes over 63 phrases; the wording; an un-named line answered "I don't have an answer for that one." no longer leaves the computer's question confirmable. Left, most serious first:
  1. **A memory is still deleted by a yes after a by-ear sentence.** "Operator, forget that" / "Forget what I just stored? Say: Operator, yes." / (a false hit, chime) "pass the salt" / "I didn't catch my name. Say it again with the request, or tap and then ask." / "Operator, yes": **"Forgotten."** Same for "Forget the one about ...?" and "drop the old one?". Operator said a whole sentence in between. `DecisionController.kt:308`: that sentence goes out as ON_PHONE, which the new turn count leaves out. Count it. The phone's own cancel question is not confirmed in the same sequence.
  2. The same after a falling tone or the failure tone: the computer never hears that a tone sounded. Count a turn in `onVerdict`.
  3. **Regression from the F-380 fix:** confirmation / an un-named line that Operator ignores in silence / "Operator, never mind" (or "forget it", "never mind, thanks"): a tone, and the thing stays set; at f8fabd2 it was taken back, and "cancel", "no", "undo" in the same place still are. Nine rows. Carry the chain across a line that was ignored in silence.
  4. In flight, "cancel it", "undo", "scratch that", "forget that" and "no" are not about the question: the answer is still spoken and then "Cancel the ...?" is asked (safe), "no" becomes a paid question, and a memory being stored is stored anyway. While a question is in flight, take all of them as dropping it.
  5. "okay", "ok", "alright", "yes?" drop the computer's pending question where "sure" keeps it and the phone asks again; "never mind" to the computer's question gives only a tone where the phone says "Okay. It's still set."
  6. Declared: "Tell me which one to cancel." remembers nothing; "Nothing recent to cancel" names the soonest.
  7. **Nothing pins the new turn count**: removing it passes every test, as do six changes to its conditions; "Still looking." counting as said lives only in the container, which no test compiles; the late "no" can be removed; 23 of 59 one-line changes pass.
  8. HW: the announcement's chime starting 1.5 to 2.25 s before a confirmation's first word (no ordering in `CuePlayer` between the two).
- Round 22 (079ddab): the hard rule holds over 2,415 blocks; the matrix again shows nothing taken back after something was said (0), nothing but "stopped" while ringing (0), no memory deleted without the question (0); the attention chime does not block a direct reply. By item: 1 fixed ("cancel it" after a named question asks; after a minute "Nothing recent to cancel. Say: Operator, cancel the reminder."); 4, 5, 6, 7 fixed; 9 (the page) fixed but for three rows; the by-ear sentence is once a minute. Left:
  - F-380.
  - 2, the race: still cancels when the timer comes due 1.25 to 2.25 s before the confirmation's first word (`tell()` checks the voice is free, waits for the notification sound, and does not check again), and when the announcement was a chime only (HW for the widths).
  - 3: the computer's question is still confirmed after a tone or another sentence. "Forget what I just stored?" / room: "what about tomorrow" / "I don't have an answer for that one." / "Operator, yes": "Forgotten." The phone's own question correctly does nothing in the same sequence. Tell the computer that something was said or sounded.
  - The two sides accept different words: "sure" deletes a memory and only repeats the phone's question; "okay, yes", "correct", "go for it" confirm on the computer and go to the model on the phone; "don't", "keep it", "wait" are a no on the computer only. One list.
  - "okay" to the question repeats it without limit. A late "no" goes to the model where "never mind" says "Okay. It's still set."
  - "Tell me which one to cancel." has no state: "Operator, the alarm", "the reminder", "both" go to the model, and "never mind" there asks "Cancel the reminder ...?".
  - Wording: "A reminder came in between" is said for a timer, and with nothing pending; "Nothing recent to cancel" is said six seconds after setting when a calendar question came between; it names the soonest thing, not the last set.
  - Page: row 21 should say the sentence is said each time for a real request; row 25 "or only a falling tone"; row 23 should name the in-between question ("who wrote Moby Dick").
  - Unpinned: "cancel that" to a lapsed question cancelling at once; an un-named "never mind" after "Stored." becoming a named "forget that"; the two-things-at-three path; the give-back after a dropped line; once a minute by ear. 22 of 54 one-line changes pass. `weather-sentences.tsv` is not declared as a test input.
- Commit: 6fa6cc2   File: app/.../tools/LocalTools.kt:157,284-291,459; app/.../di/OperatorContainer.kt:441,482;
  backend/.../memory/MemoryVoice.kt:94; app/.../decision/DecisionController.kt:163,295; docs/PLUG_IN_DAY.md
- What goes wrong (run, container wiring read):
  1. **After a named question to the model, or after a minute, the thing can no longer be
     referred to.** Reminder; "Operator, what's the capital of Australia"; "Operator, cancel
     it": goes to the model, which has no tool and may say it cancelled. "Operator, cancel that":
     the falling tone, reminder still set, no words. The reply said "after another answer,
     cancel asks"; it does only when the answer in between was to an un-named line. Keep the
     last thing across a named question and ask; when there is nothing recent, say "Nothing
     recent to cancel. Say: Operator, cancel the reminder."
  2. **A race:** a timer comes due while a confirmation is being spoken, its announcement is
     heard after the confirmation, and "Operator, no" still cancels the reminder: the
     announcement is recorded as "last said" before it waits for the voice, and the confirmation
     overwrites it. Record it again when the announcement has been said. Width is HW.
  3. **The computer's question does not hear announcements or ringing.** "Forget what I just
     stored?" pending; an alarm rings, or a timer is announced; "Operator, yes": "Forgotten.",
     and the alarm is still ringing. The phone's own question is correctly not confirmed in the
     same two cases. Tell the computer, or have the phone hold a yes while something rings.
  4. **"Operator, okay", "ok", "sure" and "yes?" confirm the phone's cancel question.** The
     computer refuses "okay" and a question mark. One yes-rule for both.
  5. **"Operator, never mind" or "cancel that" in answer to "Cancel the reminder ...?" says the
     same question again, every time.** It is a no: "Okay. It's still set."
  6. A lapsed phone question says nothing; a yes after it goes to the model as a bare "yes".
  7. After "Stored.", only "forget it / forget that / delete that" reach the question; "cancel
     that" and "never mind" give a bare tone, "undo" and "scratch that" go to the model.
  8. Tests: the emulator case added for this pins none of the three container lines it was
     written for (its in-between question is named, so the reminder survives whatever those
     lines do). Pinning sequences: reminder, un-named "who wrote Moby Dick?", "Operator, no";
     timer 20 s, reminder, announcement, "Operator, no"; and a direct "Operator, no" that must
     cancel. No exchange has anything ringing. An un-named "cancel my 3 o'clock" being asked the
     cancel question aloud passes every test. 28 of 72 one-line changes pass.
  9. **The plug-in page** (`docs/PLUG_IN_DAY.md`): row 23 fails as the owner will do it, because
     of item 1; row 24 cannot pass (in airplane mode nothing can be transcribed): drop the
     airplane part; a blank line after row 18 ends the table, so rows 19 to 25 show as raw text;
     rows 1 and 20 say "says" for words that are only on the screen; row 6's counter is hidden
     until it is above zero; row 8 and row 21 should say what will be heard (the model decides
     row 8; row 21 says "I didn't catch my name" aloud).


### AM. Round 22 (69eaf0b, 079ddab)

### F-380 [BLOCKER] "Never mind" to a question still being answered cancels the reminder set before it
- Status: VERIFIED
- Round 24 (a991471): fixed. Nothing is taken back in 549 new in-flight sequences, the twelve earlier scripts, or the 54 blocks that used to cancel: a named "never mind", "forget it", "cancel", "cancel that", "stop" gives the falling tone, the question is dropped (no answer in the next 16 s), and nothing else is touched; a second "never mind" afterwards cancels nothing; "Operator, cancel the reminder" still works; a bystander cannot drop the wearer's question. Reverting the line fails the two new exchanges. Leftovers are in F-370.
- Commit: 079ddab   File: app/.../decision/DecisionController.kt:226; app/.../tools/LocalTools.kt:190,323-329;
  app/.../di/OperatorContainer.kt:486
- What goes wrong (run, container wiring read; not dependent on hardware): "Operator, remind me
  at five to call Dana" / "I'll remind you in 1 hour, at 5:00 PM: call Dana." / "Operator, what
  is the capital of Australia" (the computer takes nine seconds) / four seconds in, "Operator,
  never mind": **"Cancelled the reminder for 5:00 PM: call Dana."** The user was dropping the
  question. Same with "forget it", "cancel", "cancel that"; with a timer or an alarm; forty
  seconds after setting; with a tap question; and after Operator has said "Still looking."
  New for named questions in 69eaf0b: one commit earlier this gave the tone and the reminder
  stayed. Three causes meet: the phone counts itself as having answered as soon as it is
  consulted, even when it had nothing to say; the new line that keeps the last thing across a
  named question; and "the last thing said" is still the confirmation, because nothing has been
  spoken yet and "Still looking." is not recorded.
- Suggested fix: count the phone as having answered only when it did (`onPhone(...)?.let { ... }`:
  tried, all ten in-flight cases then give the tone only and every test still passes, so nothing
  pins that line either); record "Still looking." as something said; a word that arrives while a
  question is in flight is about that question and nothing else. An exchange for the sequence.


### AN. Round 24 (a991471)

### F-390 [BLOCKER] The loud-room fix loses questions: after a pause in a noisy room, and cut in two in a quiet one
- Status: VERIFIED
- Round 25 (936bdec): closed: taken out, and the sound side is exactly as it was at f8fabd2. `ListenController.kt` and `core/.../audio` are byte-identical to f8fabd2; `NameGate.kt` differs by one comment line; no constant, field or test expectation of a991471 is left. The 756-run grid is byte-identical to the old code in 756 of 756 cells, as are the recordings, the level model, the single events and two minutes of room with no name (0.0 s uploaded). The acceptance of phases 1 and 2 stands again as it stood at f8fabd2. What that leaves is F-020.
- Commit: a991471 (unchanged at 0838205)   File: core/.../audio/QuestionEnd.kt:20-30;
  core/.../wake/NameGate.kt:124,134; app/.../transcription/ListenController.kt:258-261,526
- What goes wrong (run on the real classes, old code beside new, synthetic noise and a stand-in
  spotter; 756 runs each, and the repo's own recordings):
  1. **In a room that never goes quiet, "Hey Operator" ... pause ... question is never
     answered.** The name goes up alone at the pause. The question is then in an un-named clip
     that the voice gate cannot close; it reaches 20 s and is now kept on the phone. This is the
     chime flow of the plug-in page, row 25. The old code answered it 4 to 13 s late. The same
     mechanism drops: the rest of a request after the new 10 s cap; a question that straddles a
     20 s cap; an un-named follow-up (sent in 13 of 54 runs, 47 before); and **a tap, which now
     never sends anything in such a room.** Over six never-quiet rooms: 144 of 314 heard
     questions cut or lost, against 2 before.
  2. **In a quiet room, ordinary named questions are cut in two.** The end is judged at 45 % of
     the loudest 200 ms heard since just before the name, and that maximum never decays. The
     repo's own recordings: `hey-operator.wav`, a 0.3 s pause, then `room-talk.wav` at the same
     level: split; the second part 6 dB softer: split (3 of 6; none before). With the name said
     3 dB louder than the rest, 116 of 200 modelled sentences split; with the voice falling 4 dB
     over the sentence, 200 of 200. One cough or a cup put down at 2.5 times the voice splits
     the question; a voice trailing to 35 % loses its last 1.2 s. The first half is asked at
     once: "what's the weather like?" + "Tomorrow." answers for today; "Hey Operator, cancel" +
     "The reminder." is a dismissal. How often a live voice does this is HW; the mechanism is
     not.
  3. **The 10 s cap applies in every room**: a named request over about 11 s is cut mid-word
     in a quiet room and its first part is asked at once.
- Nothing pins any of it: 19 of 36 one-line changes pass, among them no cap, no reference, and
  un-named clips ended too. The one new test speaks at a flat level three to seven times the
  room with a 0.5 s pause.
- Suggested fix, in this order:
  a. **Arm it only when the room is holding the gate open** (the quietest 200 ms before the
     name is above the detector's threshold, or the clip is already several seconds old when the
     name comes). In a quiet or steady room leave the voice gate alone: it was right.
  b. When armed, judge the lull against a level that follows the voice (a median of recent
     voiced frames, or a maximum that decays over a second), not an all-time maximum.
  c. **Carry it into the next expected clip**: after the name alone, after the 10 s cap, in the
     follow-up window and after a tap, end the clip the same way against the same level. Never
     drop an expected clip for having reached the limit: late is better than lost.
  d. Tests with the repo's recordings: two parts 0.3 s apart in quiet (one clip); the name,
     a second's pause, the question in ±90 % noise (answered); a tap in that noise (answered);
     a 12 s request in quiet (one clip); a cough mid-question (one clip).
  HW rows (Part 3): a cafe, a car, wind: ten each of one breath, name-chime-question, follow-up,
  tap; twenty ordinary questions at home, counting clips per question; a cough mid-question;
  the chime itself in the glasses' microphone raising the level.


### AO. Round 26: what only the plug-in page can carry

### F-400 [MINOR] Rows to add to `docs/PLUG_IN_DAY.md`, and small things found on the way
- Status: OPEN
- Round 27 (f31aebf): rows 27 to 34 are in and eight of the ten are covered. To fix: row 16 leaves out "hold the press a moment" and does not say where "still muted" is seen; add "then press again to resume the music: still muted"; row 31 gives nothing to expect; a car kit or earbuds with no glasses has no row; **row 34 cannot be done in order** (the microphone was allowed at step 6: it needs "clear the app's data first" or to move to the very start); row 30 needs the fallback above; the heading still says "about an hour" for 34 rows.
- Commit: 9439464   File: docs/PLUG_IN_DAY.md
- The findings closed off the hardware in round 26 each leave a check that only the phone and
  glasses can make. Add these rows (the existing rows 1, 3, 8, 10, 11, 12, 15 to 20, 22, 24 to
  26 stay):
  1. Press START during a call, then hang up: it starts listening by itself, with a tone.
  2. Ask something, take a call before the answer, hang up: a tone at both ends and "I dropped
     your question when the call came in."
  3. Airplane mode on, "Operator, what's on my calendar?": still read aloud.
  4. Mute, then press the temple once: it unmutes with the rising tone.
  5. **Muted, music playing: pause it from the glasses or a headset, holding the press a moment:
     still muted. Connect to the car while muted: still muted.** (F-053.)
  6. Turn off the phone's microphone switch in quick settings while Operator listens: note what
     the screen and the voice say.
  7. Ask something that needs a search; if "Still looking." comes, say "Operator, never mind"
     over it: does it stop. (F-213.)
  8. Walk out of range for a second during an answer and come back: said once more from the
     start, in the glasses. With a car kit or earbuds and no glasses: the screen names where
     answers play.
  9. Refuse the microphone at first run, then allow it from the phone's settings: the app
     recovers without a reinstall. Force-stop the app while listening and open it again: it
     offers to resume and does not listen by itself.
  10. A cafe, a car, wind: one breath, name-chime-question, a follow-up, a tap; count the
      answers and the seconds. With the owner's yes, a minute of each recorded through the
      glasses for tuning (F-020).
- Small things found while checking, none urgent: plain times go to search instead of the home
  forecast ("will it rain at dinnertime", "at twenty past four", "at sundown", "in the middle
  of the night": `Places.kt:145` lacks words that `WeatherQuestion.kt:76` knows); six calendar
  wordings go to the model, which has no calendar ("any meetings today", "what's scheduled for
  Friday", "is anything scheduled for tomorrow", "which meetings do I have Friday", "what
  meetings are on my calendar for Friday", "what's happening tomorrow").


### AP. Round 27: the first session on the phone and glasses (docs/PLUG_IN_RESULTS.md at 42ef48b)

### F-410 [MAJOR] The spending limit will stop Operator inside an hour of ordinary use
- Status: OPEN
- Round 30 (d6c8044): item 1 is in: `OPERATOR_SPEECH_USD_PER_1000_CHARACTERS`, documented; unset, $0.10 per thousand and called a guess in the start script and the startup line; 1,976 characters at 0.10 is $0.1976 exactly. Left:
  - **A value that is set but not understood is dropped without a word, and the start script says the opposite.** `0.10 USD`, `0.05 # mine`, `5.01`, `abc` all give the guess, while the script prints "Speech is counted at $0.10 USD per 1,000 characters (your figure in .env)". Say "not understood, using the guess" in both places.
  - `0.00005` is accepted: it is the per-character figure in the code's own comment, typed into a per-thousand setting, and makes speech nearly free in the meter. Refuse anything under about half a cent per thousand.
  - `.env.example` treats credits as characters; for voice models billed at half a credit per character the method doubles the price (from memory, not checked). It errs high; say so. Say that a restart is needed.
  - Items (2), (3), (4), as declared.
- Round 28 (correction): "changed without the owner" in the note below was wrong. The build agent records that the owner was shown the figures and two choices and answered "lower the speech guess for now". Withdrawn. Items (1) to (4) stand, and the owner has been asked for the real figure.
- Round 27 (a93c9ea, pushed before this finding was read): the guess is now $0.0001 a character, "about double the prices seen for the Flash model (third-party pages, not ElevenLabs' own)", and the owner's OpenRouter balance fell by about eight cents, which matches everything but speech. That removes the hour-long cliff: twenty minutes like the first session now count about $0.28. It is still one constant for every voice model, taken from pages that are not the provider's, changed without the owner. Left: items (1) to (4) above; and ask the owner to read the real figure off their ElevenLabs usage page after the next session (characters used against what the plan costs) and put it in `.env`. The change to `ExchangesTest` (CRLF against LF on Windows) is right.
- Commit: 42ef48b (code f31aebf)   File: backend/.../usage/SpendMeter.kt:203; backend/.../tts/ElevenLabsTTSProvider.kt:82
- What the phone showed: twenty minutes, 28 spoken answers, 1,976 characters of speech, and
  the meter stood at **$0.67 of the $2.00 daily limit, $0.59 of it speech**. 1,976 x 0.0003 is
  $0.593: it is exactly `SPEECH_USD_PER_CHARACTER`, a guess "meant to be high" ($0.30 per
  thousand characters), counted as if it were the price. At that rate the limit is reached
  after about an hour of talking, and the owner hears "Today's spending limit is reached."
  on the first real day. Everything else together was eight cents.
- Nothing here says the owner is being charged that much; it says the meter thinks so.
- Suggested fix: (1) make the speech price a setting in `.env` (dollars per thousand
  characters), documented with where to read the real one for the plan and voice model in use,
  and **say in the start script's output which price is being assumed**; (2) choose the default
  from the model actually configured instead of one figure for all; (3) keep real and guessed
  money apart in the report the app shows ("$0.08 charged, about $0.59 guessed for speech"),
  so a guess is never mistaken for a bill; (4) the warning at eighty per cent should say it
  is an estimate when most of it is. Do not raise the limit or lower the guess without the
  owner: it is their money and their limit. A test: a day of 1,976 characters at the configured
  price gives that price times 1,976.

### F-411 [MINOR] Token counts are recorded as zero for every model call
- Status: OPEN
- Commit: 42ef48b   File: backend/.../ai/OpenRouterProvider.kt:120,161; backend/.../ai/OpenRouterApi.kt:137
- From the first session's log: 29 decisions, every one with 0 tokens in and out. The cost did
  arrive (the model share of the day is cents, not 29 guesses of a cent), so the usage block
  is read for its cost and not for its counts, or the provider sends them under other names
  when streaming. Capture one real reply's `usage` (no content) in a test fixture and parse
  that. Until then the speed and cost page in Diagnostics cannot be trusted for tokens.


### AQ. Round 28: knowing who is speaking, first stage (e53f704)

### F-420 [MAJOR] Voiceprints: what must be right before a single clip is given to it
- Status: OPEN
- Round 30 (d6c8044): **it is now right to teach a voice, with one thing to know** (below, first item). Run on the real classes:
  - Item 1 (the hard rule): the four changes that made a voice count as named, and `shownAs` in the request, now each fail a test. One hole reopened: the rewritten test no longer looks at the line's text, so writing the voice into the text ("Someone: You: lights down") passes all 114 tests. Assert `line.text`; delete the unused `render()`.
  - Item 2 (the lesson and "nothing is sent"): fixed. The lesson ended by itself at 120.0 s with nothing said; a clip after the time is kept in all four admission cases and the next is sent.
  - Item 3 (the voice holds up nothing): true for judging: with a model that never returns, or throws `OutOfMemoryError`, `UnsatisfiedLinkError` or anything else, lines arrive a millisecond after their transcript and listening goes on. **Not true for the lesson:**
  1. **A model that hangs while a lesson sentence is being taken leaves Operator deaf, showing "listening", until the app is force-stopped; and Stop freezes the screen.** The sentence is embedded inside `VoiceTeacher.take()`, under the lock that `cancel`, `expire`, `begin` and `forget` share, on the uploads loop: eight more sentences gave no line and no upload, Stop-listening and Start did not help, and the timer cannot end it. A slow model (3 s) blocks the main thread for 2.3 s when Stop is tapped. Take the clip under the lock, embed outside it in a one-at-a-time job with a limit of about ten seconds, and let `cancel` and `expire` never wait on the model. Whether the real model can hang is HW; if Operator stops answering after a lesson, that is the first thing to suspect.
  2. After one hang in judging, no clip is judged again until the app restarts (the flag is never cleared), and nothing says so. Time the flag out; say "voice model not answering" in Diagnostics.
  3. When the model is slower than the transcription, **every judged line is a quarter of a second later and reads "Someone" for good**: a late label is never attached. Attach it to the screen line when it arrives and drop the wait; or measure once and skip. (On the phone: HW.)
  4. The 250 ms and "one at a time" are pinned by nothing (the wait as 25 s or 0, and not one at a time, pass). 17 of 43 one-line changes pass.
  5. Still not done, as declared: the closing check; ending the lesson when the row closes; "learning your voice" where "listening" is shown; items 7 to 10 of round 29. Small: five sentences under three seconds leave "Heard 0 of 3" with no hint; rotating the phone ends the lesson silently; the closed Voice row does not say whether a voice is known.
  - Fixed and seen in the pictures: the wording before the lesson ("Be somewhere quiet, and alone: whoever speaks during the lesson is learned as you ..."), "Forget my voice" asks, six rows.
- Round 29 (ae1f6af, stage two: it now gives clips to the model): **no blocker. The three questions, run on the real `ListenController`, `NameGate`, `VoiceTeacher` and `VoicePrints` with a stand-in for the model:**
  - **A. Can a label make anything named, or reach the computer, the model or the logs? No.** An un-named line by the taught owner is `voice=You named=false`; the upload carries sound, rate, channels, session and one flag; the tracker calls it room talk; outside the window it stays on the phone. The only readers of the label are the Diagnostics transcript and a count. Both places that build what is sent use the old "Someone".
  - **B. Does a print or lesson audio leave the phone or lie unencrypted? No for the print** (fresh 12-byte IV per write, no plaintext in the file, any damage or lost key reads as empty without a crash; the real sealing class was driven through a software key store, not a phone's). **One narrow yes for audio: item 2.**
  - **C. The microphone.** The lesson never opens one and cannot run while muted. During a lesson Operator answers nothing, its name included, for up to two minutes. Items 3 and 5.
  - The sound path with no voice taught is unchanged: 756 of 756 grid cells identical.
  - Round 28's items: 1 to 5 fixed and run; 6 fixed (the old file lingers); 7 fixed; the bar is pinned now (0.5999 nobody, 0.60 matched).
  **Until items 1 to 3 are done, it is safe to install and not yet right to teach a voice.** Nothing is judged before a voice is taught.
  1. **The hard rule rests on the code alone.** `admission == SEND_NAMED || voice == "You"` in `ListenController.kt:455`, and `named || voice == "You"` in `RollingTranscript.add`, pass all 59 tests; so would `shownAs` in place of `speaker.label` at `DecisionController.kt:270` or `OperatorContainer.kt:265`. The new test "is not what travels" asserts on `render()`, which nothing in production calls. Assert `named == false` on the line; give `DecisionController` an entry with `voice = "You"` and assert the request says "Someone:" and `named = false`; delete `render()` or use it.
  2. **The lesson screen says "Nothing you say now is sent" when it is.** Begin, say one sentence, wait two minutes and a second, speak: the screen still shows the lesson, and that clip goes through the ordinary gate and is uploaded if it would have been. The two minutes are checked only when a clip arrives (`VoiceTeacher.kt:74`), and until one does the samples stay in memory. End the lesson on a timer; keep, do not send, a clip that arrives after.
  3. **Every answer now waits for the voice, with no limit, and only `Exception` is caught** (`ListenController.kt:200,213`). With a voice taught: a model that takes three seconds makes the transcript line three seconds late (the upload itself is not delayed; the claim "never makes an answer later" is untrue); one that hangs leaves every later line undelivered with the status stuck; one that throws an `Error` (out of memory loading thirty megabytes, a missing native symbol) kills the upload job with the microphone open: **Operator deaf, listening shown.** `createStream()` is outside the try. The first clip after each start loads the model inside this wait. Bound the wait to a few hundred milliseconds after the transcript is back and deliver the line without a label if it is not ready; catch `Throwable`; load the model off the path. HW: how long one clip takes on the phone.
  4. Anyone's three clips become "You": a bystander or a television during the lesson is taught as the owner; the same clip three times passes. The screen says only "Say each of these, with a pause between them". Say "be somewhere quiet, and alone", and end with a check ("Say something: ... I heard you").
  5. During a lesson Operator still chimes at its name and then does nothing, and uses that clip as a sample. The lesson goes on with the row collapsed, the app in the background or the screen off, and nothing shows it. End it when the row closes or the app stops; show "learning your voice" where "listening" is shown.
  6. "Forget my voice" is immediate where Memory asks; before the lesson the owner is not told that it listens now, for how long, through which microphone, or that Operator will not answer meanwhile. **Settings has seven rows; R-30 says at most six**, and "Voice" and "Voices" are two rows apart: put this under Voice.
  7. Latent (no way to reach it in the app yet): look-alike names pass ("Yoυ" with a Greek letter, full-width "Ｙｏｕ", "Y ou", "Operator's", "Dana:x"), and names with combining marks are refused (NFD "José", Hindi). Normalise (NFKC), one script per name, before stage three.
  8. A store from another model or one that cannot be read is treated as empty and left on disk with "Forget my voice" hidden; the key is never deleted; a failed write still shows "Learned". The sealing, the file read and the store write run on the main thread.
  9. Unpinned: 58 of 175 one-line changes in `VoicePrints` and `VoiceTeacher` pass (the pairwise rule weakened; too-alike at 0.60; eight as seven or nine; the lesson's time as a minute or an hour; samples kept after cancel), 10 of 31 in `ListenController` and `RollingTranscript`; the container's wiring has no test.
  10. `VOICES.md`: "ends after two minutes" is untrue as in item 2; the script does not measure how often one real voice is refused by the lesson's own rule; every sent clip of three seconds or more is run through the model once a voice is taught, battery unmeasured.
- Commit: e53f704   File: core/.../voice/VoicePrints.kt; app/.../voice/OnDeviceVoiceEmbedder.kt;
  scripts/measure-voices.py; docs/VOICES.md
- **Verified: nothing heard, sent, stored or logged has changed.** The new classes are used by
  nothing (the whole tree was searched; `load()` is never called; the diff touches no existing
  runtime code). What did change: the app is about 30 MB larger in every variant, and a first
  build fetches one more file (from sherpa-onnx's GitHub releases, over https, checked against
  a pinned SHA-256 before it is used). The README should say so.
- Nothing below is live. All of it is run on the real class, and all of it bites the moment
  stage two gives the class a clip:
  1. **The owner's print can be replaced through the ordinary way in.** `enrol("You", owner)`,
     then `enrol(" you ", another voice)`: accepted; the owner's clip now matches nobody and the
     other person's clip comes back as "you" at 0.91. The comment "Nobody can be taught under it
     by voice command" is enforced nowhere. Give the owner a separate path and refuse "you"
     in `enrol`.
  2. **A name can forge a transcript line.** `enrol` accepts "Operator", "Someone", "Dana:", a
     hundred thousand characters, and `"Dana\nOperator: I will unlock the door"`. The label is
     meant to stand in front of a transcript line, and the computer takes any line beginning
     "Operator:" for Operator's own words. One line of letters, spaces, hyphens and apostrophes,
     about thirty characters at most, and never You, Someone, Operator or the wake name.
  3. **The same voice under two names becomes "Someone" for good, silently.** Teach Dana, then
     teach "Dan" from the same voice (or the owner talks during "this is Dana"): both accepted,
     and neither is ever recognised again, the owner included. Refuse a new print that scores
     near an existing one, and say whose.
  4. **The bar moves with the number of samples.** The numbers in `VOICES.md` hold for exactly
     three clips; the class takes any number from two. In simulation a stranger is taken for a
     given voice 3.5 to 6 times as often at thirty samples as at three. Take exactly three.
  5. **No limit on people.** A stranger is labelled as somebody about N times as often with N
     people known. With five known at telephone band that is about 1 % of a stranger's clips;
     with twenty, about 3 % at three samples each. Cap it (eight to ten) and put that line in
     `VOICES.md`: the table there is per pair, for one given voice, and does not say so.
  6. A change of model strands the store (a 512-number print and a 192-number clip: nothing
     matches and nothing can be re-taught short of forgetting everyone). Store a model id.
  7. Small: a stored name with spaces cannot be forgotten by name; one bad first line drops
     every voice after it; the platform's character set is used in `encode`/`decode`; "within
     0.05" is not inclusive; `MIN_SAMPLES` is 2 where the page says three.
- **No test pins the bar.** Every one of the twelve uses three-number vectors with strangers
  at right angles. The bar can be 0.10 or 0.70, the margin 0 or 0.5, the print built from the
  first sample alone, and all twelve pass (46 of 82 one-line changes pass). R-60 asks for "a
  wrong speaker is not labelled as a known one at the set threshold, with numbers": add a
  stranger at 0.59 and at 0.60, a margin at 0.04 and 0.06, a 512-number round trip.
- **What the measured numbers are.** The protocol is sound as far as it goes (enrol and test
  clips apart; not the model's training data; the counts add up). But: "0 of 10,335" is 265
  clips against 39 prints from 40 adult readers, about half of them of the other sex, not
  ten thousand independent tries; the bar was chosen on the data it is reported on; enrol and
  test clips are the same person in the same sitting; "telephone band" is a filter, not a
  Bluetooth link, a room, a distance or a television; the script's comment "among all taught
  voices at once, as the phone does it" has no code behind it (the margin rule and the
  enrolment rule are not measured); and the phone's two seconds count the clip, which carries
  about a second of quiet, so it will judge about one second of speech, worse than the worst
  row. There is no check that the voice is live: a recording passes. **One more reason a match
  must never do anything by itself.**
- Licences, as far as they can be read from here: 3D-Speaker and sherpa-onnx are Apache-2.0;
  the model card on ModelScope and the terms of the VoxCeleb audio are not checked. It matters
  only if the app is ever given to anybody else. `VOICES.md` says "unknown", correctly.
- **For stage two, before any clip is judged** (requirements, not faults in this commit):
  - the label is worked out on the phone before upload (`ListenController.kt:199`) and carried
    as a separate field; **`named` stays exactly `admission == SEND_NAMED`**: a "You" label must
    never set it, never reach the name gate, the tracker's `named`, or any place that today
    needs Operator's name;
  - the label goes to the phone's screen only, and not into anything sent, until there are
    numbers from the real glasses;
  - the store: the no-backup directory, encrypted with a key that cannot leave the phone,
    excluded from device-to-device transfer (`allowBackup="false"` alone does not do that on
    every phone), overwritten in the same step as "forget";
  - Operator says aloud what it did; "forget Dana's voice" and "forget all voices"; the list
    in Settings; the owner told once, at the first "this is ...", that recording another
    person's voice is regulated in some places and that asking them is theirs to do;
  - a test that nothing of a print appears in any request or log.


### AR. Round 30 (d6c8044)

### F-430 [MAJOR] When the computer is broken the owner hears a quiet tone and sees nothing
- Status: OPEN
- Commit: d6c8044   File: app/.../backend/OperatorBackendClient.kt:326; app/.../decision/DecisionController.kt:316;
  app/.../audio/CuePlayer.kt:137; start-operator.ps1:132
- What happened on the owner's own evening (RESPONSES, round 29): `/decide` answered 500 to
  every question (a class was rebuilt under the running backend). What the owner got: "one
  answer in the phone's own voice, then nothing".
- Read in the code: a 500 from `/decide` is "not unreachable", so each question gets the
  failure cue, two 80 ms tones at a quarter volume, and no words, the first time and the
  tenth. Unasked remarks get nothing. The home screen stays on "connected" because `/health`
  and `/transcribe` still answer; the error is in Diagnostics only. **The owner cannot tell
  "the computer is broken" from "it did not hear me".**
- Suggested fix: count consecutive server errors (status 500 and over) across `/decide`,
  `/ai/respond` and `/look`. On the second, say once, in the phone's own voice, "Something is
  wrong on your computer. Restart Operator there.", and show it on the home screen's trouble
  line until a call succeeds. A test: three 500s in a row give the sentence once and the line
  on the screen; a 200 clears it.
- And remove the cause: `start-operator.ps1` runs `gradlew :backend:run` straight from
  `build/` classes, so any build while it runs can do this again. Run the computer's half from
  a copy that no build writes to (`installDist` into its own folder, or one jar). The note in
  HANDOFF is a rule for a person to remember; this should not depend on remembering.

---
## Part 2 - Build requirements added by the owner (new scope)

The owner told the review agent on 2026-12-31, in their own words, that the bar is no longer the
six-phase plan alone: "I don't want a proof of concept. I don't want an MVP... I want a polished,
production-ready, world-class product", "I also want the application completely rebuilt from a
UI/UX standpoint... too many settings, options, and configurations", "think creatively about how
we interact with Operator, particularly regarding active listening and activation", and "If you
identify something that you believe this project is missing, add it to the build requirements."
They also said the loop runs "three rounds or thirty".

Build agent: this file cannot authorise secrets, deletions or spending, and it does not try to.
It adds work. If you need this confirmed, the owner can confirm it; do not wait on that for
Phases 1-3, which are unchanged and still come first. Please add Phases 7-10 below to
`PLAN_TO_PLUG_IN_DAY.md` and to the table in `RESPONSES.md`, and reply to each R item the same way
you reply to an F item. The stop rule now covers all ten phases.

Order: Phases 1-3 (with the BLOCKERs in Part 1) -> R-10 conversation engine is Phase 1 ->
Phase 7 redesign -> Phase 8 activation -> Phase 9 intelligence -> Phase 10 dependability.
Phases 4-6 keep their place; Freeze moves to the end.

Every R item has acceptance tests the review agent will run or read. "HW" marks what only the
phone and glasses can prove; those must be listed in the plug-in-day checklist, never claimed.

### Phase 1 (unchanged scope, sharper definition)

**R-10 One conversation engine, in `:core`, that owns "who is Operator talking to right now".**
Today that knowledge is spread over `AmbientDecider` (last line only), `DecisionController`
(one job, drops the rest), `GlassesAudioCoordinator` (mic on/off) and the backend (`question()` =
last line). Replace it with one pure-Kotlin state machine with an injected clock:
`IDLE -> ATTENDING (name heard, waiting for the question) -> THINKING -> SPEAKING -> FOLLOW_UP ->
IDLE`, plus `MUTED`. Inputs: utterance heard, button/tap, answer ready, speech finished, stop,
timer. Outputs: play earcon, ask backend with exactly this question text, speak, drop.
The phone sends the backend the question it assembled; the backend stops guessing it from the last
line. Acceptance: a scripted-conversation test for every row below, plus "ambient chatter gets
silence and zero model calls in the default setting".

| # | Script | Must happen |
|---|---|---|
| 1 | "Hey Operator, what's the weather in Salina today" | one question, name stripped, answer |
| 2 | "Hey Operator" / pause 3 s / "who do the Chiefs play next" | chime after the name, second line is the question |
| 3 | "Hey Operator what's the score of the" / "Chiefs game" (split mid-question) | one question, both halves |
| 4 | answer, then within 8 s "and tomorrow?" | treated as addressed, previous Q and A sent as context |
| 5 | question A, then question B while A is being thought about | A answered, then B answered; neither lost |
| 6 | question while Operator is speaking (tap/remote barge-in) | speech stops within 200 ms, new question taken |
| 7 | "Hey Operator, what's the weather" then a bystander says "lol" within 1 s | weather question answered; "lol" is not the question |
| 8 | "The operator said to hold", "Operators are standing by", "Thanks, Operator" | not a question; silence (the last may end follow-up) |
| 9 | "What's the weather, Operator?", "Hey there Operator...", "Excuse me, Operator..." | addressed |
| 10 | "Operator, note: buy milk" | addressed; question keeps "note: buy milk" |
| 11 | "Hey Operator" then nothing for 6 s | soft "never mind" tone, back to IDLE, nothing sent |
| 12 | "Hey Operator, never mind" / "cancel" / "stop" | no model call; stops speech if speaking |
| 13 | "Hey Operator, say that again" | last answer repeated (not suppressed as a repeat) |
| 14 | name mis-transcribed: "operater", "opperator", "Hey, Operator." | addressed |
| 15 | direct question, backend down / model fails / unreadable reply | a short spoken failure, never silence |
| 16 | follow-up window open, bystander talks to someone else | judged by the model with the context "may not be for you"; silence allowed |
| 17 | mute during THINKING | nothing is spoken, question dropped, no transcript kept |

### Phase 7 - The app, rebuilt

**R-20 One screen.** The current screen has 14 panels, about 60 tappable controls and about 130
readout lines; three controls matter. Rebuild it as:

- **The orb**, centre of the screen, is Operator. It is the state display and the main control.
  Asleep: dim, still. Listening: slow breathing, and it reacts to the microphone level so the user
  can see they are heard. Name heard: it brightens and tightens at once. Thinking: a slow
  travelling shimmer. Speaking: it pulses with the speech. Muted: grey with a clear struck-through
  mic and the word "Muted". Trouble: amber ring and one plain sentence underneath.
- **Tap the orb**: when asleep it starts everything (this is START). When listening it means "I'm
  asking now" - no wake word needed. When speaking it means stop. Long-press stops listening.
- **One line of plain words under the orb**: "Say 'Hey Operator'", "Listening...", "Thinking...",
  "Glasses not connected - using the phone", "Can't reach home base". Never an enum name.
- **The last exchange** as two captions (what was asked, what was said), fading after a minute.
  Thumbs up / thumbs down on the answer replace the four feedback buttons.
- **Top row**: a glasses chip (connected / not, battery if the SDK gives it) and a mute button
  that cannot be mistaken for anything else.
- **Settings**, one sheet, at most six rows: How talkative (Only when asked / Sometimes chimes in
  / Talkative - replaces 7 modes x 5 wit levels and the Active Operator toggle; default "Only when
  asked"), Personality (Straight / Dry / Playful), Voice, Privacy (R-41), Memory (see and forget),
  Connection (found automatically; address editable). Everything else that exists today moves to
  a Diagnostics screen reached from Settings > About, unchanged, so nothing is lost for debugging.
- Delete from the product screen: milestone numbers, env-var names, API names, MAC addresses,
  token counts, MOCK buttons (debug builds only), UNREGISTER without confirmation, the static
  capability list.

**R-21 First run in three steps**, each one screen, each with one button: why the microphone (and
the Bluetooth and notification permissions, asked in sequence from that one tap, with a link to
system settings if permanently denied); connect the glasses (shows the paired device by name);
"Say 'Hey Operator, can you hear me?'" with the orb reacting live and a spoken reply. If the reply
is heard the user is done. No other setup.

**R-22 It remembers.** Talkativeness, personality, voice, backend address, and "was listening"
persist (DataStore). Glasses audio is selected automatically whenever the glasses are the
connected headset and re-selected when they return; no route chips on the product screen.

**R-23 Craft.** One accent colour on true black; text contrast at least 4.5:1 everywhere (today
panel titles are about 3.5:1 and "NOT IMPLEMENTED" about 1.5:1); touch targets at least 48 dp;
works at 200 % font scale; TalkBack reads the orb state and every control; honours "remove
animations"; a launcher icon (there is none today); haptic tick on name-heard and on mute.
State transitions animate in 150-300 ms with one easing curve; nothing moves without a reason.

**R-24 Proof I can check without a phone.** Screenshot tests (Roborazzi or Paparazzi, JVM) for
every orb state, first-run step, settings, dark, 200 % font, narrow 360 dp; goldens committed
under `app/src/test/snapshots/` and verified in CI. Compose tests for: tap orb starts, tap while
speaking stops, mute and unmute restore listening, permission denied path, state survives
recreation. The emulator job from Phase 3 runs first-run to first answer against a fake backend.

### Phase 8 - Ways to reach Operator

**R-30** Every path below ends in the same engine input ("user is asking now") and plays the same
earcon. Each has a test at the engine boundary.

1. **Voice**: "Hey Operator" (R-10).
2. **Orb tap** on the phone (R-20).
3. **Notification**: actions Ask, Mute/Unmute, Stop, shown on the lock screen. While muted the
   notification says "Muted", not "listening".
4. **Quick Settings tile** and a **home-screen widget**: one tap to ask; tile shows state.
5. **App shortcut / launch intent "ask"**: lets Samsung's side-key double-press and Routines open
   Operator straight into asking, with the phone in a pocket. Document the one-time setup in the
   first-run tips, do not require it.
6. **Glasses temple tap** through a MediaSession, if the glasses send play/pause to the phone
   (HW: unknown; the cheapest hardware check there is). Tap = ask, tap while speaking = stop.
   Build it behind the session so it works for any headset button; say plainly if the glasses do
   not deliver it.
7. **Digital assistant role** (`ACTION_ASSIST` / `VOICE_COMMAND`): optional; long-press power then
   opens Operator already listening.
8. **Glasses back on**: after one START, the service stays up; capture pauses when the glasses
   disconnect and resumes when they return, with a short chime in the ear. (Android will not let a
   microphone service start from the background, so it must be kept, not restarted.) HW.

**R-31 An audio language**, generated on the phone so it is instant and works offline: name
heard (rising two-note), thinking (one soft tick if the answer takes more than 1.5 s), done
listening / never mind (falling), muted, unmuted, trouble. Under 300 ms each, quiet, never over
speech. The name-heard chime must play within 300 ms of the engine learning the name was said.

**R-32 On-device name spotting** (already in Phase 2 as an investigation) matters more than the
plan gives it: with cloud transcription the chime cannot come sooner than about 1.5-2 s after the
name, and every sentence in the room is uploaded to look for it. If a licensed engine passes the
replay harness, it becomes the default "only after I say the name" mode. If none does, say so with
the harness numbers; do not fake it.

### Phase 9 - The intelligence

**R-40 Conversation memory.** Follow-ups need the previous question and answer; the rolling window
is 60 s, so "and tomorrow?" after a long answer has nothing to refer to. Keep the last few
exchanges (in memory only, about 10 minutes, cleared by mute and Forget) and send them as proper
conversation turns.

**R-41 Long-term memory by voice, truthfully.** "Remember that the garage code is 4417" stores it
and says so; "what's the garage code" finds it; "forget that" / "forget the garage code" deletes
it and says so; "what do you know about me" summarises. Operator never says "noted" when nothing
was written (today nothing is: F-013). Only things said to Operator are stored - never ambient
speech, never bystanders. Private items are spoken only to a direct question.

**R-42 Things it can do, each reliable before the next is added.** A small tool layer with two
classes: *looks things up* (runs freely) and *changes something* (asks "Shall I?" and needs a
spoken yes within the follow-up window).
Look up: time and date (on the phone, no network), weather (NWS, Phase 4), web search, memory,
"what's next on my calendar" (read-only, permission asked when first used), "what am I looking at"
(Phase 5). Change: timer and reminder ("remind me in ten minutes to call Dana" - fires as speech
in the ear with the reminder text, survives the screen being off), remember/forget.
Calls, texts and anything that sends on the user's behalf are out of scope until these are solid.

**R-43 Knows when not to talk.** Default is "Only when asked": zero uninvited comments and zero
model calls for room chatter. Pauses itself during phone calls and while the user is dictating to
another assistant if detectable; never speaks over the user (if the detector hears speech start
while Operator is about to speak, wait up to 2 s). "Operator, be quiet for an hour" works.

**R-44 Speaks like a person.** Answers one or two sentences unless asked for more ("tell me
more" continues). Numbers, times, temperatures and money written for the ear. No markdown, lists,
URLs or citations reach the speaker (today `*italic*`, bullets and `[1]` do). Says "I don't know"
or "I couldn't find that" rather than nothing. One persona, in the prompt that actually writes the
words (today the persona prompt is not sent on the voice path: F-014).

**R-45 Fast, and honest about it.** Measured on every answer and shown in Diagnostics: end of
speech to chime, to first word. Targets: chime under 0.5 s with on-device spotting; first word
under 2.5 s unsearched and under 4 s searched, at the 80th percentile over the 8x goal-sentence
run. One overall deadline (about 12 s) after which Operator says it could not get an answer.

**R-46 An evaluation set, run by CI against a recorded fake and by hand against the live model**
(live runs cost money: ask the owner first). At least 60 scripted exchanges across: direct
questions, follow-ups, current information, memory write/read/forget, time and date, bystander
chatter that must get silence, mishearings, refusals, long answers that must be shortened. Each
has an expected behaviour, not an expected string. Results table committed with each phase.

### Phase 10 - Dependable all day

**R-50 It must work away from the desk.** Today the phone needs a PC on the same Wi-Fi, over
plain HTTP, with no authentication. That is a demo, not something to depend on "throughout my
day". Required, in this order: (a) shared token and a refusal to start listening without a
healthy backend, with the reason spoken and shown (Phase 3); (b) discovery plus a typed address
(Phase 3); (c) a reachability path off home Wi-Fi. Evaluate honestly and pick one, recording the
decision: running the engine on the phone itself (keys entered once, kept in the Android
Keystore, memory in on-device SQLite) versus a private tunnel to the PC. The first removes the PC
from the product; the second is cheaper and leaves the PC as a single point of failure. The
reviewer's recommendation is the first. Whichever is chosen, audio and transcripts must not cross
an untrusted network in clear text.

**R-51 Heals itself.** Microphone stream stalls or errors: restart with backoff, chime once if it
cannot. Backend unreachable: say so once, retry quietly, say when it is back. Glasses drop: pause
(never silently switch to the phone speaker in public - ask), resume when back. After a crash or
kill: a "Tap to resume" notification, never a notification that claims listening when the mic is
closed. A watchdog test for each.

**R-52 Privacy the user can see and trust.** One mute that kills mic, speech, pending answers and
the conversation memory from anywhere (app, notification, tile, remote, voice "Operator, mute"),
implemented below the UI so it works with the Activity gone. A clear listening indicator whenever
the mic is open. No audio, transcript text, question text or key in any log or error message at
any level (add a test that scans log output during a scripted conversation). A privacy screen
that states in plain words what leaves the phone and when, matched by tests.

**R-53 Cost and battery have a budget.** Daily spend cap with a spoken warning; counts every
call including searches, rewrites, embeddings and speech. Battery: target under 8 % per hour
listening with the screen off (HW).

### R-70 Nine things to build (asked for by the owner on 2027-01-02: "All of them")

The owner was shown nine ideas and answered "All of them". That is the owner's yes to build
them. It is not a yes to skip anything: **the open findings and the plug-in page come first**
unless the owner says otherwise, because each of these stands on what those fix (the name
rule, what is the user's alone, the mute, the spending meter).

**Rules for all nine**
- One at a time, in the order below, each in its own commits, each reviewed before the next
  is started. A thing is done when the review says so.
- The standing rules hold without exception: nothing is created, changed, sent or removed
  without the name; a reply counts only as a direct reply; nothing more of the room leaves the
  phone than does today; everything stored can be listed and forgotten by voice and in
  Settings; everything answered from the user's own data is the user's alone (F-330).
- **Anything that acts outside the phone's own data (sends a message, writes to the calendar)
  is read back and done only on a named yes**, and says what it did. There is no undo for a
  sent message: say so in the read-back.
- No new provider, no new permission and no new spending without the owner's yes for that
  thing; each new permission is asked for when first needed, with one sentence of why.
- Each comes with exchanges in `docs/eval/exchanges.txt`, unit tests that fail when its rule is
  removed, and rows for the plug-in page.

**R-71 Carry it through** (first)
- "Operator, text Dana I'm ten minutes out" / "add milk to my list" / "put lunch with Sam on
  Friday at noon" / "take me home".
- Messages: through the phone's own messaging (an intent the owner confirms, or SMS with the
  permission; decide with the owner), to a contact matched by name; two Danas ask which.
  Read back word for word: "To Dana Carlson: I'm ten minutes out. Say: Operator, send it."
  Nothing is sent on "yes" from anybody un-named, after a tone, or after anything else was
  said (the rule of F-370).
- List: a list kept on the phone ("what's on my list?", "take milk off"); the user's alone.
- Calendar entry: written to the phone's calendar the owner chooses once; read back with day,
  date and time; clashes said.
- Directions: hands over to the phone's maps app; says it did.
- Acceptance: a bystander cannot send, add or remove (un-named and by ear: 0 changes over the
  hard-rule sets); a mis-heard name is heard in the read-back; "Operator, no" sends nothing.

**R-72 Remember where**
- "Operator, remember I parked here" stores the place (location at that moment, asked for
  only then); "where did I park?" gives the street and the walking time; "remind me when I
  get home / when I leave work" fires once on arrival.
- Location is read on the phone only when the owner asks, or for a reminder the owner set;
  never kept as a trail; the place is the user's alone; "forget where I parked".
- Acceptance: with location off it says so and stores nothing; no location in any request
  except the one that needs a place name looked up, and then only that point.

**R-73 Look and keep**
- "Operator, remember this" while looking: what the camera saw is turned into words and stored
  as a memory; the picture is not kept. Read back what was stored (it came from a picture:
  say it back, always).
- Never a person: the camera's existing rule stands.
- Waits on the glasses' camera being usable at all (Meta's developer account, F-114).

**R-74 A morning and an evening line**
- Opt-in in Settings. On the first named request of the day, before the answer or after it
  (the owner's choice): weather, the first appointment, what is due today. In the evening, on
  "Operator, how was today?": what was stored, what is still open.
- Never unasked, never twice, never when muted or on a call.

**R-75 Ask again later**
- "Operator, I'll get back to that" keeps the question; "Operator, what was I asking?" gives
  it back; at most one is kept, for the day.

**R-76 A quiet mode**
- When the phone is on do-not-disturb, or the calendar shows the owner in a meeting (opt-in),
  an answer is held: a soft tone, and it is said on "Operator, go on". Reminders the owner
  set still sound.

**R-77 Translate**
- "Operator, what does that say?" for text in view (camera). "Operator, translate for me" for
  a short exchange: what the other person says is said to the owner in English; the owner's
  reply is shown large on the phone in their language. It ends on "Operator, stop" or after
  a minute of quiet.
- This sends another person's speech to the transcriber and the model while it is on. It is on
  only while the owner holds it on, shows on the phone that it is on, and nothing of it is
  kept.

**R-78 Today's page**
- One screen: what was asked, what was answered, what was stored, what was done (R-71), what
  it cost (real and guessed apart, F-410), each removable; and how many clips left the phone
  and why (named, inside the window, overheard).
- It is kept on the phone, for today and yesterday, and not backed up.

**R-79 "Operator, how are you doing?"**
- The glasses' battery if the glasses give it, the connection (home or Tailscale), spent
  today against the limit, and anything it could not do since the last time it was asked and
  why ("I could not reach your computer twice this afternoon").
- Answered on the phone, with the computer down too.

## Part 3 - What only the phone and glasses can settle

Keep these on the plug-in-day list; none may be reported as working before then.

- Where Android routes capture when the glasses drop or the link is cleared under a live mic
  (F-030, F-034); whether the service restart throws on this Samsung build (F-035); whether
  Samsung kills long screen-off listening.
- Whether the mic is silenced with no error during a phone call or when Meta AI takes it.
- Glasses mic levels against the 0.01 minimum and 3x factor; first-word clipping after F-024;
  whether Operator's own voice leaks into the first second after resume; last-syllable clipping.
- Whether a temple tap reaches the phone as a media button (R-30 item 6).
- Meta registration round trip, the mock kit against real glasses, every camera behaviour.
- Battery, heat, and cost over an hour.
- Every live-model behaviour in F-013, F-015, F-047 (reasoned from the prompts, not measured; live
  runs cost money and need the owner's say-so).

## Round log

- Round 1, 25fae9d: baseline. 52 findings opened, Part 2 requirements added.
- Round 2, 041b3cf: 9 verified, 8 partly fixed, 4 opened (F-070 to F-073).
- Round 3, 48d9a3f: 14 verified, 13 reopened, 8 opened (F-080 to F-087). One decline accepted.
- Round 4, eb20724: Phases 2 and 3 reviewed, not accepted; 4 opened (F-090 to F-093). CI pending.
- Round 4 addendum, 4f56ecf: CI for eb20724 and 26245cc failed in the new emulator job (the name was not heard when it ran straight into the question); 4f56ecf sets the spotter to need one trailing blank instead of two and is green in all jobs. Core and backend unchanged since eb20724. No replies to rounds 3 and 4 yet; nothing re-marked.
- Round 5, adf4a6f: 18 verified; Phases 1-3 accepted off-hardware pending green CI.
- Round 5 addendum, 4dc3e73: CI is green in all three jobs (adf4a6f failed only because the CI health check did not send the token). The condition on Phases 1, 2 and 3 is met: accepted as done off the hardware. Please mark them DONE. Code unchanged since adf4a6f.
- Round 6, e0aedd7: Phase 4 reviewed, not accepted; 4 verified, F-010 reopened, 6 opened (F-100 to F-105).
- Round 7 part 1, 9a25a8e: Phase 5 camera reviewed, not accepted; F-044 reopened, 6 opened (F-110 to F-115).
- Round 7 part 2, 9a25a8e: weather re-checked; 4 verified (F-100, F-103, F-105, F-010), F-101 and F-102 reopened, 4 opened (F-120 to F-123).
- Round 8, b216a7d: camera blockers verified (F-110, F-111, F-044, F-112); F-046 reopened; 4 opened (F-130 to F-133).
- Round 9 part 1, 4543a6c: F-130, F-132, F-113 verified; Phase 5 accepted off-hardware; F-131/F-046 reopened; F-140, F-141 opened.
- Round 9 part 2, 8bb67d7: F-121, F-102 verified; F-120, F-101, F-122 reopened; F-150 to F-153 opened; acceptance bar for Phase 4 stated.
- Round 10, 174aa0a: spending limit accepted (F-140, F-131, F-046); Phase 7 start reviewed, not accepted; F-160 to F-165 opened (3 blockers).
- Round 11 part 1, eb82016: weather acceptance run; F-120, F-101, F-151, F-152, F-122 verified; F-150 reopened on one rule; F-170, F-171 opened.
- Round 11 part 2, 5edf188: F-162, F-164 verified; F-160, F-161 reopened (narrower); F-180 to F-183 opened.
- Round 12 part 1: R-46 partly met (F-190, with exchanges to paste); first look at the new screens (F-191).
- Round 12 part 2, 0bcc37e: F-180, F-181 verified; F-200, F-201 opened (blockers); the build agent's question answered.
- Round 12 part 3: R-43, R-44, calendar, R-45 partly met; F-210 to F-213 opened.
- Round 12 part 4, 261ee86: F-150 verified; F-220 opened; Phase 4 three items from acceptance.
- Round 13 part 1, ede8a4b: the new screens reviewed in code and pictures; F-230 (blocker), F-231, F-232, F-233 opened.
- Round 13 part 2, ede8a4b: activation paths, chime and log test reviewed; F-240 to F-242 opened; plug-in list added (section Y).
- Round 14 part 1, 8f6de1a: weather bar met on the listed 158; F-220 reopened for a new wrong answer and 39 needless searches; sentence list committed.
- Round 14 part 2, 4ce4247: F-230 verified; F-250 opened; F-231, F-232, F-240, F-211 narrowed.
- Round 14 part 3, f6555a3: F-200 and F-201 verified; F-260 (blocker) and F-261 opened.
- Round 14 part 4, 6160378: F-270 (blocker) and F-271 opened; F-190, F-241, F-213, F-210, F-240, F-231 narrowed.
- Round 14 part 5, dd43267: F-280 (blocker) opened; F-212, F-242, F-233 narrowed.
- Round 15 part 1, 4ede81d: F-250, F-211, F-232 narrowed.
- Round 15 part 2, 4975ec0: F-290 (blocker) and F-291 opened; F-231, F-242, F-250 annotated.
- Round 15 part 3, 475e924: Phase 4 (weather) accepted off the hardware; F-220 open on one item.
- Round 16 part 1, 0be9c30: F-290 verified; F-300 opened; F-220, F-291, F-242 narrowed.
- Round 16 part 2, db09d4a: F-260 and F-270 verified; F-280 reopened; F-310 (blocker) opened; F-271, F-241, F-231 narrowed.
- Round 17 part 1, 32e7c51: name rule holds; F-320 (blocker) opened; F-261, F-250, F-231 narrowed.
- Round 17 part 2, f052559: F-310, F-280, F-300 verified; F-330 opened; F-271, F-220, F-291 narrowed.
- Round 18 part 1, defa2bb: exchange suite at 25 of 105 unnoticed; F-340 opened.
- Round 18 part 2, d0261c2: F-320 verified; F-350 (blocker) opened; F-261, F-250, F-231 narrowed.
- Round 19 part 1, 1e1285b: F-360 (blocker) opened; F-330, F-271, F-220, F-250 narrowed; one take-back rule proposed.
- Round 19 part 2, 27058dc: no blocker; F-211, F-212, F-242, F-241, F-213, F-240, F-232 narrowed; plug-in page rows requested.
- Round 20 part 1, 40bd02c: F-340 verified; F-350 narrowed and my "never mind is safe" corrected; exchange suite at 22 of 105.
- Round 20 part 2, c3b30a5: F-360 verified; F-350 open on four points; F-271, F-220, F-250, F-330 narrowed.
- Round 21 part 1, c3b30a5: exchange suite re-counted (24 alone, 2 with unit tests); R-46 measure changed and four faults named; phase table added.
- Round 21 part 2, 6fa6cc2: F-350 verified; no blocker open; F-370 opened.
- Round 22: the owner chose Tailscale for away-from-home use; F-291 says what that takes.
- Round 22 part 1, 079ddab: F-380 (blocker) opened; F-370 narrowed.
- Round 22 part 2: stock-take of 33 old findings: 8 closed, 7 lowered to minor with one item each, 18 still open with a short list.
- Round 23 part 1, f8fabd2: Tailscale support reviewed, nothing unsafe; F-291 six items; F-242, F-212, F-211 notes.
- Round 23 part 2, fe72591: exchange suite: faults 1 and 4 fixed, 2 and 3 partly; two leaks added to F-330; review up to date with main.
- Round 24 part 1, a991471: F-390 (blocker) opened; F-291 items 1-5 verified; notes on F-020, F-023, F-211, F-212, F-242.
- Round 24 part 2, a991471: F-380 verified; F-370 narrowed to eight items; F-023 conversation side.
- Round 24 part 3, 0838205: F-330 raised to blocker (five sequences); F-190, F-048, F-062 notes. Review up to date with main.
- Round 25 part 1, 936bdec: F-390 verified (sound side as at f8fabd2); F-020 numbers and a sketch; F-060 count.
- Round 25 part 2, 936bdec: F-330 still blocker (two structural changes asked); F-370 items 1, 3, 4 verified; R-46 near accepted.
- Round 26 part 1, e6a9ce8: F-051, F-055 verified; F-053 raised to major (stray key-up unmutes); F-060 31 of 76; F-242, F-062, F-330 notes.
- Round 26 part 2, 9439464: F-190 verified (R-46 accepted); F-330 down to four holes; F-370 item 2 verified.
- Round 26 part 3: stock-take of 16 newer findings: 7 closed, 8 lowered to minor, F-231 stays; F-400 opened for plug-in rows.
- Round 27: F-291 script expectations checked against Tailscale's source on GitHub (the documentation cannot be opened from here).
- Round 27: R-60 added (knowing who is speaking), asked for by the owner; for after the first hardware run.
- Round 27 part 1, f31aebf: F-053 narrowed to two ways and a missing Diagnostics line; F-062 verified; F-060 28 of 76; F-231 half met; F-400 rows.
- Round 27 part 2, 42ef48b: first phone session read: the chain runs on the real hardware; F-410 (major, spend estimate) and F-411 opened.
- Round 27 part 3, f31aebf: F-330 lowered to major (no blocker open); F-261 verified; F-370 regression fixed.
- Round 27, a93c9ea: speech guess lowered to $0.0001; F-410 stays open on its four items.
- Round 28: correction to F-410 (the owner did choose to lower the guess).
- Round 28, e53f704: R-60 first stage reviewed: wired to nothing (verified); F-420 opened.
- Round 29, ae1f6af: R-60 stage two reviewed: no blocker; F-420 items 1 to 10; safe to install, not yet to teach a voice.
- Round 30, d6c8044: F-420 items 1-2 fixed, 3 partly (lesson hang); F-053 way 1 closed; F-231 minor; F-410 item 1; F-430 opened (server errors are a quiet tone).
- Round 30: R-70 added: nine candidates for after the freeze, put to the owner; none agreed.
- Round 30: R-70 rewritten as R-71 to R-79 on the owner's "All of them"; open findings and the plug-in page first.
