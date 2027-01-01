# Plug-in day results

Rows are the numbers in [PLUG_IN_DAY.md](PLUG_IN_DAY.md). "Owner" means the owner said so afterwards, from memory; nobody was
watching the phone's screen or log. "Log" means the backend's own record.

## 2027-01-01, first session (about 20 minutes, glasses on, home Wi-Fi, phone unplugged)

Build: `aa71fe6`, app 1.0.0-rc1 installed over the September install (not uninstalled). Phone SM-S948U, Android 17.
Backend on the owner's PC, no Docker, so memories are in `.operator-memory.json`. `OPERATOR_HOME_LOCATION` set.

Getting there: the first `start-operator.ps1` sat for 15 minutes on one stalled download (a 60 MB build dependency at about
40 KB/s, while the same server gave 11 MB/s on a new connection). Stopping and starting it again finished in under two minutes.
`:app:installDebug` then took 4 minutes. The phone reached the PC on 8080 without typing the address.

### Log, for the whole session

- 47 transcriptions, 29 decisions, 28 spoken answers, 1 memory search. **No failed call.**
- Average time: transcription 1.0 s (one took 4.3 s), decision 1.9 s, speech 0.2 s.
- **Spend: $0.67 of the $2.00 daily limit in 20 minutes, and $0.59 of it is the estimate for speech** (1,976 characters). That is
  about $0.30 per 1,000 characters, which looks far too high for the model in use. At this rate the limit stops answers within
  the hour of ordinary use. To look at before the next session: is the estimate wrong, or the price.
  **Answer, same day:** the estimate. ElevenLabs sends no price, so each character was counted at a fixed $0.0003. The owner's
  OpenRouter balance went down by about 8 cents, which matches everything but speech. Lowered to $0.0001, still about double
  the prices seen for the Flash model (third-party pages, not ElevenLabs' own). What was already counted today stays counted.
- Token counts are recorded as 0 for every model call.

### Rows

| # | Result | Source | Notes |
|---|---|---|---|
| 1 | Probably passed | Owner, unsure | It went on to answer, which it cannot do while it shows "On a call". The screen was not looked at |
| 2 | Probably passed | Owner | Glasses only. Not tried with another headset or with none |
| 3 | Passed | Owner | Not counted, not timed, and not tried with a television on. "Operator" alone, without "Hey", also woke it |
| 4 | Passed | Owner | Weather was right |
| 5 | Passed | Owner | Question, then a follow-up without the name: both answered |
| 6 | Probably passed | Owner | "Pretty sure" a ten-second question was asked and answered. IGNORED AS NOISE was not read |
| 7 | Reported done | Owner | UTTERANCES was not read before and after, so this is not measured |
| 9 | Passed, first half | Owner | Screen off, phone in a pocket: answered. The ten-minute wait was not done |
| 12 | Not done | | |
| 14 | Not done | | Asked whether it would remember something and it said yes. Nothing was given to remember |
| 18 | Not done | | |
| 25 | Not done | | |

Nothing failed. Nothing here was counted or timed, so rows 3, 7 and 25 still need a proper run.

### Not yet tried

8, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26 (needs AWAY_FROM_HOME), 27 to 34, the second halves of 2, 3
and 9, and the hour of ordinary use.
