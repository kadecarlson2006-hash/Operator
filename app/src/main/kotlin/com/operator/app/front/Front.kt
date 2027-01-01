package com.operator.app.front

import com.operator.app.backend.Reach
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel

/** What the orb shows. */
enum class Face { ASLEEP, LISTENING, HEARD, THINKING, SPEAKING, MUTED, ON_CALL, TROUBLE }

/** What a tap on the orb does in the state it is in. */
enum class Tap(val label: String) { START("Start listening"), ASK("Ask without saying the name"), STOP("Stop speaking"), UNMUTE("Unmute"), RETRY("Try again"), USE_PHONE("Carry on with the phone"), CANCEL("Never mind"), NOTHING("") }

/** Everything the front screen depends on, and nothing of how it looks (ADR-065). */
data class Now(
    val inSession: Boolean = false,
    val muted: Boolean = false,
    val onCall: Boolean = false,
    val speaking: Boolean = false,
    /** Working on something the user asked. Not on whether to speak up by itself, which nobody waits for. */
    val answering: Boolean = false,
    /** The name was just heard, or the orb was tapped. */
    val attentive: Boolean = false,
    val microphoneAllowed: Boolean = true,
    /** Refused for good: only the phone's settings can change it. */
    val microphoneBlocked: Boolean = false,
    val microphoneTrouble: Boolean = false,
    /** Lost for the moment, and being opened again. */
    val reconnecting: Boolean = false,
    /** Another app has the microphone. */
    val micTaken: Boolean = false,
    /** Still learning how loud the room is, so the name might be missed. */
    val settling: Boolean = false,
    /** They were in use, and went away. Nothing is heard or said until they are back. */
    val glassesAway: Boolean = false,
    val reach: Reach = Reach.CONNECTED,
    /** Not found, and the address needs Tailscale, which is off on this phone. */
    val tunnelOff: Boolean = false,
    /** What is being listened and spoken through, by name. Null is the phone. */
    val glasses: String? = null,
    /** Without glasses, what answers come out of when it is not the phone: earbuds, or a car. */
    val playsThrough: String? = null,
    /** With nothing in [playsThrough], whether that means the phone's own speaker or only that it is not known. */
    val outLoud: Boolean = true,
) {
    val face: Face
        get() = when {
            !inSession -> Face.ASLEEP
            muted -> Face.MUTED
            onCall -> Face.ON_CALL
            glassesAway -> Face.TROUBLE
            speaking -> Face.SPEAKING
            answering -> Face.THINKING
            attentive -> Face.HEARD
            trouble != null -> Face.TROUBLE
            else -> Face.LISTENING
        }

    /** What stands in the way, in one sentence. */
    private val trouble: String?
        get() = when {
            glassesAway -> "Glasses disconnected. Tap to carry on with the phone."
            micTaken -> "Another app is using the microphone. I'll listen again when it's done."
            reconnecting -> "I can't hear you. Reconnecting… Tap to try now."
            microphoneTrouble -> "I can't hear anything. Another app may be using the microphone. Tap to try again."
            reach == Reach.NOT_PAIRED -> "This phone doesn't know your computer yet. Put the app on again from there."
            reach == Reach.NOT_FOUND && tunnelOff -> "Can't reach your computer. Tailscale may be off on this phone."
            reach == Reach.NOT_FOUND -> "Can't reach your computer. Is Operator running on it?"
            else -> null
        }

    /** The one line under the orb. */
    val words: String
        get() = when (face) {
            Face.ASLEEP -> when {
                microphoneBlocked -> "Operator can't use the microphone. Allow it in your phone's settings."
                reach == Reach.NOT_PAIRED || reach == Reach.NOT_FOUND -> trouble!!
                else -> "Tap to start"
            }
            Face.MUTED -> "Muted"
            Face.ON_CALL -> "On a call. I'll be back after it."
            Face.SPEAKING -> "Tap to stop"
            Face.THINKING -> "Thinking…"
            Face.HEARD -> "Listening…"
            Face.TROUBLE -> trouble!! + if (reach == Reach.NOT_FOUND && !glassesAway && !micTaken && !reconnecting && !microphoneTrouble) " Tap to try again." else ""
            Face.LISTENING -> when {
                settling -> "One moment…"
                reach == Reach.LOOKING || reach == Reach.UNKNOWN -> "Looking for your computer…"
                glasses == null -> playsThrough?.let { "Using the phone. Answers play through $it." } ?: if (outLoud) "Using the phone. Answers are out loud." else "Using the phone."
                else -> "Say “Hey Operator”"
            }
        }

    val tap: Tap
        get() = when (face) {
            Face.ASLEEP -> Tap.START
            Face.LISTENING -> Tap.ASK
            Face.TROUBLE -> if (glassesAway) Tap.USE_PHONE else Tap.RETRY
            Face.SPEAKING -> Tap.STOP
            Face.MUTED -> Tap.UNMUTE
            Face.ON_CALL -> Tap.NOTHING
            Face.HEARD, Face.THINKING -> Tap.CANCEL
        }
}

/** How much Operator says unasked. One choice, in place of seven modes and a switch. */
enum class Talk(val label: String, val detail: String, val volunteers: Boolean, val mode: OperatorMode) {
    WHEN_ASKED("Only when asked", "Speaks only when you say its name.", false, OperatorMode.STANDBY),
    SOMETIMES("Sometimes chimes in", "Speaks up now and then. What is said around you is sent to be understood.", true, OperatorMode.STANDBY),
    TALKATIVE("Talkative", "Joins in readily. Costs the most, and sends what is said around you.", true, OperatorMode.ACTIVE),
    ;

    companion object {
        fun of(volunteers: Boolean, mode: OperatorMode): Talk = if (!volunteers) WHEN_ASKED else if (mode == OperatorMode.ACTIVE) TALKATIVE else SOMETIMES
    }
}

enum class Personality(val label: String, val wit: WitLevel) {
    STRAIGHT("Straight", WitLevel.OFF),
    DRY("Dry", WitLevel.DRY),
    PLAYFUL("Playful", WitLevel.SHARP),
    ;

    companion object {
        fun of(wit: WitLevel): Personality = when (wit) {
            WitLevel.OFF -> STRAIGHT
            WitLevel.DRY, WitLevel.NORMAL -> DRY
            WitLevel.SHARP, WitLevel.UNHINGED -> PLAYFUL
        }
    }
}

/** What does not work because the phone was told not to allow it, and is not seen to be missing. */
fun refused(notifications: Boolean, bluetooth: Boolean): List<String> = listOfNotNull(
    "Notifications are off for Operator, so there is no Stop or Mute on the lock screen, and reminders can only be said aloud.".takeUnless { notifications },
    "Operator isn't allowed to see nearby devices, so it may not find your glasses.".takeUnless { bluetooth },
)

/** What keeps the room private while only its name is listened for, or what does not. */
fun untilNamed(spotsName: Boolean): String =
    if (spotsName) "Nothing said near you leaves the phone until it hears “Operator”."
    else "This phone can't listen for the name by itself, so everything said near you is sent to be turned into words."

/** What leaves the phone, in plain words (R-52), each under its title. Every line has to be true of the code as it is. */
fun privacy(talk: Talk, spotsName: Boolean): List<Pair<String, String>> = listOf(
    "What is heard" to (if (talk.volunteers) "Because Operator may speak up by itself, everything said near you is sent to be turned into words." else untilNamed(spotsName)) +
        " For a few seconds after its name, and after an answer, whatever is said is sent too, in case it is meant for Operator.",
    "Where it goes" to "Through your own computer to OpenRouter, a service that passes it to the AI models. They turn it into words and work out the answer. The setting there for not keeping your data covers the words, not the sound. " +
        "Answers go to the voice service set up on your computer, normally ElevenLabs, to be spoken. Weather questions send the place to the National Weather Service.",
    "What is kept" to "No recording is saved, on the phone or on your computer. Mute closes the microphone and forgets the conversation. What you ask Operator to remember is kept on your computer until you have it forgotten.",
    "Calendar and timers" to "They stay on the phone. The question itself is still sent to be turned into words, and an answer is sent to be spoken if the phone's own voice fails.",
    "Pictures" to "One is taken only when you ask for it. It is sent to be looked at, and isn't saved here.",
)

/** The same in a few words. */
fun privacyInBrief(talk: Talk, spotsName: Boolean): String = if (talk.volunteers || !spotsName) "What is said is sent" else "Nothing leaves until named"
