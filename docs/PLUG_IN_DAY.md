# Plug-in day

One page, in order. Stop at the first thing that fails and write down what you saw; what comes after it usually depends on it.
Nothing here has been seen to work on the phone and glasses since September 25, 2026. That is what the day is for.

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

## Does it work (about 40 minutes)

The numbers below are under Settings, Diagnostics.

| # | Do this | It works when |
|---|---|---|
| 1 | Start it with the glasses on, and wait ten seconds | It does not say "On a call. I'll be back after it." If it does, stop here: nothing else can work until that is fixed |
| 2 | Look at ACTUAL INPUT. Then with another headset, then with none | It names what you are wearing |
| 3 | Say "Hey Operator" ten times, in a quiet room, then ten with a television on | A chime each time. Write down how many, and how long it takes |
| 4 | "Hey Operator, what's the weather today" in one breath | The first word is not lost, the town and the day are right |
| 5 | "Hey Operator", pause, "who do the Chiefs play next?" Then "and after that?" without the name | Both are answered |
| 6 | Ask something that takes ten seconds to say | It is answered. IGNORED AS NOISE does not go up |
| 7 | Say nothing for thirty seconds, and have the phone buzz | UTTERANCES does not go up |
| 8 | Talk to somebody else right after an answer: "can you pass the salt, Dana" | It says nothing |
| 9 | Screen off, phone in a pocket, ask again. Then again after ten minutes | Both are answered |
| 10 | Tap the temple: while idle, while it speaks, with music playing, with music paused | Write down what each does |
| 11 | Take the glasses off and put them back on, once between questions and once during an answer | It waits while they are off, says nothing out loud, and works after without touching the phone |
| 12 | "Operator, remind me in two minutes to stretch", once with the glasses on and once off | On: in your ear. Off: a notification only |
| 13 | "Operator, set an alarm for" a few minutes from now, screen off. When it rings: "Operator, stop" | Loud enough to wake you, and it stops |
| 14 | "Operator, remember that the gate sticks", "Operator, forget that", "Operator, yes" | It asks before forgetting |
| 15 | Make a call, and then one in an app such as WhatsApp | It is silent during both, and answers afterwards |
| 16 | Mute and unmute from the notification on the lock screen | Each has its own sound |
| 17 | "Hey Meta, what time is it", then "Hey Operator, what time is it" | Operator still hears you, or says that it can't |
| 18 | "Operator, what's on my calendar?" Allow it in the app when asked, and ask again | It matches your calendar |

## The camera (only if the app was built with Meta's toolkit)

The normal build leaves it out; `docs/META_GLASSES.md` says how to put it in. Then: Settings, Connection, "Connect the glasses' camera",
come back from Meta AI, "Allow the glasses' camera", and ask "Operator, what am I looking at?" Note how long it takes, whether the
light on the glasses goes out again, and whether the next question is still heard.

## Then an hour of ordinary use

Write down the battery before and after, the cost for the day, questions it missed, and anything it said that nobody asked for.

## What to send back

The number of each row that failed, and what happened instead. A screenshot of Diagnostics helps. Never send `.env` or a key.
