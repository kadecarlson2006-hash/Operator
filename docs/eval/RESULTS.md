# Results of the scripted exchanges

The exchanges and what should happen are in [exchanges.txt](exchanges.txt). Both halves run on every push and
fail the build if one goes anywhere else, so this table changes only when exchanges are added. It is counted from that file, and
is true only of a commit whose build passed.

| Area | Exchanges | Right on the phone | Reach the computer | Right there |
|---|---|---|---|---|
| question | 17 | 17 | 12 | 12 |
| follow-up | 15 | 15 | 10 | 10 |
| current | 6 | 6 | 6 | 6 |
| weather | 9 | 9 | 9 | 9 |
| memory | 17 | 17 | 15 | 15 |
| phone | 12 | 12 | 1 | 1 |
| camera | 4 | 4 | 1 | 1 |
| room | 16 | 16 | 0 | 0 |
| misheard | 6 | 6 | 6 | 6 |
| **All** | **102** | **102** | **60** | **60** |

Of the answers that come from a model, every one was also cut to two sentences (six when more was asked for) with no marks in
it, from a recorded reply of seven sentences full of them.

On the phone, the whole outcome is compared: the question as sent, whether it was sent as said by name, how many earlier lines went
with it, the timers and reminders there are afterwards, and the photos taken.

**What this does not show.** The model, the search, the forecast, the glasses and the transcription are recorded or made up. It shows
that each question goes to the right place and that the room gets silence. It does not show that a live
answer is true, heard, or quick. Live runs: none yet.

Found by writing it: "the whether" for "the weather" went to a search and not to the forecast (fixed).
