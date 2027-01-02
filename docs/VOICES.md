# Knowing who is speaking (R-60)

Asked for by the owner, and confirmed by them on 2027-01-01 ("On the knowing who is speaking, yes, build it").

## The rules

- A voiceprint is biometric data. One is made only when the owner asks, one person at a time, never in the background, and never
  for anyone the owner has not named.
- It never leaves the phone: made on the phone, kept on the phone, not sent to the computer, a model or any provider, and not in
  logs. Only a label ("You", "Dana") may travel.
- A label is a guess. Below the bar the line stays "Someone". A voice match adds confidence and never replaces Operator's name:
  nothing that needs the name today may be done on a voice alone.
- Removing the app removes every voice. The app is not backed up (`allowBackup="false"`).

## What is built

| Part | Where | State |
|---|---|---|
| Matching: teach, match, forget, store | `core/.../voice/VoicePrints.kt` | Built, tested |
| The model on the phone | `app/.../voice/OnDeviceVoiceEmbedder.kt`; fetched by the build at a pinned checksum | Built, **never run on a phone** |
| Teaching the owner's voice | Settings, Voices: three sentences read aloud while Operator is listening (`VoiceTeacher`) | Built, never tried on a phone |
| "You" beside a line | Diagnostics only (the transcript, and a VOICES KNOWN count) | Built |
| Where voices are kept | `app/.../voice/VoiceStore.kt`: the no-backup directory, AES-GCM under a key in the phone's keystore | Built; the keystore half cannot be run off a phone |
| "Operator, this is Dana", "forget Dana's voice", more than the owner in Settings, saying aloud what was done | | Not built |
| Labels in what the model is given | | Not built, and not before there are numbers from the real glasses |

How it is held to the rules:
- A lesson starts only from the button in Settings, ends after three clips, when the sheet closes, or on a timer after two minutes, and
  what is said during it is kept on the phone (`Admission.KEEP`), not sent to be written down.
- Only what would be sent anyway is judged, and only once a voice has been taught. Until then the model is not even loaded.
- The label is its own field (`TranscriptEntry.voice`). What the computer is given still says "Someone", and whether a line was
  named is decided exactly as before.
- "You" can be taught only by the owner's own button. A person's name must be letters, at most 30, and not You, Me, Someone or
  Operator, so a name cannot pass itself off as somebody else's line.
- Exactly three clips teach a voice; a voice that sounds like one already known is refused, and says whose; eight voices at most.
- Voices made by another model are not read.

## The model

3D-Speaker's CAM++, trained on VoxCeleb, as published by sherpa-onnx
(`3dspeaker_speech_campplus_sv_en_voxceleb_16k.onnx`, 29.6 MB, which is what it adds to the app). It runs through the
sherpa-onnx library the app already ships for the name spotter. Its licence and that of its training data are UNKNOWN TO VERIFY
before anything is published; nothing is published today.

## How well it tells voices apart

Measured on this project's PC with `scripts/measure-voices.py`, on LibriSpeech test-clean: 40 real people reading aloud. Each is
taught from three clips, as the owner will be, and every other clip of every speaker is tried against every taught voice. The
second pair of rows cuts the sound to a telephone's band, as a poor Bluetooth link does.

| Clips | Band | Own voice not known, bar 0.60 | A stranger taken for a given voice, bar 0.60 | Trials (own / stranger) |
|---|---|---|---|---|
| 4 s | full | 1.89% | 0 of 10,335 | 265 / 10,335 |
| 4 s | telephone | 6.79% | 0.203% | 265 / 10,335 |
| 2 s | full | 22.78% | 0 of 14,040 | 360 / 14,040 |
| 2 s | telephone | 48.61% | 0.021% | 360 / 14,040 |

The bar is 0.60 and clips under three seconds are not judged: a clip carries about a second of quiet around the speech, so that
is about two seconds of talking, the third row. It is set so that a stranger is not taken for somebody known; the
price is that a known voice is often "Someone", most of all in a short line. At 0.55 a known voice is missed less (0.75% at 4 s)
and a stranger is taken for a given voice in 0.04% to 0.8% of clips.

What these numbers are not:
- Per pair: one clip against one taught voice. With N voices known, a stranger is taken for *somebody* about N times as often.
- Forty adult readers, each in one sitting, and the bar was chosen on the same data it is reported on.
- No check that a voice is live: a recording of the owner is "You". One more reason a match does nothing by itself.
- Read speech from a good microphone, not talk in a room through the glasses. **UNKNOWN TO VERIFY on the hardware**, indoors and
  outdoors, and against a television.
- Measured with sherpa-onnx 2.0.4 for Python; the phone runs 1.13.8 with the same model file. That the two give the same
  numbers for the same sound is assumed, not checked.
- With several voices taught, a clip is also dropped when the best two are within 0.05 of each other. That rule is tested in
  `VoicePrintsTest` and not in the table.
