package com.operator.app.front

import com.operator.app.backend.Reach
import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel

/** What the orb shows. */
enum class Face { ASLEEP, LISTENING, HEARD, THINKING, SPEAKING, MUTED, TROUBLE }

/** What a tap on the orb does in the state it is in. */
enum class Tap(val label: String) { START("Start listening"), ASK("Ask without saying the name"), STOP("Stop speaking"), UNMUTE("Unmute"), NOTHING("") }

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
    val reach: Reach = Reach.CONNECTED,
    /** The connected glasses or headset, by name. */
    val glasses: String? = null,
) {
    val face: Face
        get() = when {
            !inSession -> Face.ASLEEP
            muted || onCall -> Face.MUTED
            speaking -> Face.SPEAKING
            answering -> Face.THINKING
            attentive -> Face.HEARD
            trouble != null -> Face.TROUBLE
            else -> Face.LISTENING
        }

    /** What stands in the way, in one sentence. */
    private val trouble: String?
        get() = when {
            microphoneTrouble -> "I can't hear anything. Another app may be using the microphone."
            reach == Reach.NOT_PAIRED -> "This phone isn't paired. Install the app again from your computer."
            reach == Reach.NOT_FOUND -> "Can't reach home base. Is Operator running on your computer?"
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
            Face.MUTED -> if (muted) "Muted" else "On a call. I'll be back after it."
            Face.SPEAKING -> "Tap to stop"
            Face.THINKING -> "Thinking…"
            Face.HEARD -> "Listening…"
            Face.TROUBLE -> trouble!!
            Face.LISTENING -> if (glasses == null) "Glasses not connected. Using the phone." else "Say “Hey Operator”"
        }

    val tap: Tap
        get() = when (face) {
            Face.ASLEEP -> Tap.START
            Face.LISTENING, Face.TROUBLE -> Tap.ASK
            Face.SPEAKING -> Tap.STOP
            Face.MUTED -> if (muted) Tap.UNMUTE else Tap.NOTHING
            Face.HEARD, Face.THINKING -> Tap.NOTHING
        }
}

/** How much Operator says unasked. One choice, in place of seven modes and a switch. */
enum class Talk(val label: String, val detail: String, val volunteers: Boolean, val mode: OperatorMode) {
    WHEN_ASKED("Only when asked", "Answers to its name. Nothing else is sent anywhere.", false, OperatorMode.STANDBY),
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

/** What leaves the phone, in plain words (R-52). Every line has to be true of the code as it is. */
fun privacy(talk: Talk, spotsName: Boolean): List<String> = listOf(
    when {
        talk.volunteers -> "Because Operator may speak up by itself, everything said near you is sent to be turned into words."
        spotsName -> "Nothing said near you leaves the phone until it hears “Operator”."
        else -> "This phone can't listen for the name by itself, so everything said near you is sent to be turned into words."
    },
    "What is sent goes through your own computer to OpenRouter. Its setting for not keeping your data doesn't cover the sound itself, only the words.",
    "No recording is saved, on the phone or on your computer. Mute closes the microphone and forgets the conversation.",
    "A picture is taken only when you ask by name. It isn't saved.",
    "Your calendar is read on the phone. Timers, reminders and the time need no one else either.",
)
