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
| Matching: teach, match, forget, store | `core/.../voice/VoicePrints.kt`, 12 tests | Built |
| The model on the phone | `app/.../voice/OnDeviceVoiceEmbedder.kt`; fetched by the build at a pinned checksum | Built, never run on a phone |
| Teaching the owner's voice, and "You" on the screen | | Not built |
| "Operator, this is Dana", "forget Dana's voice", the list in Settings | | Not built |
| Labels in what the model is given | | Not built, and not before there are numbers from the real glasses |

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

The bar is 0.60 and clips under two seconds are not judged. It is set so that a stranger is not taken for somebody known; the
price is that a known voice is often "Someone", most of all in a short line. At 0.55 a known voice is missed less (0.75% at 4 s)
and a stranger is taken for a given voice in 0.04% to 0.8% of clips.

What these numbers are not:
- Read speech from a good microphone, not talk in a room through the glasses. **UNKNOWN TO VERIFY on the hardware**, indoors and
  outdoors, and against a television.
- Measured with sherpa-onnx 2.0.4 for Python; the phone runs 1.13.8 with the same model file. That the two give the same
  numbers for the same sound is assumed, not checked.
- With several voices taught, a clip is also dropped when the best two are within 0.05 of each other. That rule is tested in
  `VoicePrintsTest` and not in the table.
