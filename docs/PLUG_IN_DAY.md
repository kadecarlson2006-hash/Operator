# Plug-in day

One page, in order. Stop at the first thing that fails and write down what you saw; what comes after it usually depends on it.
Nothing here has been seen to work on the phone and glasses since September 25, 2026. That is what the day is for.

This is a test build, and it works on your home Wi-Fi only until you have done [AWAY_FROM_HOME.md](AWAY_FROM_HOME.md), which can wait for another day. Questions cost a little money, up to the daily limit in `.env`.

## Before you plug in (on the PC)

1. Get the latest version: `cd C:\Users\Vector\Operator; git pull`
2. In `.env`, set `OPERATOR_HOME_LOCATION=` to your town and state, such as `Salina, Kansas`. Then "what's the weather" needs no place.
3. Start the computer's half: `.\start-operator.ps1`. Leave that window open. **Do this before building the app:** the first start
   makes the key that pairs the phone.

## Install

4. Plug the phone in, and allow USB debugging if it asks.
5. In a second window: `cd C:\Users\Vector\Operator; .\gradlew.bat :app:installDebug`
6. Glasses on and connected to the phone. Open Operator and follow its three steps. Allow the microphone, nearby devices and
   notifications. It ends with "Say Hey Operator, can you hear me?"

If it says the phone is not paired, do 3 and then 5 again. If it can't find the computer, type the address that the window from 3
shows; Windows Firewall must allow Java on private networks.

## Does it work (about an hour)

The numbers below are under Settings, Diagnostics.

| # | Do this | It works when |
|---|---|---|
| 1 | Start it with the glasses on, and wait ten seconds | The screen does not show "On a call. I'll be back after it." If it does, stop here: nothing else can work until that is fixed |
| 2 | Look at ACTUAL INPUT. Then with another headset, then with none | It names what you are wearing |
| 3 | Say "Hey Operator" ten times, in a quiet room, then ten with a television on | A chime each time. Write down how many, and how long it takes |
| 4 | "Hey Operator, what's the weather today" in one breath | The first word is not lost, the town and the day are right |
| 5 | "Hey Operator", pause, "who do the Chiefs play next?" Then "and after that?" without the name | Both are answered |
| 6 | Ask something that takes ten seconds to say | It is answered. IGNORED AS NOISE does not go up (it is only listed once it is above zero) |
| 7 | Say nothing for thirty seconds, and have the phone buzz | UTTERANCES does not go up |
| 8 | Talk to somebody else right after an answer: "can you pass the salt, Dana" | It says nothing. This one is the model's judgement: try it five times and write down how many it answered |
| 9 | Screen off, phone in a pocket, ask again. Then again after ten minutes | Both are answered |
| 10 | Tap the temple: while idle, while it speaks, with music playing, with music paused | Write down what each does |
| 11 | Take the glasses off and put them back on, once between questions and once during an answer | It waits while they are off, says nothing out loud, and works after without touching the phone |
| 12 | "Operator, remind me in two minutes to stretch", once with the glasses on and once off | On: in your ear. Off: a notification only |
| 13 | "Operator, set an alarm for" a few minutes from now, screen off. When it rings: "Operator, stop" | Loud enough to wake you, and it stops |
| 14 | "Operator, remember that the gate sticks", "Operator, forget that", "Operator, yes" | It asks before forgetting |
| 15 | Make a call, and then one in an app such as WhatsApp | It is silent during both, and answers afterwards |
| 16 | Mute and unmute from the notification on the lock screen. Then, muted and with music playing, pause it with the headset button. Then, muted, take the earbuds out and in, or connect to the car | Each has its own sound. After the headset and the car it is still muted |
| 17 | "Hey Meta, what time is it", then "Hey Operator, what time is it" | Operator still hears you, or says that it can't |
| 18 | "Operator, what's on my calendar?" Allow it in the app when asked, and ask again | It matches your calendar |
| 19 | Press "Stop listening" in the middle of an answer, and again while it reads your calendar | It stops at once |
| 20 | Start a voice recorder, or the phone's video camera, while Operator listens. Then close it | The screen shows that another app has the microphone, and comes back afterwards |
| 21 | Have somebody say "the operator said so" or "smooth operator", and then "set a timer for ten minutes" | No timer is set. It says "I didn't catch my name" each time a real request follows |
| 22 | Ask from the notification on the lock screen, from the quick-settings tile, and from the widget | Each one is answered |
| 23 | "Operator, remind me at five to call Dana", then "Operator, never mind". Then set it again, ask "Operator, who wrote Moby Dick?", and say "Operator, cancel it" | The first is cancelled at once. The second time it asks first |
| 24 | "Operator, what's on my calendar?" once more, and listen to the voice | It is the phone's own voice and not the usual one. Write down how it sounds |
| 25 | "Hey Operator", wait for the chime, then "weather tomorrow". Ten times | Write down how many are answered, how many get "I didn't catch my name", and how many only a falling tone. In a place that is never quiet (a cafe, a car) a question may come up to 20 seconds late, and the chime may not sound: that is known |
| 26 | Only after `AWAY_FROM_HOME.md`: Wi-Fi off, mobile data on, "Hey Operator, what time is it in Tokyo?" Then Tailscale off on the phone, and again | It is answered, and how long it took. Then it says, aloud and on the screen, that Tailscale may be off |
| 27 | Press START during a call, and then hang up | It starts listening by itself, with a tone |
| 28 | Ask something and take a call before the answer. Then hang up | A tone at both ends, and "I dropped your question when the call came in." |
| 29 | Airplane mode on: "Operator, what's on my calendar?" | It is still read to you |
| 30 | Mute, then press the temple once. If nothing happens, twice | It unmutes, with the rising tone. Write down whether it took one press or two |
| 31 | Turn off the phone's microphone in quick settings while Operator listens | Write down what the screen shows and what you hear |
| 32 | Ask something it has to search for. If it says "Still looking.", say "Operator, never mind" | It stops. Write down if it does not |
| 33 | Walk out of range for a moment during an answer, and come back | The answer is said once more, in the glasses |
| 34 | Refuse the microphone at first, and then allow it in the phone's settings. Later, force-stop the app while it listens, and open it again | It works without being installed again. After the force-stop it offers to start, and does not listen by itself |

## The camera (only if the app was built with Meta's toolkit)

The normal build leaves it out; `docs/META_GLASSES.md` says how to put it in. Then: Settings, Connection, "Connect the glasses' camera",
come back from Meta AI, "Allow the glasses' camera", and ask "Operator, what am I looking at?" Note how long it takes, whether the
light on the glasses goes out again, and whether the next question is still heard.

## Then an hour of ordinary use

Write down the battery before and after, the cost for the day, questions it missed, and anything it said that nobody asked for.

## What to send back

The number of each row that failed, and what happened instead. A screenshot of Diagnostics helps. Never send `.env` or a key.
