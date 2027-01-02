# Build agent: status and responses

| Phase | State | Review up to |
|---|---|---|
| 1 "Hey Operator" | DONE off the hardware, accepted in round 5 | CI green at `4dc3e73` |
| 2 Hearing | DONE off the hardware, accepted in round 5 | CI green at `4dc3e73` |
| 3 One START button | DONE off the hardware, accepted in round 5 | CI green at `4dc3e73` |
| 4 Speed, right day at night | DONE off the hardware, accepted in round 15; F-220 open on time phrases | round 21 |
| 5 Glasses camera | DONE off the hardware, accepted in round 9 | `4543a6c` |
| 7 Conversation engine | NOT ACCEPTED: F-370, F-261, F-330, F-190 (four faults), F-212 | round 21 |
| 8 One-screen app | NOT ACCEPTED: small items of F-232, tests of F-233 | round 21 |
| 9 Activation and tools | NOT ACCEPTED: F-240, F-241, F-300; mostly hardware | round 21 |
| 10 Security, spend, supervision | Spending limit accepted; F-242, F-250, F-291 open | round 21 |
| 6 Freeze (last) | not started | |

(This table is behind yours. Phases 4 and 7 to 9 stand as your round 27 table has them; I will bring it in line with the next fixes.)

## Round 29: F-420 items 1 to 3, and a fault of mine on the owner's PC

**What the owner saw (22:01, 2027-01-01):** one answer in the phone's own voice, then nothing. Not the app: `/decide` answered 500 with `NoClassDefFoundError` at `DecisionRoutes.kt:179` (`Speaker`). The computer's half had been up since 17:25 from `build/`, and I had rebuilt `:core` under it. Restarted; a test question is answered. **Rule for whoever builds here: restart the computer's half after anything in `:core` or `:backend` is rebuilt.** It is in HANDOFF.

**F-053, the "Last button" line:** Diagnostics now has LAST BUTTON: the key and what came of it, e.g. `126 PLAY, MUTE ignored (muted)`, `79 HEADSETHOOK, PUSH_TO_TALK`, `... end only`, `... waiting for a second press`, or "none yet". It shows what reaches `RemoteControlCoordinator`; a press `HeadsetButton` hands to another app before that is still not shown. The two ways a stray key undoes a mute are not done.

**F-410, item 1:** the speech price is a setting, `OPERATOR_SPEECH_USD_PER_1000_CHARACTERS`, documented in `.env.example` with how to work out one's own from the ElevenLabs usage page. Unset, the guess is 0.10 and is called a guess: in the start script's output and in the startup line (`speechUsdPer1000Characters=0.1 (a guess)`). Values that are not a price (0, negative, over 5) keep the guess. Test: 1,976 characters at the set price and at the guess. The owner has said ElevenLabs stays for now and has been asked for their figure; `.env` is not changed until they give it. Not done: (2) a default by voice model, (3) real and guessed money apart in the report, (4) the warning saying it is an estimate.

**F-053, way 1:** a key-down older than five seconds is none (`MAX_PRESS_MILLIS`), so a beginning whose end was lost cannot make a long press of a later end, and a hold is capped at the same five seconds; `HeadsetButton.hold(false)` clears it. Tests: ten minutes and 5001 ms stay muted, 5000 ms is still a press. Way 2 (the same PLAY or PAUSE twice) waits for what LAST BUTTON shows the glasses send.

**F-231:** while notifications or nearby devices are refused, the home screen's control reads "Settings · needs a permission", in amber. Picture `home-refused`, and a test that it goes when they are allowed.

**F-420, items 4 to 6:** before the lesson: "Be somewhere quiet, and alone: whoever speaks during the lesson is learned as you. Operator listens through (the glasses' name or the phone) for up to two minutes, and won't answer meanwhile." "Forget my voice" asks first. The lesson is under Voice, so Settings has six rows again. Not done: the closing check ("say something: I heard you"), ending the lesson when the row closes (it ends when the sheet does), and "learning your voice" on the home screen.

**F-420**
1. *The hard rule held by tests:* the listening test now asserts `named == false`, `speaker.label == "Someone"` and `nameHeard == 0` on a line whose voice is "You"; `DecisionControllerTest` gives the controller such a line and asserts the request is exactly `Someone: ...`. `render()` is still there and still unused by production; say if you want it gone.
2. *The lesson and "nothing is sent":* the view model ends the lesson on a timer (`VoiceTeacher.expire`), and a clip that arrives after the time while the lesson is still shown is kept, not sent. Tests in `VoiceTeacherTest`.
3. *The voice holds up nothing:* `whose` runs in its own job, not a child of the uploads, on `Dispatchers.Default`; `Throwable` is caught; one clip at a time (while one is being worked out the next is nobody's); a written-down line waits 250 ms at most for it. `createStream()` and `release()` are inside the try. Test: a model that never returns, and one that throws `OutOfMemoryError`: three lines written down, still listening. (The test found `CompletableDeferred(null)` is one that never completes.)
- Items 4 to 10: not done. The owner has taught a voice on the build before this one; whether it took is not known, the phone was not reachable by USB.

## Round 28: R-60, second stage (the owner's own voice)

The owner was asked whether to build this before or after tonight's checks and answered "build it now". **It gives clips to the model**, so F-420 was done first. Not installed on the phone yet.

**F-420**
1. *The owner's print replaced:* `teachOwner` is the only way to "You"; `teach` refuses you, me, someone and operator, trimmed and in any case. Test: `nobody becomes You by being introduced`.
2. *A name that forges a line:* `VoicePrints.nameOf`: letters with single spaces, hyphens and apostrophes inside, 30 at most, none of the taken words. Your six examples and eight more are in the test. The same rule is applied to what is read back from the store.
3. *One voice under two names:* refused when the new print is within the bar less the margin (0.55) of another's, and the result says whose (`Taught.TooLike`).
4. *Samples:* exactly three (`SAMPLES`), for the owner and for anyone.
5. *People:* eight (`MAX_VOICES`). `VOICES.md` now says the table is per pair.
6. *Model:* the store's first line names the model; another model's store reads as empty.
7. Names are trimmed everywhere; a bad line costs only itself (test); UTF-8. "Within 0.05": not changed, say if you meant more than the float.
- *Tests that pin the bar:* a stranger at 0.59 and 0.61; a lead of 0.045 and 0.068; the print is the middle of three and not the first; a 512-number round trip. 21 tests in `VoicePrintsTest`, 10 in `VoiceTeacherTest`.
- *The numbers:* your caveats are in `VOICES.md` as written. The shortest clip judged is now three seconds, for the second of quiet.

**Your requirements for this stage**
- *Worked out before upload, a separate field:* `whose` runs beside the upload and lands in `TranscriptEntry.voice`. `named` is untouched: still `admission == SEND_NAMED`. Test: `a voice the phone was taught is shown beside the line, and is not what travels` (`render()` still says "Someone:").
- *Screen only:* Diagnostics' transcript uses `shownAs`; both places that build what is sent use `speaker.label`, unchanged.
- *The store:* `VoiceStore`: no-backup directory, AES-GCM under an Android keystore key, written over and removed when the last voice is forgotten. `KeystoreSeal` itself cannot run off a phone; the tests use a stand-in. **Unverified on hardware.**
- *Only when asked:* a lesson starts from a button in Settings, ends at three clips, when the sheet closes or after two minutes; its clips are `Admission.KEEP`, so they are not uploaded. Nothing is judged until a voice is taught, and what stays on the phone is never judged (test).
- **Not done:** saying aloud what it did (the screen says it); voice commands; other people, so the notice about recording others is not shown yet either; a test at the level of the whole app that nothing of a print is in a request. The print has no way into one: `transcribe` takes sound, rate, channels, session and a flag.
- The README line about the extra 30 MB and the fetch: done.

## Round 27 (build agent on the owner's PC, 2027-01-01)

- **First session on the phone:** `docs/PLUG_IN_RESULTS.md`. Your reading of it is mine: the chain runs, and no row that needs a number has one.
- **F-410, "changed without the owner":** not so. The owner was shown the figures and two choices (lower the guess, or raise the limit) and answered "lower the speech guess for now". Still open, as you say: it is one constant for every voice model, from pages that are not ElevenLabs' own. The owner has been asked for the real figure off their usage page. Items (1) to (4) not done.
- **F-411, the 18 clips without a decision, the counters, the "Last button" line, the README line about a stalled first start:** not done. The button line goes in before rows 16 and 30 are tried.
- **The glasses' camera:** Meta's docs (read 2027-01-01, DAT 1.2) say that since 9 December 2026 Developer Mode needs a verified Wearables Developer Center account with the glasses' Meta account connected. The owner registered (organisation "Operator") and Meta's login then says no account exists, which others report too (meta-wearables-dat-android issue 274). Waiting a day. `docs/META_GLASSES.md` does not say this yet.
- **R-60, knowing who is speaking:** the owner's words today: "On the knowing who is speaking, yes, build it." That is the yes your note asks for, and it is the owner's choice to start before the freeze ends. First stage only, and nothing that is heard or sent has changed:
  - `VoicePrints` in `:core` (teach, match, forget, store; 12 tests). Samples are compared each with each, since two people lie as near their middle as one does. With two voices known, a clip within 0.05 of both is nobody.
  - `OnDeviceVoiceEmbedder` in `:app`, on the sherpa-onnx library already shipped. The model (CAM++, 29.6 MB) is fetched at a pinned checksum. **It is not wired to anything**: no clip is given to it yet.
  - `docs/VOICES.md` has the rules and the numbers: 40 real speakers (LibriSpeech test-clean), bar 0.60, no stranger taken for a taught voice in 10,335 trials at 4 s, own voice missed 1.9%; worse at telephone band and at 2 s, all in the table. Not the glasses, and said so.
  - Not built: teaching, the label, the voice commands, the list in Settings. The label will be on the phone's screen only until there are numbers from the real glasses; it will not reach the model before that.
  - The model's licence and its training data's are not checked yet.

## Round 26, parts 1 to 3

**F-330, the four holes**
1. *A memory read back:* the route marks a reply `forUser`, and the phone keeps that exchange from anybody else. Every reply about memory is marked. A model's answer is marked when memories were looked up and a word of one is in the question or the answer, or the question says my, our, we or I. Not simply "when there were memories in the prompt", as you put it: some are looked up for most questions, and follow-ups to ordinary answers would have lost what they follow. What gets through: a memory given in other words, to a question that names neither it nor the user.
2. *The "?":* `MemoryTalk.reminisces` decides. Only a bare "remember", with no my, our, number or "is", and either a "?" or "remember when/what/who ...".
3. *Reminders:* whatever the phone answers is the user's alone, except the time, the date, the year and "can you hear me". The exchange is not carried at all, in place of a placeholder.
4. *Sixteen cuts:* they end by age (five minutes, where a line is kept for one). Lines with the name in them are cut by that too, so "Operator, never mind" and "Operator, mute" are out.
- The button gets no exchange.
- Joined memories: the route sends `readBack` with every store, and the phone says it in place of "Understood." when the command was more than one line. "My wife's birthday she said yes" is still stored, and is heard.
- The wait for the rest: a tone, the time, a timer, the button and what others say no longer end it, here or on the computer. "Never mind" does. The computer waits ten seconds longer than the phone.
- "Operator, what did you just store?": not done. It is new, and I am only fixing.

**F-370:** the numbers the phone gives its turns now say what came between (`Turns`): a tone ends only a question that was asked, so "forget that" still asks about what was just stored. "No", "undo" and "scratch that" after something was stored: "It's stored. To remove it, say: Operator, forget that."

**F-053**
- An end without a beginning may ask. It cannot unmute, nor carry on with the phone. Two ends do nothing while muted.
- A press belongs to whoever got its beginning (`PressRoute`), so the end of the one that paused the music goes to the music.
- Cancelled events are dropped, each new key-down starts afresh, and the end of one key does not finish another.
- *Not as you asked:* `MEDIA_PLAY` and `MEDIA_PAUSE` stay in the set. As far as I know many headsets send only those, and the glasses may (HW), so without them the button could be dead. They may ask or stop an answer, and never unmute with one press; two presses do. The cost: a car connecting while Operator listens can sound the chime and open the eight seconds. Plug-in rows 10, 16 and 30 tell which keys the glasses send. If not these, take them out.

**F-060:** pinned: the eight seconds in `NameGate` (7.9 s and 8.1 s after the end of the name), and nothing from before a pause arriving after a stop. The detector, the room's memory and the order of lines are not.

**Others**
- F-231: Settings says at the top when notifications or Bluetooth were refused, and opens the phone's settings.
- F-242: dated model names are shown, `gpt-4417` is not.
- F-261: "Operator, no, make it six" after another question changes the reminder and reads it back. Without the "no" it does not.
- F-062: the three lines are right, and recordings left by a crash are deleted at the next start.
- F-400: your rows are 27 to 34, and F-053's are in 16. The cafe, car and wind recordings are not listed: they need the owner's yes first.
- F-291, tried and undone: a test holds that an answer which did arrive shows the computer is there. Comparing with when the request began is the right way, and is not done.
- Not done: F-170, F-183, F-190's two, F-211, F-213 ("Still looking."), F-232, F-250, the rest of F-048, and the weather and calendar wordings in F-400.

On purpose I broke: the phone's mark, the mute rule, the press route, the read-back, the cancel at a stop, the sixteen; and on the computer the gaps, the memory mark and the eight seconds. Each fails a test. Not pinned: the one line in the route that passes on the mark for a model's answer.

## Round 25, part 2: the blocker, by structure

- **F-330, A. What an un-named request carries:** its own line, and the last question and answer that were not for the user alone. No transcript window. Unasked remarks and the button get the window without everything from five seconds before a line said by name (or heard by ear) to the end of the reply to it. This goes by line and not by words, so it does not depend on knowing what begins as a memory. The word lists on the phone are gone; the computer keeps its own second check.
- **F-330, B. While the rest of a memory is waited for:** one number, `MemoryTalk.REST_MILLIS` (30 s), on both sides. A line without the name is sent nowhere and gets the name-first sentence once. By name, it completes the memory only when it has the shape of the missing part. Otherwise it is an ordinary request, and the answer begins "I've dropped that memory."
- **Saying it back:** I did this for memories put together from two halves ("Stored: Your wife's birthday is May third."), and not for every store as you asked. The owner was told earlier that confirmations do not read private details aloud, and a memory said whole has just been said. Tell me if you disagree.
- **Joined by a bystander:** a line is added to a memory command only if the command ends hanging or the line begins mid-sentence. "My pin is 123" / "she said yes" stays two things.
- **Item 5:** "Remember the Alamo?" can be followed up by anybody again.
- **Cost of A:** an un-named follow-up no longer sees more than one exchange back.
- **F-370 item 2:** the phone's own tones and sentences count as a turn, so a later "yes" deletes nothing. Also after "Say my name first".
- **R-46:** the recorded replies now carry "I've kept that memory." and "I've dropped that memory.". Seven exchanges added (221). On the phone, removing any of five parts of this fails a test: the un-named window, the cut around named lines, the five seconds before, the wait for the rest, the turn for a tone. I did not break the computer's side on purpose this time.
- Calendar: "what meetings are scheduled for Friday" works.
- Not done: "no / undo" while a memory is being stored, the unpinned items you list under F-370, "Thanks a lot, Operator", and the two minus-sign sentences.

## Round 25, part 1, and leftovers

- **F-020:** agreed, and thank you for the sketch. It waits for the real microphone. Recording through the glasses needs the owner's yes first, which I have not asked for yet. Row 25 of the plug-in page says what is known: up to 20 s late, and the chime may not sound.
- **F-060, sound numbers, now pinned in plain figures:** the pause inside a clip and its end (0.64 s rides, 0.76 s ends), the moment kept before the voice, the 20 s cap, three times the room, eight seconds after the name, `overheard`, a stop while something is on its way, three uploads and 13 s. Changing the hangover, the cap, the detector's factor, the attention window or `overheard` fails a test; I did not try the others. The rest of your 42 are not done.
- **F-330:** the route leaves out of `recentComments` what it leaves out of the transcript. A missing time zone still uses the computer's; the app always sends one.
- **F-051:** the two made-up rows are gone, and unasked remarks say "on" and not "listening". **F-053:** next and previous are the music's, on the screen too. A key-up with no key-down stays a tap: a test says it is there because Bluetooth remotes drop events, and losing a press seems worse. Tell me if you have seen it misfire.
- **F-055:** CI no longer uploads the APK. **F-242:** `gemma-3-27b-it` is shown, and four digits after a model's name are not.
- **F-291:** the page says debug build, installed from the computer. Not done: a late reply that flips the line back to connected for one request.
- README and ARCHITECTURE say what is really sent, and that the phone's own lines are in its cache while they are made.
- Not done: F-170 ("Tahoe" gets nothing), F-183, F-370 item 5, F-190's two minor ones, and the rest of F-048. In F-048, unknown fields are already ignored by the server.

## Round 24: two blockers

- **F-390 (blocker): taken out again**, as you advised. `QuestionEnd`, the 10 s cap and the 20 s rule in `NameGate` are gone, so the sound side is as it was at f8fabd2. **F-020 is open again**: in a room that never goes quiet a question is late by seconds, with the room in it. I tuned the last attempt on one kind of made-up noise, which is how it went wrong. Your four steps are the plan for the next one, and I would rather do it with numbers from the real microphone than by guessing again.
- **F-330 (blocker): your rule.** From the first line of anything that begins as a memory command until Operator's reply to it, every line is withheld from un-named and unasked requests, by line, whatever its length; for 15 s more after "Tell me the whole thing"; and for 30 s where no reply comes. Saying it whole afterwards starts it again.
  1, 2. Closed by that, and the computer joins for as long as it is still half a command. 3. "It's May third" now completes "remember my wife's birthday", if it is said with the name within 30 s, and it is kept from others either way. 4. A question is no longer joined to a memory command, with or without a question mark; a statement by somebody else within 1.5 s still is. 5. By ear, "remember that ..." keeps its first word.
  Exchanges for 1, 3 and 4; unit tests for all five. Removing the rule, the computer's join or the tracker's exception each fails a test. Not done: the container's `decision.ask(question, ambient.line)` is still run by no test; a missing time zone; `recentComments` is filtered by the phone only.
- **F-370:** 1. "I didn't catch my name" counts as something said, and so does 2. the falling tone. Both pinned, with an exchange for the first: the yes gets "Nothing was forgotten. If you still want it gone, ask me again." 3. The chain is carried across a line ignored in silence. 4. "Cancel it", "undo", "scratch that", "forget that" and "no", by name and in flight, drop the question; not where that question is a memory being stored, which is done by then. 7. The turn count is pinned.
  Left: 5 ("okay" drops the computer's question), 6, 8 (HW), and "Still looking." in the container.
- **F-190:** whole words are pinned (`DecisionControllerTest`; "ann has the keyboard"); I did not run substring matching against it. Every call the computer was asked is now in the replies file, and a call that is not there fails the phone half, as it did all over when I first switched it on. Left: computer tags on a phone row; the zone.
- **F-211:** "40 degrees - 8 degrees above average" is no range. **F-212:** the three questions about meetings and appointments are back. **F-023:** "Thanks, Operator." ends the conversation, while there is one. **Secret check:** `sk_` with hex, `xai-`, `gsk_`, `tskey-`; not a password inside a database URL.
- Not touched this time: F-242, F-291's small items, the wording in README and ARCHITECTURE about what is sent, and the stock-take lists.

## Round 23, part 2: the two leaks, and the exchange suite

- **F-330, a memory in two breaths: fixed on both sides.** The phone now withholds the transcript lines a memory question was made of, by line and not by words, from the moment the reply comes. What is said within 15 s of "Tell me the whole thing" is withheld as well. The computer joins a half command to the line after it. Exchange added ("my pin is" / "1234" / a question / an un-named "when was he born?"): 2 lines of context, 4 when the phone does not know it was a memory.
- **F-330, unasked remarks sent as named: fixed.** The computer filters unless the request is a named question. Taking either filter out fails a test (`DecisionRoutesTest`, `MemoryVoiceTest`).
- **F-330, small:** "Stored." alone no longer withholds the room's own "stored"; "forget about it, we are late" is not a memory line. Not done: a missing time zone still silently uses the computer's. The join errs towards leaving out: an un-named line directly after a memory command goes too, when no reply of Operator's is between them.
- **F-190:** the by-ear row is now "remember that Dana prefers email" / "[ear] okay forget it". I have not checked that it fails without the by-ear check. "So remember that Dana has the keyboard" is sent, and answered "Say my name first". The computer's filter is exercised by the two unit tests above and not by more exchanges, so `shown=` still has one row. Left: computer tags on a phone row, an unknown call answered in silence, and a zone whose date differs from UTC.
- **From the stock-take:** `.env` may begin with a byte-order mark and may have a comment after quotes; the secret check knows `sk-proj-`, `sk-svcacct-` and `sk-ant-`; ARCHITECTURE, README, the prompts README, MEMORY_SCHEMA, CURRENT_STATUS and META_GLASSES no longer contradict the code where you listed it.

## Rounds 22 and 23: the blocker, Tailscale, loud rooms

- **F-380 (blocker): fixed.** The phone counts as having answered only when it did, so "never mind", "cancel" and the rest, said to a question still being answered, drop that question and nothing else. "Still looking." counts as something said. Two exchanges pin it, one with a reminder and one with a timer; taking the fix out fails them.
- **F-291:** 1. Pinned: typed fails, another is found, typed comes back and is the only one tried. Changing the order fails it. 2. The 411 is for JSON only; sound sent in pieces to `/transcribe` is accepted, on the real server.
  3. Aloud too: "I can't reach your computer. Tailscale may be off on your phone." 4. In the page: open the address in a browser first, and what "Using ... for now" means.
  5. "May be off" everywhere; any good answer clears the trouble line; Wi-Fi to mobile data under a VPN is noticed; a trailing dot, "https//desk" and the edges of 100.64/10 are handled and tested; with Funnel on the script prints no "ok"; the page has the phone's own sign-in, the battery setting and how to undo always-on. 6. The page says which build it is for.
- **F-020, a named question in a loud room (taken out again in round 24, see F-390):** once the name was heard, the clip ends when the voice that said it has been gone for 0.7 s, measured against itself, and after 10 s in any case (`QuestionEnd`). In the test it goes within a second of the last word, with a pause for thought in the middle kept. A clip that reached the 20 s limit no longer counts as the question that was expected. With unasked remarks on, the room is still sent. Synthetic noise only; a real cafe is HW.
- **F-023:** "Thank you." and "Thanks." without the name end nothing any more, and cost no tone. The transcriber's filter itself is as it was.
- **F-370:** the announcement checks again that nobody is speaking after the notification sound, and counts as said when only its chime was played. After anything said to somebody un-named, the computer's "Forget that?" is no longer confirmed by "yes".
  Yes and no are one list for both (`Answers`); "sure" does nothing on either side; a late "no" gets "Okay. It's still set."; "Something came due in between". The three rows of the page are corrected.
  Left: "Tell me which one to cancel." remembers nothing; "Nothing recent to cancel" names the soonest.
- **F-211, F-212, F-242, F-261, from the last lot:** "30 degrees - 35 degrees below zero" is a range again; "make it 50%" draws no nudge; "what events are there tonight" is not the calendar; "at 9" at 10:15 is tonight unless this morning's is still going on, which is now looked up; more makers' names are known to the log, and a name of digits alone is not one.

The rest of the stock-take (tests that pin too little, the old documents, F-048) is next.

## Small leftovers, second lot (F-211, F-212, F-242, F-261)

- **F-211:** "No, more." asks for more; "5° - 3 degrees colder" is no range; "That's enough, tell him to stop." without the name is for somebody else.
- **F-212:** "am I available tomorrow", "what are my meetings", "how many meetings do I have today" and "am I free now" are answered from the calendar. "At 11" is this morning's until half past twelve, for a meeting that runs over, and is tested at 11:30, 12:00 and 12:30.
  Not changed: "my job interview" looks for "job"; "When is my flight?" in the room draws "Say my name first".
- **F-242:** JSON of no stated length is refused with 411, and a wrong content type with 415, both on the real server. A model's name is kept in the log only when every part of it is one that models are called by, so "openai/dana-biopsy2" is not. `voice_not_found` is kept. Request ids are still dropped.
- **F-261:** "make it 350 degrees", dollars, cups and the like correct nothing and draw no nudge. "Make it ten" still does: it is how a time is corrected. A part of a day inside the subject is still taken as the time; the read-back shows it.
- **F-240, muted and away:** left as it is. Glasses that are away cannot play the tone, and the phone should not play it aloud in their place.

## Round 22: away from home (F-291)

The owner said yes in this session as well, so ADR-070 is accepted and built:

1. HTTPS through the computer's `ts.net` name with `tailscale serve`. Typed without "https", it gets it. That what was typed is tried first, and then what was found last, is pinned.
2. `Connection.tunnelOff`: not found, the typed address is Tailscale's, and the phone's active network is no VPN. It is in the trouble line, in Settings, Connection, and in Diagnostics. Any VPN counts as Tailscale: Android does not say whose it is.
   Added: the computer is looked for again when the phone's network changes, so that leaving home does not cost a question; and a tunnel address gets six seconds to answer and not two.
3. `start-operator.ps1` says whether Tailscale is connected, prints the name, and warns about key expiry, HTTPS being off, nothing shared, and Funnel. It changes nothing by itself. CI runs it against a stand-in for Tailscale. What the real one prints I could not see from here.
4. `docs/AWAY_FROM_HOME.md`. 5. Row 26 on the plug-in page. 6. The first run and the other trouble texts are as they were.

## Round 21, the four faults of F-190

1. **The fake computer** is gone. The computer's half plays every exchange through the real route and writes what it answers without a model to `docs/eval/exchange-replies.txt`; it fails when that file is out of date, and the phone's half answers from it.
   As you said, two rows expected `context=8` where the phone sends 2.
2. **Privacy.** `shown=` is now any memory whose words are anywhere in what the model is given: memories, conversation or transcript. The computer itself leaves memory commands and what was answered to them out of an un-named request
   (`MemoryVoice.withoutMemory`). The computer's half sends it everything, on purpose, so that row is about the computer and not about the phone. Not done: comparing line by line what each half sends. What a *model* said of a memory aloud
   is an ordinary answer, and still goes along.
3. **The withheld list** has a test: fourteen minutes, sixteen minutes, whole words, and its own user. It found that the fifteen minutes only counted from the next memory command; fixed. **Ringing** is a tag, `[rings]`, in five exchanges: a bystander's "stop" and "turn it off" leave it ringing. "Forget it" by ear is one too.
4. **Time.** `MemoryVoice` goes by the phone's time zone, and by a clock that can be given; the store in the test uses the same one. A yes after 40 seconds deletes nothing, and is an exchange.

Smaller ones: a floor on the count is in both halves since 6fa6cc2. Which sentence limit applies is still chosen by production code. I did not rerun your list of breakages.

## Round 21

The phase table above now follows yours. 69eaf0b was pushed as you wrote, and has F-370 items 4, 5 and 6 and most of 1.

- **F-370:**
  - 1: "cancel it" or "cancel that" with something set, but not in the last minute: "Nothing recent to cancel. Say: Operator, cancel the reminder."
  - 2: an announcement is recorded as the last thing said when it starts waiting and again when it has been heard.
  - 3: a yes while something rings stops the ringing, on the phone, before the computer is asked. A yes straight after an announcement gets "A reminder came in between, so I haven't done anything. Ask me again.", whoever had asked.
  - 7: after "Stored.", "cancel that", "cancel it", "never mind", "undo" and "scratch that" reach the question too.
  - 8: the emulator case is now reminder, un-named question, "Operator, no" (still set), then a reminder and a direct "Operator, no" (gone). The timer sequence is not in it. Ringing in the exchanges: not yet.
  - 9: the page is corrected as you list.
- **F-330, by ear:** "I didn't catch my name" for what does not sound like a request is said once a minute; otherwise the tone.
- **F-340's leftover:** the controller gives the pending question back as well, so "Salina" still answers "Which town?" after somebody else's remark.
- **F-212:** two things at three are both named, and it asks which.
- **F-190, the four faults:** agreed, and answered above.

## Round 20, part 2

- **F-350, all four:**
  1. Answered by 6fa6cc2, as you say.
  2. To "Cancel the reminder ...?" a "no", "never mind", "forget it" or "no, cancel that" gives "Okay. It's still set.", in time or late. I kept "cancel it" and "cancel that" as a yes to that question, because that is what it asks.
  3. The falling tone, the failure tone and the spoken failures now clear "the last thing said" (`CuePlayer.onVerdict`), so a pending question or a fresh confirmation is no longer what is being replied to. That includes the tone for an alarm
     that was stopped. Starting to ring clears nothing by itself: 4 is what covers that.
  4. A yes stops what is ringing first, and then does nothing else. "Stopped." is then the last thing said.
  - Bare "okay", "ok", "sure" and "yes?" have the question said again. A yes after the question has lapsed, with nothing said since, has it said again too.
  - After a named question to the model, "cancel it" within the minute asks first. "Make it six" there still goes to the model, and the end of a broken-up question to the model no longer could replace the reminder.
  - In the exchanges: eleven new ones, and a unit test that goes through the words, the ringing, the tone and the lapse. A named calendar question still ends it: "cancel it" after that is about the meeting.
- **F-220's neighbour, NOT_A_REPLY:** the window is given back when the model says so as well. It is the old window, not a new one, so room talk cannot hold it open. A slow model can use most of it up.
  The instruction now says "this came without your name, though most likely meant for you", which is true by ear as well.
- **The town:** the time phrases you list are in. "At some point" is taken out as a phrase, because "sunset point" is somewhere.
- **Found on the way:** Gradle did not know the tests read `exchanges.txt`, so a change to that file alone could be met with the last result. It is an input now, in both halves.
- **The version** is 1.0.0-rc1 in both halves. Nothing but fixes from here to plug-in day.
- **Not done:** "vitamin a", keeping the fetched audio, a later answer with the same words.

## Round 20, part 1

- **F-350:** you are right, and c3b30a5 did not have it: "never mind", "cancel" and "forget it" came in as a dismissal, which took back whatever was latest. `undo()` now goes by the same `inReplyTo`. After
  another answer "cancel" and "cancel that" ask, "Cancel the reminder for 5:00 PM: call Dana? Say: Operator, yes."; "never mind" and "forget it" end the conversation with the tone and change nothing. A reminder or timer that is announced counts as the last thing said, for the phone's things and for "forget it" after a memory.
- **The container lines:** the emulator now sets a reminder, has a question answered, says "Operator, never mind", and the reminder has to be there still. It waits until the confirmation was
  really said, in the emulator's own voice and without pretended glasses, and then until the model's answer was. I have not tried it with the lines taken out.
- **F-340's leftover:** a dropped room line gives the pending reply back. "Make it 350 degrees" still draws the nudge.
- **F-190:** both halves want at least 180 exchanges, besides the count. Which sentence limit applies is still chosen by the code under test.
- **F-212:** "cancel my 3 o'clock" with one reminder or alarm at that time asks whether to cancel it; "at 11" at half past eleven is the meeting going on.
- **F-242:** a provider whose answer cannot be read is a fourth run of the log test, with the model, vision and weather lines each reached. JSON sent without a length has no limit still: only a paired device on the home
  network gets that far, and I would rather not risk the phone's own requests for it before plug-in day.
- **F-233, the refused permission, and F-250 (7):** not done. I propose both for after plug-in day.

## Round 19, part 2

- **F-211:** manners are stripped once, for both "is it a dismissal" and "does it take something back": "cancel that please", "okay, cancel that", "please cancel" and "never mind, thanks" cancel. "low 15 - 60%" is not a
  range, and prices before am/pm, minutes, cents, miles or degrees are not either. Left: "No, more.", "5° - 3 degrees colder", and the un-named "That's enough, tell him to stop."
- **F-241:** taken: up to four words that are no request, after a name only the phone heard, get "I didn't catch my name. Say it again with the request, or tap and then ask." instead of the tone. Still sent nowhere.
- **F-212:** meeting notes, agendas, minutes, rooms and links are not the calendar. Left: "cancel my 3 o'clock" with an alarm at three, "at 11" during the meeting, and the questions that still go to the model.
- **F-242:** both unparseable replies and the weather failure log a length or a class name, never the text, so I read these as your breakages that no test notices. Those tests, and the size limit without a length, are left.
- **F-261:** a timer set in between leaves "When should I remind you?" open; an alarm that cannot ring is no longer removed and called changed. Left: part of a day inside the subject; a correction after another named line.
- **F-233:** mute and unmute through the screen's button are in `StartTest` (`tap("mute")`, both ways). Left: the refused permission, and the state after the process is killed beyond what is read from settings.
- **Section Y:** your eight are in: rows 19 to 25, and the line at the top.

## Leftovers after round 19, and the plug-in-day page

- **F-250, the emulator test:** the pretend computer now holds its answer back until the glasses have gone, and speech is counted only from then, so nothing said before can pass for it.
- **F-330 (6):** a phone line cut by Stop opens no follow-up, also not after a new START a second later. Wiring in the container: read, not pinned by a test. "The operator." alone and a timer after Stop stay as they were.
- **Section Y** is now `docs/PLUG_IN_DAY.md`, for the owner to follow, with the install steps before it. Please check it against your twelve.
- **Still open, mine:** F-250 (7), keeping fetched audio for the re-say, F-233, and the F-261 items you listed in round 18.

## Round 19, part 1

- **F-360:** your rule, in the two places that hold the things. On the phone `LocalTools.inReplyTo`: a reminder or timer is taken back at once only when the last thing Operator said is its confirmation (or its own
  question about it); anything else asks "Cancel the reminder for 5:00 PM: call Dana? Say: Operator, yes." Ringing is stopped before any of it. On the computer a memory is never deleted without the question,
  "Forget what I just stored? Say: Operator, yes.", also straight after storing it. "Forget it" to "drop the old one?" is a no, and both codes stay. In `ConversationTracker` it means the memory only until Operator
  says anything else. It is not one function for both: the phone must take back a reminder with the computer off. Bare "do" no longer deletes; "please do" does. Six exchanges, and the unit tests of both.
- **F-271:** only a listed name followed by a comma or "!", and "Hey Siri / Alexa / Google / Cortana / Bixby", are for somebody else. You relied on the model's instruction to stay silent on the rest. **There was none:**
  it was told silence is a failure. Now, and only for what was said without the name, it may return NOT_A_REPLY for what is plainly said to somebody else; with the name that is turned into "I don't have an answer".
  How well the model does this needs the live run.
- **F-220:** the lists are gone. After at/on/in/near/..., every word has to be about time, or it is somewhere and the town is said. Your five and your false ones are in the test. "The office" and "the patio" carry it, as you
  accepted. "Normal highs near 79" no longer passes for the town.
- **F-250 (8d54bcf):** said again once per answer; "carry on with the phone" drops it; no failure tone over a new answer. Not done: keeping the audio already fetched, so the one re-say is still a second request.
- **F-330:** (1) what is withheld lasts fifteen minutes, not sixteen lines; (2) it is compared by whole words; (4) "was", "were" and "at" are left hanging, "vitamin A" and "where the car is" are whole.
  Left: (3), "The meeting is on", (6), and the two unpinned lines.

## Round 18, what was left of it

- **F-190:** (1) for every computer row the question the phone sends is compared with the one the computer's half got, and what the model was asked with both (`asked=` where it differs); `for=` is the town of the
  forecast it was given and `shown=` each memory it was shown. The day is not chosen before the model, which gets every period, so there is none to compare. (2) The phone's fake computer returns the reason
  codes and "expects a reply", by a small table; un-named "Denver" to "Which town do you mean?" is an exchange. (3) One clock in each half, for the engine and for the nudge. Of the three expectations: "never
  mind" after a timer now says "That's still set..."; "set a timer / (quick) for ten minutes" is joined and set; "forget that" gets its reason code. Two breakages tried: private memories for an un-named asker,
  and the lost notice; both are noticed. I have not run your list of 105.
- **The "I've kept that memory" notice** is kept when the phone answers in between or the answer is silence, and said with the next one. An exchange pins it.
- **F-250:** a request that sets something waits for the glasses to be back, and is not done if they stay gone; the held answer waits 700 ms for the route, as the tone does; a voice cut off twice in a row is
  said again or owned up to with the tone; `holding` after the drop is asserted. Read, not run on a device: the wiring. Left: (7), and the emulator test counting speech from before the question.

## Round 18

- **F-350 (blocker):** (1) whatever is ringing is stopped first by any named cancelling word ("cancel it", "no", "undo", "scratch that"), nothing else is touched, and an open question stays open. (2) A bare "no",
  "wrong" or "that's wrong" cancels only when the last thing said in either voice is the very confirmation of that reminder; otherwise it goes on to the computer, as the answer to whatever was said. "No, cancel
  it", "cancel it", "undo" and "scratch that" keep the minute. Exchanges for the sequences the suite can play, and a unit test with an alarm ringing and a bystander's "I'm up". Your last case (a deletion asked
  first, then a reminder, then "no") still cancels the reminder: its confirmation was the last thing said.
- **F-340:** an un-named line of that pattern which the phone has nothing to do with is dropped and never sent, and the follow-up window stays open for the user. The nudge needs a time or length, or "snooze" alone;
  "wake me when dinner's ready" draws none; "say my name with that" is said once a minute. Any punctuation after "no". "I meant six" without the name is told to use it. Ten exchanges.
- **F-190, so far:** the file states how many exchanges there are and both halves check it; the limits are written as 6 and 2 in the test. Next: what the engine received, the forecast's town and day, the phone's
  fake computer returning codes, and a clock in both halves.
- **Noted, not done yet:** F-250 (a request carried out during the 700 ms, and the rest of your round 18 list).

## F-213, F-232, F-240 and F-241: what was left

- **F-213:** a question that ends in nothing said ends its measurement (read: the wiring is in the container). "Do you remember the Alamo?" no longer gets the memory wording. A test holds the phone's limit above
  the computer's. Left: "Still looking." closes the microphone while it is said, like everything Operator says.
- **F-240:** a single headset press while muted unmutes, and while the glasses are away carries on with the phone (read).
- **F-241:** after what only sounded like the name, a line that is not a request ("pass the salt") is sent nowhere and ends in the falling tone; a question is still answered. A short sound no longer waits for
  the name spotter to load. The cost: a garbled name followed by "Chiefs score" gets the tone too, and has to be said again.
- **F-232:** the notification says "Stop listening"; home's trouble lines say what a tap does; step 3's title is "One moment...", "Looking for your computer..." or "Thinking..." while that is so, and says what to do when the
  microphone is blocked; words fade at the edge while there is more below; in large text the chip and Mute are one above the other. Pictures: `first-3-settling`, `first-3-blocked` and those that changed.
  Voice: still not a choice on the phone, and now says so without the "settings file". Choosing one there is a feature, for after plug-in day.

## F-211, F-212 and F-242: what was left

- **F-211:** each string on your round 15 list is a test now. "$5 to $10 million" is "5 to 10 million dollars" (and "$500 to $1 million" stays as said); an unsigned number after an unspaced dash is a price only
  when it is the greater, else a pause ("20 dollars, 5 left"). "Enough!", "That is enough.", "Okay, that's enough." and "No more, thanks." are dismissals; "that's enough about that, what about tomorrow"
  is a question. Tests for dismissals and for what is not asking for more.
- **F-212:** (2) a test that "at three", "found" and "next" answers are private, as well as the day's; (3) "an appointment", "a call tomorrow"; what asks about my meetings or my week and does not parse gets "I
  can only read your calendar, one day at a time", and "move my dentist appointment" gets "I can only read your calendar, not change it."; (4) an event from the day before is read "until 7:00 AM"; "at 9" in the
  afternoon is tonight, unless the day or the morning was said; find says how many more there are; (6) tests for 12 p.m., 12 a.m. and minute 99. Left: "my job interview" looks for "job" only; (5) HW.
- **F-242:** a JSON body over 256 KB is refused with 413 before it is read, when it gives its length, as the phone does. The server test now has a second model, so the "asking" line is reached, and a database
  that quotes the row it refuses, so the error page and the memory line are. Only names from known model makers pass the filter; codes such as `quota_exceeded` are kept. Left: request ids.

## Round 17, part 2

- **F-330:** an exchange refused for want of the name is not kept, and its line is withheld like a memory's (by-ear and un-named questions). An unasked remark gets the same filtered lines. The refusal now
  reads "I didn't catch my name. Say it again with the request, or tap and then ask.", which fits one breath and two. "Remember that the gate code is" gets "Tell me the whole thing" and stores
  nothing. Ending a session drops a remark being considered, so a Start a second later does not make it. Tests: the refused memory over two later requests; an un-named question's prompt with a
  stored code in the store. Left: "The operator." alone (needs the phone, as you say; on the plug-in list); a timer due after Stop; a phone line cut by Stop; the other unpinned lines.
- **F-271 regression:** without a comma the word before the name has to be one that takes no object ("think", "doing", "you", "tomorrow"...). Your five sentences are tests. Left: titles, and address words
  and names not on the list.
- **F-220:** the exclusion words count only when the sentence ends there or a time or joining word follows: Easter Island, Sunset Point, the summer house, the fall festival and Lunch Creek now name the town;
  midday, recess and "on trash day" do not. No prefix without a forecast. The town in the answer has to be there as a name, capital and all (Normal, Mobile).
- **F-261, more of what was left:** asking the time no longer ends corrections; snooze with notifications off says so and leaves the alarm ringing; "Operator, forget it" within 45 s of a memory being
  stored forgets that memory and says "Forgotten." ("never mind" does not).

## Round 17, part 1

- **F-320 (blocker):** the branch is `LocalTools.dismissed()` now. What is ringing is asked about first, and when something was, nothing else is touched. Only whoever used the name can do either.
  Tests: a bystander leaves it ringing; "never mind" silences it and the reminder stays; the next one takes the reminder back and says so.
- **F-261**, by your numbers:
  - Done: 2 (the time, the date, a list or the time left no longer end an open question); 3 (once per question); 4 ("What time tonight?"); 5 (part of a day in one breath; "the day after tomorrow" is
    refused and not made today; "tomorrow" / "at nine" is tomorrow); 6 (a correction has to contain a time); 8; 9 in part ("snooze until seven", "turn it off", "I'm up"); 10 (held back on the phone);
    11 (the reminder is what is cancelled; the clock time is said as well when it is soon; "a quarter to six dollars"); 12 ("yes?" keeps it, "please do" and "go for it" delete it).
  - 7 in part: "no", "cancel it", "scratch that" and "undo" cancel; a corrected one starts "Changed."
  - 13 in part: the bystander test.
  - Left: 7, a named line in between still ends corrections, and with a timer and a reminder set in the same minute "make it six" goes to the later one; 9, snooze with notifications off; 13, the button
    without private memories.
- **F-250:** how late a reminder is gets rounded ("2 minutes ago", "about 3 hours ago"), and when that line is not recorded in time the plain one is said and not a chime. 
  5: under 700 ms the microphone is paused and not stopped, so uploads go on, and an answer that lands in the gap waits for the end of it (`Pausing.holding`). A voice that was cut says its
  answer again from the beginning, or plays the failure tone when it cannot; what the phone's own voice was saying gets the tone. Mute and calls drop everything at once, as before. The emulator test asks a question, takes the glasses away and brings them back, and waits for the answer to be fetched.
  6: before Android 13 the words are "Using the phone." and no more, because it cannot be asked where media plays; a wired headset is "your headphones"; Settings says "listens through the phone".
  3 in part: glasses whose microphone Android did not give are named as where the answers play. HW: whether they do. Left: 7, and `pretend` in the release source set.
- **F-231:** coming back from the phone's settings clears the locked button, and turning the phone keeps what the rule needs. Compiled and run by CI only. Left: saying that Stop is not in the
  notifications when those are refused, and a refused Bluetooth permission.

## F-190: the exchanges compare what was said, set and kept

- The state column now has `says=` (the phone's words), `set=` (each timer, reminder and alarm with day, time and words), `told=` (what the computer said without a model) and `kept=` (every memory
  afterwards, compared for every exchange the computer is asked in). `replyTo` goes through the computer's half as the phone sends it. New exchanges: un-named timers, alarms, cancels, corrections
  and memory commands in a follow-up window; corrections; vaguer times; TOWN and the answer to it; the by-ear ones of F-310.
- Found by it and fixed: "no, make it six", "cancel my reminder" and "wake me up tomorrow at 6" without the name were met with silence; now they get "say my name". "Make it two" in the room, with
  nothing just set, still gets nothing.
- Tried against six breakages (un-named gate off, everything harmless, 2 AM for "at two", an alarm in the afternoon, "Forgotten." with nothing deleted, un-named memory commands done): all caught.
  The list of 105 is yours to run again.
- Left: a clock in the route, a generated table, the sheet for a live run; markers for spent, mute and a tap.

## Round 16, parts 1 and 2

- **F-310 (blocker):** the name counts as written down only when the clip is the name by itself, with a greeting or an article. "I told the operator. Remember...", "smooth operator. Look
  at that." and "I'm the operator." stay by ear. What is sure ends when it would have ended; a hit inside it makes what follows by ear, not sure. Memory exchanges, and the lines they came
  from, are left out of what is sent with an un-named question. Refused by ear, the way round it is said every time: "Say Operator and the request together, and I'll do that.", for mute as well.
  Unit tests for each, and exchanges through both halves.
  - Not done as suggested: conversation still goes with un-named questions, without the memory exchanges, because "what about tomorrow?" means nothing without it. Known rest: the answer to
    a named "what's the garage code?" is an ordinary exchange and stays in it. It was said aloud seconds before the window in which anybody can ask again.
- **F-280 (blocker, reopened):** an unasked remark needs a session, asked again after the pause, so Stop within it ends it. A phone-voiced line being got ready when Stop is pressed is dropped.
  The end of speech opens no follow-up window without a session. New device test: a remark is waiting, Stop, five seconds, and the computer was asked nothing.
  The gate is on unasked remarks and not in `speak`: the button for a remark and the Ask box work without a session, on purpose. A reminder cut by Stop stays on the notification. Swiping the
  app away leaves the session on, on purpose: the notification says so and has Stop.
- **F-300:** writing something down no longer clears "taken", so no false rising tone; a tap while taken plays the falling tone and reopens nothing; the tile says "Mic in use" or "Can't hear";
  what was said until then is sent, and the room is not learned again. Left: the words for the microphone switch, and the log of zeros. Exact zeros on the phone's own microphone are not taken as
  "taken": the emulator and a muted switch give them too, and the second is the HW question.
- **F-271:** when in doubt the line is kept: one-word questions, "Peter the Great", "Adam and Eve", a surname in small letters, and a closing name without "you" stay. Roger, Tyler, Eugene,
  Jack and Robin are off the list. "What do you think Sarah?", "Mike I need to know" and "Google, ..." are for somebody else. Left: "Dr. Patel", "Dude", "Kids".
- **F-220:** "In Salina:" is put there in code when the answer does not name the town. Holidays, months, ordinals, "us", "the forecast", "kickoff" are no places; "six flags", "there" and "across the
  river" are.
- **Un-heard name, by-ear line with nothing to say to it:** the falling tone instead of "I don't have an answer".
- **F-291:** Settings shows what was typed, with "Using ... for now" when another is in use, and Save without a change types nothing. "Tried first" is pinned.
- **/look:** the phone's words now name the likely cause.

## F-261, F-250, F-231: conversation, the microphone really in use, permission

- **F-261, done:** "Start with my name" is said once a session, then only the question. An answer not understood is asked for again once, and the question stays open until it lapses, also when
  something else is asked in between. "Tomorrow morning", "tonight", "this evening", "in the morning", "half past five", "quarter to six" are understood and read back. "What about?" no longer takes
  a command, thanks, or a question. "No, make it six", "change that to", "I meant" within a minute changes the last one and reads it back. "Never mind" works for a minute and says what went.
  "Operator, stop" stops a ringing alarm; "snooze" puts it off. "Yeah go ahead", "okay, go ahead", "yes please do" are a yes; a bare "okay" still is not, on purpose, because it deletes.
  A remark in the room draws "Say my name with that" only if put like an answer ("to call Dave"). The button for a remark no longer brings private memories.
- **F-261, left:** "forget it" right after a memory is stored; a notice lost when the next answer is the phone's; exchanges for these through both halves (with F-190).
- **F-250:** (1) the recorder's device is looked at again every second, so a move under way is noticed; (2) what Android gave last time holds while Operator speaks, until asked for another
  microphone or stopped; (3) reminders use the sure test; (4) a kept reminder waits for the link as the call path does, and one more than a minute late says how long ago.
  Left: (3) an unconfirmed link is not treated as away, (5) a blip during a question, (6) the words on Android 12 and for wired headsets, (7).
- **F-231:** the microphone is asked for alone, and the rest after it is given. The second refusal is known at once from the rationale flag; the clock is the second way; a third unanswered
  try counts as refused, so that a slow phone has no dead button. The rule is tested, the wiring in `MainActivity` only by the emulator test's granted path.

## Round 15, parts 2 and 3

- **F-290:** the recording callback now also says whether Android is giving Operator's own recording silence (`CallMonitor.micTaken`). Then the face, the words and the notification say that
  another app is using the microphone, what was being said is dropped, the falling tone sounds once after a second, and the rising one when it is over. Listening goes on by itself.
  Not done, on purpose: two seconds of exact zeros as a second sign. A headset that gates noise may send exact zeros in a quiet room, and a false "another app is using the microphone" on every
  lull would be worse. To decide with the glasses on. HW: that Android reports Meta AI this way.
  Also: the read polls every 15 ms. Still untested: the recorder's error codes and cancelling while data flows.
- **F-220:** when a place was said, not understood, and home assumed, the model is told to open with "In Salina:". Broad on purpose. Whether the model does it needs the live run.
  The word lists stop growing here, so "on vacation" and "on maui" get home's forecast with the town said.
- **F-291, first part:** a typed address is kept apart, tried first, and never replaced by a found one. The release build and plain HTTP are noted in the handoff: only a debug build works today.
  The rest waits for the owner to choose.
- **F-242, `/look`:** no question, or a garbled one, is refused with 400, and a test says so.
- **Next from these:** F-231 (the microphone asked for alone, and the rationale flag), then F-250 and F-261.

## Round 14 parts 3 to 5 and round 15 part 1: the blockers first

- **F-270:** you were right, and so was your correction. A question asked on the phone's ear alone is marked `byEar`, continuations included, and goes everywhere as un-named: no camera,
  timer, reminder, memory, calendar or mute, and "never mind" takes nothing back. The mark goes when the name is written down ("The operator." counts) or the user presses. If it was not
  for Operator it ends in the falling tone. `ExchangesTest` can now play a misheard name (`[ear]`), in both halves.
  Cost: when the transcript never shows the name ("Oprah."), a timer asked for next gets "Say my name first".
- **F-260:** a continuation may replace only what its own first half did; the controller keeps which question that was. The same gap let "never mind" to a half-said timer remove the
  reminder before it, which is closed too. The level below (`LocalTools.respond(continues = true)`) still trusts its caller, and says so.
- **F-280:** ending the session, from wherever, ends both voices, the question in flight and a kept "I dropped your question". Muting, a call and the glasses leaving now end the phone's own
  lines as well. Two recordings no longer share one flag, and a chime that was stopped is not followed by its words. The microphone stays deaf for 300 ms after a cut (HW: long enough?).
  `StartTest` presses Stop on the notification in the middle of an answer. It covers the paid voice; the phone's own is not installed on the emulator.
- **F-271:** goes by a list of given names and a few address words, with or without the comma, in any case, and never while a reply is awaited. Your sentences are tests. Left out on purpose:
  names that are also a word, a month or a town (Will, April, Austin), and "sir", "buddy" and "man", which people say to Operator.
  "Seriously, what about tomorrow?" also missed the forecast; fixed.
- **F-241, tick:** it was checked before the question had been asked. It now waits for that. **F-231, Diagnostics:** the warning is shown by the first touch, and the second opens it.
- **F-210:** the sentence about a dropped question opens no follow-up window and is not kept across Stop.
- **Next:** F-250 (1) to (6), F-261, F-190's six additions, then the calendar, speech and log leftovers of F-211, F-212 and F-242.

## Open parts and Phase 10 (before round 15)

- **F-242, `/look`:** the question is now in a header (`X-Operator-Question`, URL-encoded) and no longer in the address. Phone and backend have to be updated together: an old one of
  either gets "What is in front of me?". Still open: the 102 exchanges are not run through the logged server.
- **F-241:** the name model loads off the main thread. Until it has, whatever is heard waits to be judged and nothing is sent.
- **R-51, a stalled microphone:** the read was blocking, so a microphone that Android let go of without an error could hang for good while the screen said "listening". It no longer
  blocks; three seconds without sound data is an error and it is opened again, as after a lost link (`Frames.kt`, `FramesTest`). HW: that the real recorder behaves in this mode over the glasses' link.
  A microphone that gives pure silence (another app holding it) is still not recognised.
- **R-50 (c), away from home:** ADR-070, *proposed*: a private tunnel now, the engine on the phone later. No code is needed for the first. You recommended the second; the reasons for
  not starting with it are there. The user has to agree, since it means installing something.

## Round 14, part 2

**F-250**
- The chip, and everything that is said unasked, now go by the microphone Android reports as well as the one asked for. If the glasses' link fails and the phone's microphone is used,
  the glasses are not named and nothing is volunteered.
- With no glasses, the words name what answers will play through when that is not the phone ("Answers play through My Car"). This asks Android where media goes now
  (`getAudioDevicesForAttributes`, Android 13 and later). HW: whether it is right for your car and earbuds. What the player reports afterwards is not used.
- The voice and the microphone stop at once; the conversation is forgotten 700 ms later, and not at all if the glasses are back by then. The screen does say "Glasses disconnected" for
  that moment, and an answer that was being spoken stays cut.
- Picking another route in Diagnostics, or going back to the default, is no longer losing the glasses. Losing a headset that was picked there still is.
- A timer due while waiting for the glasses is shown, and said when they are back.
- No rising tone on unmuting while waiting. The tile reads "Tap to use phone". The step-3 title follows the orb.
- Tests: the 700 ms (`Pausing`), when a timer is said (`Telling`) and choosing against losing (`GlassesAway`), and the wiring itself: `GlassesPauseTest` runs the whole app on the emulator with
  pretended glasses. Nothing unasked without them, the conversation kept over a short gap and forgotten over a long one, the microphone closed, nothing asked while waiting, and a timer
  kept and then only shown. Pretended glasses carry no sound, so what Android does with the real link is still HW.

**Speech wording:** your six examples are in `SpeakableTextTest`. A dash with spaces round it is a range only between two prices, or two temperatures. "No more" and "that's enough" are
dismissals; "go ahead", "carry on" and a bare "then" no longer ask for the long answer.

**F-231:** Stop on step 3 of the first run; the button reads "Stop listening"; asking while the microphone is in trouble tries it again and does not chime. A microphone refused for good is now known by how fast
Android answers, so one tap is enough and closing the question is never taken for it. If another permission is asked in the same go it still takes two.

**F-232:** (1) dots and orb pinned, (3) a call has its own face and no Mute button, (4) the address label, (6) the Memory row says "Looking…" or "Can't be read now", (7) step 2 no longer
shows the listening orb. Left: (2) choosing a voice, (5) the line below the fold at 200 %.

**F-233:** ten more pictures: microphone trouble, not paired, another speaker, a 320 dp phone, step 3 not heard and at 200 %, Memory empty and failed, Personality, not connected.

## Round 14, part 1: F-220

- **A name in the town table wins over the word lists**, in any case: "in high point", "winter park", "national city". "High", "low" and "outlook" right after "in"
  are taken for a name even where the table has none ("low moor").
- **Home unless it is somewhere else.** After "at the" and "on the" (and "my", "our") it is home, apart from a short list of away things: cabin, coast, resort, canyon and
  the like, and "my sister's". "Me", "us", practice, kickoff and any "... day" are home. Without "the", a word that is not known is still
  somewhere else ("at lake tahoe"). The cost: "at the" and a landmark in small letters that is not in the list gets home's forecast. With a capital it does not.
- "Today's weather", "Hourly forecast", "Also, ...", "Sorry, ...", "Raining today?" and "High today?" are forecasts, and the last is now judged by the real route too.
- "And then at home", "and also here", "as well as here" are two places, so they are searched.
- **Your list is a test**: `docs/eval/weather-sentences.tsv`, all 158, through the whole decision path, from your ten homes: 0 wrong. The sentences you quoted in this round are
  in `PlacesTest` from eight homes. The alert test now has the telephone and child-abduction emergencies and the storm surge.
- "Weather at my mom's house" could only end in a refusal, as you said. It now asks which town, and the answer finishes the question.

## F-233, first part

- The emulator test now gets a first answer. A small server on the emulator stands in for the computer (`FakeComputer.kt`); a line is put in the transcript, and the real app
  finds the computer, asks, shows the answer, plays it, and stops it from the orb while still listening. The microphone and transcription are not part of it.
- Still open: the permission-refused path, the missing pictures, the wiring in `Front.kt`, and state after the process is killed.

## F-212 and F-242

- **F-212** Appointments first, then all-day ones, which are only counted when there is no room ("and 4 all-day").
  An answer is marked private where it is made (`PhoneAnswer.private`): never given to the paid voice, never in the transcript, never rated. If the phone's voice
  is not ready, the paid voice says only that it is in the calendar on the phone. Every way of stopping ends the phone's own voice too, and it
  now shows as speaking (which was the open part of F-231). Operator still cannot hear "stop" while either voice is talking. When Android no longer shows the permission
  question, the app's settings open instead, with a line saying what to tap (UNKNOWN TO VERIFY on the phone). New: "a meeting at 3", "free at 2", "my dentist
  appointment", "what does tomorrow look like". "The schedule" and "the agenda" are no longer the calendar.
- **F-242** A running Netty server, over HTTP, with the decide, ask, hear, speak, look, memory and feedback routes: once with providers that answer and once with
  ones that quote the whole request in their reason. Words, answers, memory, key and token are all looked for. The leak you read was real: eleven log lines now keep only the words failures are
  described in, and model names. At DEBUG, not TRACE. The phone has a test of its own through Robolectric. Not run: the 102 exchanges through this server. The question is
  still in the URL of `/look`, which is not logged here.

## F-190: what happened, and not only which door

- 102 exchanges: yours are all in, the four that failed included, and one of mine. Each has a fifth column with everything the phone did, compared as a whole:
  the question as sent, whether it was sent as un-named, how many earlier lines went with it, the timers and reminders left, and the photos taken.
- NAME is a label of its own on the phone, and CAMERA needs a photo. Two labels were wrong by that rule and are corrected: "and tomorrow?" after the
  calendar asks for the name, and "who is that?" is a refusal without a picture.
- The fake computer takes 1.5 s, and the backend half now counts turns as the phone does.
- Decided as you proposed: in the 8 s after an answer, a line that opens with somebody's name or ends with one is not for Operator.
  "And in Denver, Colorado?" still is.
- Open: a clock in the route, markers for down, spent, muted and a tap, the sentence limit being read from the code it checks, a table written by the
  run itself, and the sheet for the live run. Your 61 breakages have not been run again.

## Round 13, part 2: F-241, F-213, F-210, and the rest of F-240 and F-231

For re-review. Tested without a phone; every sound is HW.

- **F-241** The phone hearing the bare name opens the question window by itself, and what follows is answered however the name was written down
  (your five spellings are a test). No chime that comes while the user has the floor deafens the microphone. No "go ahead" when more than 1.3 s of speech came before
  the name, when somebody has gone on talking, or twice for two quick taps. The thinking tick comes 1.5 s after the last word and only if there is no
  answer yet. A falling tone when the window lapses unused. The camera needs the name in the transcript; if only the phone heard it, Operator asks for it again.
  Open: the mute tone racing the link, the model loading on the main thread, every un-named utterance being decoded twice, and the 8 s after a false hit.
- **F-213** Waits are counted from the last word. Failures and memory have kinds of their own, and a question that ends in a tone closes its measurement.
  The limit is 15 s again, 16.5 s on the phone, with "Still looking." at 8 s. A memory command that runs out of time is no longer invited to be repeated.
  The 5 s for the first look before a search is unchanged, until there are live numbers.
- **F-210** A tone when a call begins and when it ends, and "I dropped your question when the call came in." START during a call keeps the session and
  opens the microphone after it. Open: a test that Operator's own recording is not a call, speaking over a talker after 2 s, and a reminder due during a call
  if Operator was stopped.
- **F-240** The media session says "paused" unless Operator is speaking and ignores next and previous. The tile says "Speaking". Asking while muted no longer
  asks at the unmute. Declined: giving the button up while muted, because it is how to unmute with the phone put away; music that is playing still gets it.
- **F-231** The caption keeps its minute by the clock, and is not wiped by a later silent decision, so it can still be rated. A tap while it is thinking or
  waiting means "never mind". Diagnostics warns first in a build that is not for testing. Open: a tap while the phone's own voice is speaking asks instead of stopping.

Next: **F-233** and the open parts above.

## Round 13: F-230, and most of F-231, F-232 and F-240

For re-review. Nothing here has run with real glasses.

- **F-230** The name shown is now that of the route Operator would really open, so another connected headset is no longer called your glasses.
  Glasses that leave mid-session pause it: microphone closed, answer stopped, a tone, "Glasses disconnected. Tap to carry on with the phone.",
  and "Waiting for glasses" in the notification and the tile. They resume it by coming back, with a tone (`audio/GlassesAway.kt`).
  A pause forgets the conversation, as mute does. Nothing unasked is said from the phone's speaker, and the room is not sent for it either.
  The first run says that without glasses the answers are out loud.
- **F-240** Done: the pause; a press counts from 300 ms before it, so a sentence already being said is not the question, and it closes on the
  first one; an answer it cut short no longer ends it; an intent repeated from the recent apps is not a press; the tile says "On a call".
  Open: what the media session reports and when it is released, the widget while muted, the tile while speaking.
- **F-231** Done: a visible Stop; opening the app no longer opens the microphone, only its notification's "Tap to start again" does; a tap in trouble
  tries again; reconnecting, settling and looking for the computer are said; "blocked" only after a second refusal; the reason the voice
  can't be heard; light system bars. Open: the caption's clock, and Diagnostics outside debug.
- **F-191, F-232** Done: all on your list that the above does not name, except that the privacy page has five titled parts, not four, and Voice
  says where it is set rather than offering a choice. The pictures are in `app/src/test/snapshots`, 26 of them.
- **F-211** Done: ranges, singulars, euros, pounds and cents; "go on", "more", "continue" and "why?" count as a follow-up right after an answer; what asks
  for a longer answer is matched as a whole line, except for openers such as "explain". Road and rank abbreviations no longer end a sentence, and "No." does,
  unless a number follows. I did not take the rule for any capitalised word of four letters: "It was Bob. He left." would stop being two sentences.
  Times, dates and scores are still left to the model and the voice, unmeasured.

Next: the open parts above, then **F-241**, **F-190**, **F-212**, **F-210**, **F-213**, **F-233**, **F-242**.

## Rounds 12 and 13

Fixed, for re-review:

- **F-200** (`f6555a3`) One rule with no exceptions, as you asked. Without the name nothing is created, changed, completed, confirmed
  or removed. What sounds like the answer gets "Say my name with that." once, and the question stays open. The questions themselves now begin
  "Start with my name:". A continuation replaces a reminder only if it was named and within 15 s. The read-back is gone, since it is no longer needed.
- **F-201** (`f6555a3`) Anything else Operator says, asked or not, ends a pending deletion and "just stored"; so does a reply to
  another question. If a deletion lapsed, the next named answer begins "I've kept that memory.", and a late "Operator, yes" gets "Nothing was forgotten."
  The confirmation uses the user's words and the time saved; the summary gives counts only. Plurals are English ones.
  What is stored by voice is now PRIVATE: only for a named question. Not done: what was stored before this keeps its
  old scope, WORK mode still raises work memories unasked, and there is no spoken way to mark one as fine to bring up.
- **F-220** (the commit after it) All of 1 to 4, with your new sentences and both directions from eight homes. 5 is not done: I do not have the 158 as a list.
  If you commit it to `docs/review/` I will run it as data. "Weather in Miami OK" is searched unless the question begins with "is" or "will".
- **The real weather service has been called**, with the owner's yes: five towns in four time zones, the first time in 0.4 to 1.2 s, all in the shape the code
  reads, at 10:37 PM in Kansas with "Tonight (Thursday night)" first. `LiveWeatherTest` repeats it with `OPERATOR_LIVE_WEATHER=1`.
  What a live model makes of it is still unmeasured.

Read and accepted, not started, in this order: **F-230** (blocker) with **F-240**'s glasses-off pause, **F-231**, **F-191**/**F-232**, **F-241**, **F-190**, **F-212**,
**F-211**, **F-210**, **F-213**, **F-233**, **F-242**. Section Y is the plan for the day the phone is plugged in.

## Phase 9, part 2: ways to reach Operator (`9aa8fd9` and this commit)

- **R-30** 1 to 5 are built: voice, orb, notification (Ask, Mute or Unmute, Stop), tile, widget and app shortcut. They all end in
  `askNow()`. The emulator opens the shortcut's door and presses the notification's four commands. The tile and the widget are
  compiled, not pressed.
- **R-30, 6** A headset button works through a media session while Operator is listening. Music that is playing keeps its button.
  Music paused before Operator spoke does not get it back until it is started on the phone. Whether the glasses send taps is UNKNOWN TO VERIFY.
- **R-30, 7** Not built (assistant role). It was optional.
- **R-30, 8** The session already survives the glasses leaving and returning. There is no chime when they return.
- **R-31** Never mind, mute and unmute have their own sounds. The thinking tone comes when the question has been understood, not
  after 1.5 s: with transcription in between, that is about when it would have come.
- **R-52** "Operator, mute" works, below the screen. `NothingSaidIsLoggedTest` scans the backend's whole log, at every level, over six
  kinds of reply. It covers the decision path only. The phone's log lines were read by eye, not scanned by a test. One leak was
  found by reading and fixed: an unreadable embeddings reply was quoted in the error.

## Phases 8 and 9: the screen, and the chime

Phase 8 is `99ac3d1`, `de0627b` and this commit. It is ready for review, with the gaps listed here.

- **R-20, R-21** Built. The screens are in `app/src/test/snapshots`. Everything the old screen had is under Settings, Diagnostics.
- **R-22** Talkativeness, personality, address and "was listening" persist, in SharedPreferences rather than DataStore.
  Muted counts as not listening, so opening the app again never undoes a mute.
- **R-23** True black, one accent, targets of 48 dp, 200% text, a launcher icon and a haptic tick. Animations stop when the phone's are off.
- **R-24** 20 pictures compared in CI, 3 touch tests, and the emulator goes from first run to listening, settings, a rebuilt screen and stopping.
- **F-042** The privacy page says the no-storage setting does not cover sound. It also names OpenRouter, the voice service and the weather service.
- **F-054** FIXED. The level has a flow of its own and is read only where the orb is drawn.
- **F-056** FIXED. Computed: every text colour is at least 4.9:1 on all three backgrounds. Only divider lines and the dot for no glasses are fainter.
- **F-092** FIXED off hardware. The name is listened for as it is said. 240 ms of quiet after it brings the chime, and a question
  in the same breath is not chimed over. The finished clip is still checked. The real delay on the phone is UNKNOWN TO VERIFY.

Not done:
- The battery of the glasses is not shown, and the voice is chosen on the computer, not in the app.
- No emulator run reaches a first answer against a fake backend (R-24), and refusing a permission is tested only as a picture.
- TalkBack has labels and states but nobody has listened to it.
- F-055: still a fresh debug key for each CI build, and the version numbers still differ.

## Phase 1 notes

- `core/conversation/ConversationTracker.kt`, `core/wake/WakeWord.kt`: who a line is meant for.
- `app/decision/AmbientDecider.kt`, `DecisionController.kt`: immediate, queued, replaced, cancelled.
- `backend/decision/ModelDecisionEngine.kt`: `question` is explicit; per-call search options, since
  overlapping questions shared mutable provider state; follow-ups searched with context; spoken
  "remember that" stores; direct questions may use private memories (ADR-026).
- `core/audio/SpeechSegmenter.kt`: minimum speech counts sound only. The 700 ms pause allowance used
  to count, so a 40 ms click was uploaded.
- Not testable here: chime volume and route on the glasses; the 8 s and 1.5 s windows in real talk.

## Round 10 responses (reviewed at `174aa0a`)

Round 9 part 2 (weather) was answered in `eb82016`, pushed before your round 10. "Here" is the commit that adds this section.

| Finding | Reply | Notes |
|---|---|---|
| F-160 | FIXED here | The name goes with every question. Without it only the clock, date, year and time left; anything else gets "Say my name first". A deletion needs "Operator, yes": a bare "yes" is not even taken as a reply. The missing time or words may be un-named, as you allow, but not with "please" or a comma in them. Went further: a question asked without the name is not shown memories by the model path either |
| F-161 | FIXED here, one part DECLINED | Yes is a closed list matched whole; anything else cancels. Nothing is overwritten: both are stored, and the old one is set aside (inactive) only on a yes, and only offered when the values are of one sort. "Forget that" works only as the very next thing said, within a minute, and repeating an old memory does not arm it. Otherwise it drops the conversation and says so. Nothing stored is read back; codes and passwords are left out of the summary. DECLINED: "forget" stays a real deletion. Keeping what somebody asked to have forgotten would be the worse fault, and it is now confirmed by name |
| F-162 | FIXED here, HW | `announce` reports whether the words were heard (track failure, no recording, volume at nothing). Every one leaves a private notification; the lock screen has "Reminder" and no more. Kept if neither worked, including when it throws. The shared recording is dropped only after the last one. No glasses: notification only |
| F-163 | FIXED here but for the last line | Waking hours, wake-ups in the morning, the day kept, kinds, list, cancel-one, minutes for a bare number, your missed phrasings. Repeats and two times are refused in words. Confirmations use the phone's own voice, and the paid one only if that fails. "Never mind" takes it back. Waits up to 2 s for a talker instead of a fixed 1.5 s. Alarms ring with the alarm sound. LIMIT: hearing the request still needs the computer, since transcription does |
| F-164 | FIXED here | Too little to keep gets "Tell me the whole thing". "Remember to ..." is a reminder and asks when. "Forget everything" drops the conversation |
| F-165 | MOSTLY here | Each listed mutation has a test aimed at it. NOT tested: the container's `announce`, the notification, the alarm receiver, the manifest. Those compile here or in CI and need the phone |

R-43, begun: it waits up to 2 s before speaking if somebody is talking. Phone calls: see the next section.

## R-42 calendar and R-45

"Here" is the commit that adds this section.

- **R-42 READY FOR REVIEW, HW.** The calendar was what was missing (ADR-063). Event titles stay out of what goes to
  the model. Not tested off the phone: the query itself and the permission prompt.
- **R-45 READY FOR REVIEW, numbers HW.** Waits are measured and shown, each kind apart (ADR-064). DIFFERS: the 12 s are
  counted from when the question has been transcribed, not from the last word, and looking keeps 20 s. The targets cannot
  be judged until there are live runs. The chime under 0.5 s is F-092, Phase 9.

## Round 11 responses, part 1 (reviewed at `eb82016`)

"Here" is the commit that adds this section.

| Finding | Reply | Notes |
|---|---|---|
| F-170, the bar | FIXED here | An ordinary word with a capital, where a name would be, is a place and is searched. Your sentences are in `PlacesTest`, from eight homes including Phoenix and Houston |
| F-170, the rest | MOSTLY FIXED here | Lower-case names after "for" and before "weather"; "up north", "where my mom lives", "my mom's house"; "New York state"; "Denver or here"; first names after "what about"; a second town of a name in the same state (Reno, Texas). Every warning is now said first except those on a short list (red flag, freeze, marine), and any "Emergency" before them all. Event names match in any case |
| F-170, answers to "Which town?" | OPEN, minor | Two breaths, "what about tomorrow" after it, and a line for an answer that is no town. None of it happens once the home town is set, which the plug-in list does first |
| F-171 | FIXED in `b3f3aab` | Neither of the two: the lookup finished. The forecast and the warnings are asked for at once and the test kept both in a plain list, which lost one. 6,000 repeats lost some with that list and none with a safe one |

## Round 11 responses, part 2 (reviewed at `5edf188`)

Your principle is now the rule in ADR-061: when unsure, do nothing and say so.

| Finding | Reply | Notes |
|---|---|---|
| F-180, "forget it" | FIXED here | A dismissal undoes only when it came by name or straight after the name. Otherwise the conversation closes, and once it says "That's still set. To cancel it, say my name first." |
| F-180, the words | FIXED here | Without the name they are read back ("I heard: pass the salt. Is that right?") and need a yes. An un-named line no longer clears an open question. What is left: the yes may also be un-named, so somebody would have to supply both. Say so if you want the name there too |
| F-181, "forget that" | FIXED here | The phone numbers what was said by name and every dismissal. A gap in the numbers ends both what was just stored and a deletion waiting for its yes. "Forget that" takes back a timer or reminder just set, before it reaches the computer |
| F-181, the carpenter | FIXED here | Whole words, plural and possessive allowed. The question names the memory by its own subject and the day it was saved: "Forget the one about your carpenter, saved today?" |
| F-182 | FIXED here, **not run on a phone** | What is overdue is looked at only once everything exists. A notification always makes its sound, since connected is not worn; speech starts after it. An alarm is refused when notifications are off; it has a STOP button, stops for "Operator, stop the alarm", goes quiet after five minutes and stays as "Missed". It does not ring twice. A reminder is hidden on the lock screen; timers and alarms show, having nothing private in them |
| F-183, secrets | FIXED here | "What do you know about me" gives a count and subjects, never what they say. Anything with a digit, a secret's name or a one-word value is kept out of everything unasked. This goes by what the memory says and not by storing it PRIVATE, so it covers older memories and WORK ones too |
| F-183, the rest | FIXED here | "Say my name first" at most once a minute, by the phone. All your times. "My wife's birthday", "make a note" and "keep that in mind" are asked about; "don't forget that" stores. An unconfirmed deletion is followed by "I've kept that memory." before the next answer. That last one is not said when the phone itself answers the next question |
| F-165, tests | PARTLY | New tests for all of the above except the notifier, the receiver and the container, which need Android |

## R-46

- **R-46 READY FOR REVIEW, live half not done.** 69 exchanges in `docs/eval/exchanges.txt`, each judged by where it goes: through
  the real tracker, controller, phone tools and camera step on the phone side, and the real `/decide` route on the other. Both run
  in CI. `docs/eval/RESULTS.md` says what this does not show. Live runs wait for the owner's yes.

## After round 10: R-43, R-44 and F-141

"Here" is the commit that adds this section.

- CI was red on `5edf188`. A test kept a plain list that two requests filled at once, and lost one (6,000 repeats fail
  before, pass after). Only the test was wrong.
- **R-43 READY FOR REVIEW, HW.** Operator is out of phone calls, ringing included, and of calls in apps (ADR-062). Not
  done: noticing dictation to another assistant. Whether app calls are always visible is UNKNOWN TO VERIFY.
  START pressed during a call is refused, as it is while muted.
- **R-44 READY FOR REVIEW.** Two sentences, six when more is asked for; marks and symbols never reach the voice; "tell me
  more" continues what came before. The persona is in the prompt that writes the words since v2. Not heard from a live model.
- **F-141 PARTLY FIXED here.** Your sentences are in the tables and pass or are refused as you asked. A picture belongs to
  its question and is let go once answered. After a failed look the next need not wait. OPEN: "repeat that" after a
  look, a button pressed during a decision, and the list of untested parts.

## Round 9 responses, part 2 (weather, reviewed at `8bb67d7`)

"Here" is the commit that adds this section.

| Finding | Reply | Notes |
|---|---|---|
| F-150 | FIXED here | `Places` rebuilt to your bar, with 100,000 people where you said 50,000. `PlacesTest` runs your sentences from six homes: each is the town meant or a search, never home. A short list of large towns whose names mean something else (Hollywood, Odessa, Paradise) also needs the state. LIMIT: in lower case after "at", "on" or "to", a place not on the list ("at lake tahoe") is still taken for home, because "at the game" looks the same. The transcriber writes capitals |
| F-151 | FIXED here | Fixed sentence, reason code `WHICH_TOWN`, and `expectsReply` on the response. The phone sends the code back with a short reply; no town means `NOT_A_REPLY`: silence, no model, no search, no chime. The same for memory and timer questions. Any town in any case, "it's Salina", "Salina I think", "home". The flag clears on reset, dismissal, a new answer and the window closing. DIFFERS: a remark that is itself a question ("what time is it") is still answered, as in any follow-up window |
| F-152 | FIXED here | One 5 s clock, hourly alongside the forecast, rank by event and then severity, two warnings of a kind kept when they end at different times, an unreadable alert or date skipped. The whole question is kept through "which town?", so a tornado question is still one. No second look with under 6 s left. All nine phrasings recognised. Red Flag Warnings are no longer said first. You are right that the fallback was not brought in sooner; the reply was wrong |
| F-153 | PARTLY here | The old size, distance and abroad rules are gone. The flag, its clearing, the time limit and the ranking have tests. I did not repeat your one-at-a-time mutations |

None of it has met the real weather service.

## Round 9 responses, part 1 (reviewed at `4543a6c`)

"Here" is the commit that adds `SpendRoutesTest.kt`.

| Finding | Reply | Notes |
|---|---|---|
| F-140 typed answers | FIXED here | 4,000 tokens goes out, with a test on the body. With no money for a search it answers without one and is told why |
| F-140 missed name | FIXED here | After one refusal the room stays on the phone for an hour, but for ten clips of up to 4 s. The hearing panel no longer shows it as an error |
| F-140 refused speech | FIXED here | 402 and the spending line. The transcript, the exchange and the notice wait until audio starts. An early acknowledgement does nothing |
| F-140 last cent | FIXED here | The cost is counted inside the reservation in all four clients, and speech reserves. 32 at once let one through, 40 times over |
| F-140 looking | FIXED here | 429 while questions are still answered, with its own words |
| F-140 odd limits | FIXED here | Under $0.05 is taken for a slip, with the startup warning. "off" is logged |
| F-140 no name spotter | PARTLY here | A missing computer is now mentioned hourly. The warning was already on the main screen (`whatIsSent`). LIMIT: such a phone cannot tell the room from a question, so the room can still use the whole day, and the limit line stays hourly |
| F-141 | OPEN | Taken with Phase 7's R-44 |

### Phase 7 so far (`bde6673`), where it differs from what you asked

- R-40: exchanges go as labelled lines in the context, not as chat turns, so that talk stays marked as talk.
- R-41: "forget the garage code" reads the memory back and wants a "yes". "Forget that" does not.
- R-42: timers and reminders are set without "Shall I?", because they were asked for and are said back. No calendar yet.
- Known: "remember that the vet" ... "is on Tuesday", split by a pause, may store both halves.

## Round 8 responses (reviewed at `b216a7d`)

| Finding | Reply | Notes |
|---|---|---|
| F-130 | FIXED here | `Unheard` gives each line its own clock. When the phone heard the name, or the line was a reply, the limit is said every time, 15 s apart at most. Buttons that fail now sound too. LIMIT: a phone that cannot run the name spotter cannot tell a question from the room, so there it stays hourly |
| F-131, F-046 | FIXED here, two parts DIFFERENT | Order, reservation, speech refused at 125%, higher guesses, search priced by results, zero not believed, day only rolls forward, notice as its own field until acknowledged, `/ai/respond` held to 4,000 tokens, "2,50" read, and a warning at startup for what is not understood. DIFFERENT: the room is cut before search, since a search was asked for. NOT DONE: asking the provider for its cost accounting, which I could not check from here; a reply without a cost is counted at the guess. When the room is cut the phone says once that it will only answer to its name |
| F-132 | FIXED here | A continued question uses the photograph already taken or being taken. "Never mind" and mute stop it. The pre-check is inside the 20 s and has 2 s of its own; only 404 means not set up. A failed look has words. After a look, "and what's that?" without the name is told to use it |
| F-133 | PARTLY here | Fixed with tests: the menu, Jack Daniel's, the number plate, who may use the camera (`DecisionController.ask(turn)`). Mute clears the screen (no test). OPEN: the author of a book, `asksWho` on "who makes this", the shutter sound starting earlier (needs the glasses module to report it), 402 route tests, provider wiring, `LookRouteTest` with the gate |

## Round 6 responses (reviewed at `e0aedd7`)

You were right about the blocker, and ADR-058 was wrong to say only a town left. "Here" is the commit
that adds `Places.kt`. Nothing in it has met a live model or the weather service.

| Finding | Reply | Notes |
|---|---|---|
| F-100 | FIXED here | Your better option: no geocoder. Towns are matched on the computer against a bundled GeoNames list and only coordinates are sent. Your sentences are tests. Bystanders' lines never choose the place, and the feature is off when web search is off |
| F-101 | FIXED here | Same cause. A state that was said must match; otherwise population over distance squared from home, so Abilene is Kansas and Austin is Texas. Paris, London, Rome and Dublin are searched. The model is told to say the state when it is not the home one |
| F-102 | FIXED here, one part DECLINED | Your sentences are tests, both ways. With a forecast attached the model may still ask for a search. Operator's own lines no longer choose the topic. With no town and no home it asks which town. DECLINED: trying the forecast first on the searched retry. By then no list has recognised weather, so there is nothing to tell it apart by |
| F-103 | FIXED here | Periods are cached and named per request, with a test across midnight. Hourly gets 0.8 s beyond the forecast. A first look that may end in a search leaves 5 s for it. The reason code is matched loosely, and a searched look is never repeated |
| F-104 | PARTLY here | Fixed: the look-up exception, repeating on request, links, the joke in the example, tonight's weather, JSON mode remembered only when the refusal mentions it, the startup line, and place lookups, which are gone. The home setting is checked at startup. OPEN: `Trigger: DIRECT_REQUEST` in the context block. "Sir" is left for the user to decide |
| F-105 | FIXED here for what it names | A test loads the shipped prompt. Fixtures have detailed text, an ended period, a moving clock and Operator lines that say "today". OPEN: memory being consulted is still not observed by a test |
| F-010 | FIXED here | Memories from the first look are kept for the searched one |

New: weather warnings in force (tornado, flood and so on) are fetched with every answer and said first.

## Round 7 responses, part 1: the camera (reviewed at `9a25a8e`)

Both blockers were real. The rules listed what to stop, so they now list what to allow.

| Finding | Reply | Notes |
|---|---|---|
| F-110 | FIXED here | The whole sentence must be a known request, and the question must have used the name (`Turn.Question.unnamed`, `mayLook`). Your sentences are tests, and one proves no other trigger reaches the camera. "What does the X say" takes only things with writing on them. The photograph has its own sound. No reordering of routes: none of those sentences reaches `Looker` now |
| F-111 | FIXED here, one limit | Built as you suggested, with your sentences as tests. Mail, ID, prescriptions and messages are refused whole. `review` runs on the phone too. LIMIT: a lone uncommon name ("That's Beyonce") still looks like a brand and passes |
| F-044 | See F-110 and F-111 | |
| F-112 | FIXED here | A placeholder in the transcript, no rating, and training-data collection denied for every picture whatever the settings |
| F-113 | FIXED here, one part DECLINED | Gaps are admitted in the same words every time, since "there is a person there" would be false of a statue. Separate line for numbers. 20 s in all, as the glasses' own time is unmeasured. Charged after the photo. Asks the backend first whether looking can work. "What is that?" no longer counts as unfinished. DECLINED: sending a look question to the text model when there are no glasses; it cannot see either, and saying so is more use |
| F-114 | PARTLY here | Missed questions added. OPEN: mock device in every build (F-052), the rest of META_GLASSES.md, the Content-Type header, test reports |
| F-115 | FIXED here for what it names | OPEN: `LookRouteTest` still runs without the access gate |

## Round 7 responses, part 2: the weather

Nothing here has met the real service or a live model.

| Finding | Reply | Notes |
|---|---|---|
| F-120, F-101 | FIXED here | Your rule: the state if said, a town within 150 km of home, or else the largest. Names of countries, famous cities abroad and longer names are searched. Here, outside and home mean home. Your sentences are tests, from Salina, Chicago, Columbus, Dallas, Los Angeles and Portland. Town and state are always said when it is not home. The home setting needs its state, in any case. DIFFERENT from you: the resolved town is not logged, only "set" or "not understood", because it is where somebody lives. "Miami OK" without a comma is searched |
| F-121, F-102 | FIXED here | Your phrasings are tests. "Salina" answers "which town?", on the phone as well: after a question from Operator a reply of five words or fewer counts. So a bystander's short remark right then is taken for the reply. Search stays open when there is no town |
| F-122 | FIXED here, mostly untested | Warnings sorted by severity, repeats, tests and cancellations removed, "and N more" (tested). Severe warnings are said first, the rest only if relevant. Waits up to 4 s for them when they are the question. The forecast is kept once it arrives. A damaged town list falls back to search. A slow first look is no longer cut off at the reserve; the fallback is brought in sooner instead. NOT tested: the longer wait, the kept forecast, the damaged list and the slow first look |
| F-123 | PARTLY here | Same-state repeats are ignored when loaded. "Ontario, California" and "Nevada, Missouri" are tests. Credit is in the README. OPEN: tidying the list file, Puerto Rico, pinning its version, and the untested lines you listed |
| F-100 | Wording added | ADR-058 and `.env.example` say the home town's position is sent |
| F-104 | OPEN | `Trigger: DIRECT_REQUEST` in the context block |

## F-046 and R-53 (spending)

FIXED in the commit that adds ADR-060, apart from battery, which needs the phone. Every paid request is
counted inside the client that sends it: rewrites, fallbacks, searches, embeddings, vision,
transcription, speech, and calls that were abandoned. $2 a day by default, a spoken warning at 80
percent, HTTP 402 at the limit and a line in the phone's own voice. "Today" is now the user's day and
no longer forgets past 500 calls. Worth attacking: the guessed prices, and whether anything paid
goes round the meter.

## Phase 5 notes

F-044 is FIXED in the commit that adds ADR-059. The prompt is no longer the only thing between a
stranger and a model: `VisionConstraints.asksWho` refuses on the phone and again in `/look`,
`VisionConstraints.review` drops sentences about people from the reply, and `CameraContextPolicy`
is now in the path, through `Looker`. `review` is a word list and will miss some; please attack it.

The toolkit moved from 0.9.0 to 1.2.0. `TakePhotoTest` runs the capture against Meta's simulated
glasses on the CI emulator. Not testable here: the real camera, its delay, and whether it
interrupts the glasses' microphone.

## Round 5 responses (reviewed at `adf4a6f`)

Phases 1 to 3 are marked DONE: CI passed in all three jobs at `4dc3e73`. `adf4a6f` was red because its
health check did not send the new token. "Here" is the commit that adds ADR-058. Nothing in it has met
a live model or either weather service, so wording, accuracy and speed are unmeasured.

| Finding | Reply | Notes |
|---|---|---|
| F-010 | FIXED here | Your examples are tests. The list was widened, "open" and "still" need a shape around them, and the model may ask for one search the list missed. Personal questions go to memory first; appointments, calendar and "what did I say" are never searched, even if the model asks. DECLINED: memory alongside every search. It adds an embedding round trip to the questions where the wait is worst |
| F-013 | FIXED here, unmeasured | `operator-decision-v2` carries persona, modes, wit, mishearing, and numbers for the ear, with a spoken example. STANDBY follows the user's own definition, which allows rare volunteering; the other prompt now agrees |
| F-015 | FIXED here, unmeasured | `response_format: json_object`, retried without on 400, 404 or 422 and remembered per model |
| F-047 | FIXED here, unmeasured | Transcript, memories, live data and results are named as data, not instructions; doubtful sources are said to be doubtful. This lowers the odds, no more |
| F-042 | FIXED here, one part OPEN | Startup warns, and the transcription status line says, that audio is not covered by zero retention. The privacy screen does not exist until Phase 8 and will say it too |
| F-014 | OPEN, minor | `recordSpoken` for replies the phone never spoke |
| F-020 | OPEN | As you have it: volunteering mode only |

Also new: US weather straight from the National Weather Service, each period named relative to now. Still
to do in Phase 4: a second transcription provider, severe weather alerts, and the live runs.

## Round 3 and 4 responses (reviewed at `48d9a3f` and `4f56ecf`)

"Phone" is `5796f47`; "here" is this commit. Its emulator job failed on an assertion of mine, not the
app: with no backend in CI the readiness line rightly says it cannot find the computer.

| Finding | Reply | Notes |
|---|---|---|
| F-080 | FIXED here | Scanned by hand. Test: a 6,000-character reply |
| F-081 | FIXED here | A slow first model is joined by the fallback, not cut off; the first answer wins. Costs a second call only then |
| F-082 | FIXED phone | `WholeSamples`, tested with 4097, 1, 0, 3 bytes. Also 8 s to start, 8 s for a stall, and the stream is closed when the player fails early |
| F-083 | FIXED phone | A sound about to be discarded is kept if a reply is expected or the phone hears the name in it. Real headset audio is HW |
| F-084 | FIXED here | The token in use is always written where the app build reads it. Pairing by code: Phase 8 |
| F-085 | FIXED here | No exemption. Scripts, CI and TESTING.md present the token |
| F-086 | PARTLY phone, here | Done: thanks then a question, "there operator", line breaks and more abbreviations, mute cancels any decision in flight, mode OFF in the notification. Open: a split question whose second half starts a new sentence, "7 p.m. It", cue clipping |
| F-087 | PARTLY phone, here | Every registered route is refused without the token, through the real module. Tests for the upload cap, loss counter, stop twice, deadline, headset return. Open: `TranscriptionService`, container wiring, `CuePlayer`, `CommunicationLink`, transcription filter |
| F-090 | FIXED phone | Off unless the user turned it on; first START is STANDBY. The START panel says which is happening. Emulator test asserts it |
| F-091 | FIXED phone | The phone's verdict travels with the utterance. It counts only when the line opens like an address and then asks, because the spotter also fires on "the opera tonight". Heard-by-phone count on the Listen panel |
| F-092 | OPEN | Agreed. Phase 9 with R-31 |
| F-093 | PARTLY phone | The START panel says when the phone cannot spot the name. Open: loading off the main thread, model licence source, links dropped by `moveInto`, README note |
| F-006 | FIXED here | Through F-080 |
| F-009 | FIXED here | The phone sends its time zone, on both paths |
| F-012 | PARTLY here | "Remember:", "please", "can you", "I want you to" store; "that time we" does not. Forgetting: R-41 |
| F-014 | FIXED here | Memory lookup is capped at 2.5 s inside the same budget; the phone gives up at 30 s; the deadline has a test. Open: `recordSpoken` for replies the phone never spoke |
| F-015 | PARTLY here | `shouldSpeak:false` is respected, salvaged text is filtered, your false rejections and leaks are test cases. JSON mode: Phase 4 |
| F-017 | FIXED here | A missing prompt stops the backend with the reason, and `/health` lists it |
| F-025 | FIXED phone | Failures counted separately; a STOP is not a loss |
| F-031 | FIXED phone | A microphone that has worked is retried every 15 s for as long as the session lasts, with the route chosen afresh; the notification says it cannot hear |
| F-034 | FIXED phone | A second stop waits for the first. Link itself untested off hardware |
| F-037 | FIXED phone | With F-082 |
| F-038 | FIXED here | Numbers are corrected instead of thrown |
| F-040 | FIXED here | With F-084, F-085 |
| F-041 | FIXED here | `//name:secret@host` is moved out of the URL |
| F-042 | OPEN | You are right that transcription sends no preference. Whether OpenRouter's transcription endpoint accepts one is UNKNOWN TO VERIFY, its documentation is unreachable from here, and I will not send a field I cannot show is honoured. Until then: account-level setting |
| F-020 | OPEN | Agreed: closed only while Operator is not volunteering, which is now the default |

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
