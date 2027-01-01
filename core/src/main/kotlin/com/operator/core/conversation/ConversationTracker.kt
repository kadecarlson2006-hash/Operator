package com.operator.core.conversation

import com.operator.core.decision.AsksForMore
import com.operator.core.memory.MemoryTalk
import com.operator.core.wake.WakeWord

/** What a heard line means for the conversation with Operator. */
sealed interface Turn {
    /** The user asked something. [text] has the name removed. */
    data class Question(
        val text: String,
        /** True when this completes a question already sent, and replaces it. */
        val continues: Boolean = false,
        /** Taken as a question only because Operator had just spoken. Anyone in the room could have said it. */
        val unnamed: Boolean = false,
        /** Short, and said after Operator asked something: it may be the answer. */
        val reply: Boolean = false,
        /** Only the phone heard the name, which it also hears in "the opera tonight". Good enough to answer, and for nothing a line without the name may not do. */
        val byEar: Boolean = false,
    ) : Turn

    /** The name was said and nothing asked yet. The next line is the question. */
    data object Attention : Turn

    /** "Never mind." Closes the conversation; nothing should be said. */
    data object Dismissed : Turn

    /** Talk in the room, not addressed to Operator. */
    data object Ambient : Turn
}

/**
 * Follows a spoken exchange with Operator across utterances.
 *
 * Judging each line alone made the name a password to be repeated in every breath: "Hey Operator"
 * followed by a pause arrived as two utterances, and the question - with no name in it - was judged
 * as room chatter and met with silence. This remembers that Operator was just spoken to.
 *
 * It holds no text beyond the question in progress, and only for [continuationMillis].
 *
 * Times are when an utterance was *spoken*, not when its transcript arrived: transcription takes a
 * second or more, and a question asked in time must not expire while it is being written down.
 */
class ConversationTracker(
    /** How long after the bare name anything said is taken as the question. */
    private val attentionMillis: Long = 8_000,
    /** How long after Operator finishes speaking a reply needs no name. */
    private val followUpMillis: Long = 8_000,
    /** A pause no longer than this inside a question is the same question. */
    private val continuationMillis: Long = 1_500,
    private val name: String = WakeWord.DEFAULT_NAME,
) {
    private var attentionUntil = Long.MIN_VALUE

    /** After a press, when it was pressed: what somebody was already saying is not the question. */
    private var invitedAt = Long.MIN_VALUE

    /** When the phone heard the name and then a pause, and said "go ahead". */
    private var promisedAt = Long.MIN_VALUE

    /** Until when the floor was given by somebody known to have asked for it. Past this only the phone's ear says so. */
    private var sureUntil = Long.MIN_VALUE
    private var followUpUntil = Long.MIN_VALUE
    private var openQuestion: String? = null
    private var openUnnamed = false
    private var openByEar = false
    private var awaitingReply = false

    /** Whether the last [Turn.Dismissed] takes back what was just asked. "Thanks" does not. */
    var tookBack = false
        private set

    /** Whether it said to cancel something, where "never mind" may only be the end of a conversation. */
    @Volatile
    var saidCancel = false
        private set

    /** Whether the last [Turn.Dismissed] came from somebody who used the name. */
    var byName = false
        private set

    /** The same, from somebody who did not use the name. */
    @Volatile
    var wantedBack = false
        private set
    private var openQuestionEndedAt = Long.MIN_VALUE

    /** True while a line without the name could still be meant for Operator. */
    fun attentive(nowMillis: Long): Boolean = asking(nowMillis) || nowMillis <= followUpUntil

    private fun asking(atMillis: Long): Boolean = atMillis in invitedAt..attentionUntil

    /** @param named the phone heard the name in the sound itself; see [mangledAddress]. */
    @Synchronized
    fun onHeard(line: String, startedAtMillis: Long, endedAtMillis: Long = startedAtMillis, named: Boolean = false): Turn {
        val text = line.trim()
        if (text.isEmpty()) return Turn.Ambient

        if (named && !WakeWord.isAddressed(text, name)) {
            // It was told to go ahead and did, whatever the name was written down as.
            val sure = asking(startedAtMillis) && startedAtMillis <= sureUntil
            // Only as it is said to somebody. "I told the operator" and "smooth operator" have the word in them too (F-310).
            val written = CALLED.containsMatchIn(text.replace(name, CALLED_NAME, ignoreCase = true))
            if (promisedAt in startedAtMillis..endedAtMillis) {
                if (written) sureUntil = attentionUntil
                if (!sure) requestIn(text)?.let { return question(it, endedAtMillis, byEar = !written) }
            }
            when (val request = mangledAddress(text)) {
                null -> Unit
                "" -> {
                    val before = sureUntil.takeIf { sure }
                    listenFrom(endedAtMillis)
                    if (!written) sureUntil = before ?: Long.MIN_VALUE
                    return Turn.Attention
                }
                else -> return question(request, endedAtMillis, byEar = !written && !sure)
            }
        }

        // "Thanks, Operator."
        if (attentive(startedAtMillis) || openQuestion != null) text.replace(Regex("""[,\s]+${Regex.escape(name)}\W*$""", RegexOption.IGNORE_CASE), "").let { if (it != text && isDismissal(it)) return dismiss(it, named = true) }

        if (WakeWord.isBareAddress(text, name)) {
            listenFrom(endedAtMillis)
            return Turn.Attention
        }
        if (WakeWord.isAddressed(text, name)) return question(WakeWord.stripAddress(text, name), endedAtMillis)

        // Right after the name, anything at all is the question: they just asked for the floor.
        if (asking(startedAtMillis)) return question(text, endedAtMillis, byEar = startedAtMillis > sureUntil)

        val open = openQuestion
        if (open != null && startedAtMillis - openQuestionEndedAt <= continuationMillis) {
            if (bare(text) in THANKS) return Turn.Ambient
            if (isDismissal(text)) return dismiss(text, named = false)
            // Once, and only if one half shows it belongs to the other. Taking whatever came next
            // let a table of people keep adding to a question, so the answer never started.
            // Nor is somebody's question the rest of what is to be remembered.
            // Nor is anything else they say, once it has said something: "my pin is 123" ... "she said yes" was stored as one.
            if (if (MemoryTalk.begins(open)) (MemoryTalk.hangs(open) || startsMidSentence(text)) && !asksSomething(text) else isUnfinished(open) || startsMidSentence(text)) {
                openQuestion = null
                return Turn.Question("$open $text", continues = true, unnamed = openUnnamed, byEar = openByEar)
            }
        }

        // After an answer the room may simply be talking again, so here a line has to sound like
        // it is meant for Operator. Being wrong costs an answer nobody asked for.
        if (startedAtMillis <= followUpUntil) {
            if (bare(text) in THANKS) return Turn.Ambient
            if (isDismissal(text)) return dismiss(text, named = false)
            if (!awaitingReply && isForSomebodyElse(text)) return Turn.Ambient
            if (soundsLikeARequest(text) || movesOn(text) || TO_THE_PHONE.containsMatchIn(text.lowercase()) || AsksForMore.goesOn(text) || isFragment(text) || awaitingReply && words(text).size <= REPLY_WORDS) return question(text, endedAtMillis, unnamed = true)
        } else if (startedAtMillis > attentionUntil && followUpUntil != Long.MIN_VALUE) {
            awaitingReply = false
        }
        return Turn.Ambient
    }

    /** The user pressed for the floor, which is as good as the name. */
    @Synchronized
    fun invite(nowMillis: Long) {
        listenFrom(nowMillis)
        invitedAt = nowMillis - PRESS_MILLIS
    }

    /** The phone heard the name by itself and answered it, so the question is wanted whatever the transcript makes of the name. */
    @Synchronized
    fun nameHeard(atMillis: Long) {
        promisedAt = atMillis
        openQuestion = null
        // A tap or the name a moment ago was no mishearing. This may be one, so it makes that last no longer.
        if (asking(atMillis)) {
            attentionUntil = atMillis + attentionMillis
            return
        }
        listenFrom(atMillis)
        sureUntil = Long.MIN_VALUE
        invitedAt = atMillis
    }

    private fun listenFrom(atMillis: Long) {
        attentionUntil = atMillis + attentionMillis
        sureUntil = attentionUntil
        invitedAt = Long.MIN_VALUE
        openQuestion = null
    }

    /** Operator has finished speaking: a reply may now skip the name. */
    @Synchronized
    fun onOperatorFinished(atMillis: Long) {
        // Pressing to ask cuts an answer short, and the end of that answer does not end the asking.
        if (invitedAt == Long.MIN_VALUE) attentionUntil = Long.MIN_VALUE
        openQuestion = null
        followUpUntil = atMillis + followUpMillis
    }

    /**
     * Operator has asked something it knows how to take an answer to, so a short one need not sound
     * like a request. Not every question mark: after "Anything else?" the room would be answered.
     */
    @Synchronized
    fun expectReply() { awaitingReply = true }

    private var windowBefore = Long.MIN_VALUE
    private var awaitedBefore = false

    /** The last question turned out to be somebody else talking. The user may still go on without the name. */
    @Synchronized
    fun wasNotForUs() {
        if (openUnnamed && openQuestion != null && followUpUntil == Long.MIN_VALUE) {
            followUpUntil = windowBefore
            awaitingReply = awaitedBefore
            openQuestion = null
        }
    }

    private var keptUntil = Long.MIN_VALUE

    /** Something was just remembered for the user, so "forget it" is about that and not the end of a conversation. */
    @Synchronized
    fun onKept(atMillis: Long) { keptUntil = atMillis + KEPT_MILLIS }

    /** A reminder was said, which is no answer to anything, but is what was said last. */
    @Synchronized
    fun onAnnounced() { keptUntil = Long.MIN_VALUE }

    /** An answer is about to be spoken, so the question it answers can no longer be added to. */
    @Synchronized
    fun onAnswering() {
        openQuestion = null
        awaitingReply = false
        // "Forget it" is about what is said last.
        keptUntil = Long.MIN_VALUE
    }

    @Synchronized
    fun reset() {
        attentionUntil = Long.MIN_VALUE
        invitedAt = Long.MIN_VALUE
        followUpUntil = Long.MIN_VALUE
        openQuestion = null
        awaitingReply = false
        keptUntil = Long.MIN_VALUE
    }

    private fun question(text: String, endedAtMillis: Long, unnamed: Boolean = false, byEar: Boolean = false): Turn {
        val kept = endedAtMillis <= keptUntil && !unnamed && !byEar
        if (!unnamed && !byEar) keptUntil = Long.MIN_VALUE
        if (kept && text.lowercase().trim { !it.isLetterOrDigit() } in FORGET_IT) return question("forget that", endedAtMillis)
        if (isDismissal(text)) return dismiss(text, named = !unnamed && !byEar)
        attentionUntil = Long.MIN_VALUE
        invitedAt = Long.MIN_VALUE
        windowBefore = followUpUntil
        followUpUntil = Long.MIN_VALUE
        val reply = awaitingReply && words(text).size <= REPLY_WORDS
        awaitedBefore = awaitingReply
        awaitingReply = false
        openQuestion = text
        openUnnamed = unnamed
        openByEar = byEar
        openQuestionEndedAt = endedAtMillis
        return Turn.Question(text, unnamed = unnamed, reply = reply, byEar = byEar)
    }

    private fun dismiss(text: String, named: Boolean): Turn {
        reset()
        val back = bare(text) in TAKING_BACK
        // Anybody may end the conversation. Undoing what was set takes the one who set it.
        byName = named
        tookBack = back && named
        saidCancel = tookBack && bare(text).startsWith("cancel")
        wantedBack = back && !named
        return Turn.Dismissed
    }

    companion object {
        private val DISMISSALS = setOf(
            "never mind", "nevermind", "stop", "cancel", "forget it", "forget about it", "that's all", "thats all",
            "thank you", "thanks", "no thanks", "no more", "no more thanks", "that's enough", "that is enough", "enough", "that is all", "stop talking", "stop it", "cancel that", "stop that", "nothing", "be quiet", "quiet", "shut up", "go away",
        )

        /** What a knock or a breath is often written down as. It ends nothing, unless the name was with it. */
        private val THANKS = setOf("thank you", "thanks")

        private val FORGET_IT = setOf("forget it", "forget about it", "never mind", "nevermind", "cancel that", "cancel it", "undo", "undo that", "scratch that")
        private const val KEPT_MILLIS = 45_000L

        private val TAKING_BACK = setOf("never mind", "nevermind", "cancel", "cancel that", "forget it")

        private val REQUEST_OPENERS = setOf(
            "what", "what's", "whats", "who", "who's", "whos", "when", "when's", "where", "where's",
            "why", "how", "how's", "which", "whose", "is", "are", "was", "were", "do", "does", "did",
            "can", "could", "will", "would", "should", "has", "have",
            "tell", "remind", "remember", "show", "give", "find", "look", "check", "explain", "repeat",
            "say", "set", "add", "play", "call", "search", "forget", "start",
        )

        /** Spoken before the real first word: "and tomorrow?", "okay, what about Kansas City". */
        private val CONNECTIVES = setOf("and", "but", "so", "ok", "okay", "oh", "well", "then", "also", "um", "uh", "yeah")

        /** Words that leave a sentence hanging when it ends on one, and join it to the last when it starts with one. */
        private val JOINING = setOf("in", "on", "at", "for", "of", "to", "from", "with", "about", "near", "by", "or", "and")
        private val HANGING = JOINING + setOf("the", "a", "an", "my", "is", "are", "between", "than", "if")
        /** Somebody may begin to speak as they press. */
        private const val PRESS_MILLIS = 300L
        private const val FRAGMENT_WORDS = 3
        private const val REPLY_WORDS = 5

        private val GREETINGS = setOf("hey", "hi", "hello", "ok", "okay", "yo")
        private const val MANGLED_WORDS = 4

        /** The name by itself, as somebody calls it and as it gets written down: "Hay operator", "the operator". Or that and a request. */
        private const val CALLED_NAME = "operator"
        private val CALLED = Regex("""^\W*(?:(?:hey|hi|hello|ok|okay|yo|hay|heya|ey|a|the)\W+)?$CALLED_NAME\W*$|^\W*(?:hay|heya|ey)\W+$CALLED_NAME,""", RegexOption.IGNORE_CASE)

        /**
         * What was asked, when the phone heard the name but the transcript wrote something else:
         * "Hey operate her, what's the weather". Empty when it was the name alone, null when this
         * does not look like an address. The phone also mistakes a few near-soundalikes ("the
         * opera tonight") for the name, so its word alone is not enough: the line must open with a
         * greeting, or something spelled like the name and a pause, and then ask.
         */
        internal fun mangledAddress(text: String): String? {
            val found = WORD.findAll(text.lowercase().replace('’', '\'')).toList()
            val greeted = found.firstOrNull()?.value in GREETINGS
            if (!greeted && found.firstOrNull()?.value?.startsWith("op") != true) return null
            val asks = found.drop(1).take(MANGLED_WORDS).firstOrNull { it.value in REQUEST_OPENERS }
            if (asks != null) {
                val paused = text.substring(0, asks.range.first).any { it in ",.!?" }
                return if (greeted || paused) text.substring(asks.range.first) else null
            }
            return if (greeted && found.size in 2..MANGLED_WORDS) "" else null
        }

        /** Without the word that stands for the name, unless there is none: "remember that my pin is 123". */
        private fun requestIn(text: String): String? = if (MemoryTalk.begins(text) && words(text).first().let { it !in GREETINGS && it !in CONNECTIVES }) text else
            WORD.findAll(text.lowercase().replace('’', '\'')).drop(1).take(MANGLED_WORDS).firstOrNull { it.value in REQUEST_OPENERS }?.let { text.substring(it.range.first) }

        /** "No, make it six", "cancel my timer": asks for something, without opening as most requests do. */
        private val TO_THE_PHONE = Regex("""^\W*(?:(?:no|actually|wait|sorry|oops|and|please)\W+)*(?:make (?:it|that)\b|change (?:it|that) to\b|i (?:meant|said)\b|snooze\b|wake me\b|(?:cancel|delete|stop) (?:my|the|all|that)\b.*\b(?:timer|alarm|reminder)s?\b)""")

        /** Nothing in it is a question or a request, so if the phone has nothing to do with it, it was not for Operator. */
        fun onlyForThePhone(text: String): Boolean = TO_THE_PHONE.containsMatchIn(text.lowercase().replace('’', '\'')) && !soundsLikeARequest(text) && !movesOn(text)

        private val WORD = Regex("[\\p{L}\\p{N}']+")
        private fun words(text: String) = WORD.findAll(text.lowercase()).map { it.value }.toList()

        private fun isUnfinished(text: String): Boolean =
            text.trimEnd().last() !in ".?!" || text.trimEnd().endsWith("...") || words(text).lastOrNull() in HANGING

        private val ASKING = setOf("what", "who", "when", "where", "why", "how", "which", "do", "does", "did", "can", "could", "would", "should")
        private fun asksSomething(text: String): Boolean = text.trimEnd().endsWith("?") || words(text).firstOrNull() in ASKING

        private fun startsMidSentence(text: String): Boolean = words(text).firstOrNull() in JOINING

        /** "And tomorrow", "in Kansas City": a follow-up too short to carry a verb. */
        private fun isFragment(text: String): Boolean = startsMidSentence(text) && words(text).size in 2..FRAGMENT_WORDS

        /**
         * "Dana, can you pass the salt?" and "Hey Siri, what time is it?": only what is certain. Every finer rule was wrong as often as
         * it was right, both ways, so the rest goes to the model, which is told to stay silent on talk that is not for it.
         */
        private fun isForSomebodyElse(text: String): Boolean {
            val found = WORD.findAll(text).toList()
            fun said(m: MatchResult) = m.value.lowercase()
            val opening = found.takeWhile { said(it) in GREETINGS || said(it) in CONNECTIVES }.size
            val first = found.getOrNull(opening) ?: return false
            // "Mom?" by itself asks about her.
            if (found.size == opening + 1) return false
            val called = text.getOrNull(first.range.last + 1)?.let { it in ",!" } == true
            return said(first) in People.NAMES && called || said(first) in ASSISTANTS && (opening > 0 || called)
        }

        private val ASSISTANTS = setOf("siri", "alexa", "google", "cortana", "bixby")

        fun isDismissal(text: String): Boolean =
            bare(text) in DISMISSALS && !NO_COMMA_MORE.containsMatchIn(text)

        /** "No, more" wants more, and "no more" does not. */
        private val NO_COMMA_MORE = Regex("""^\W*no[,.!]+\s*more\b""", RegexOption.IGNORE_CASE)

        /** Without what is only manners: "cancel that, please" takes back what "cancel that" does. */
        private fun bare(text: String): String =
            text.lowercase().replace('’', '\'').replace(",", "").trim { !it.isLetterOrDigit() }.let { if (it in DISMISSALS) it else it.replace(AROUND_A_DISMISSAL, "") }

        private val AROUND_A_DISMISSAL = Regex("""^(?:(?:okay|ok|alright|all right|well|yeah|please) )+| (?:please|thanks|thank you|now)$""")

        /** "That's enough about that, what about tomorrow?" is done with one thing and asks another. */
        private val ENOUGH_OF_THAT = Regex("""^\W*(?:(?:okay|ok|alright|well)\W+)?(?:that's|that is) enough\b[^,.!?;]*[,.!;]\s*(?=\w)""", RegexOption.IGNORE_CASE)
        private fun movesOn(text: String): Boolean = text.replace('’', '\'').let { t -> ENOUGH_OF_THAT.find(t)?.let { t.substring(it.range.last + 1) }?.let { soundsLikeARequest(it) && !TO_A_PERSON.containsMatchIn(it) } ?: false }
        /** "Tell him to stop": Operator talks to nobody but the user. */
        private val TO_A_PERSON = Regex("""^(?:tell|ask|give|show|remind) (?:him|her|them)\b""", RegexOption.IGNORE_CASE)

        /** A question mark, or a first real word that asks or instructs. */
        fun soundsLikeARequest(text: String): Boolean {
            if (text.trimEnd().endsWith("?")) return true
            val first = Regex("[\\p{L}\\p{N}']+").findAll(text.lowercase().replace('’', '\''))
                .map { it.value }.firstOrNull { it !in CONNECTIVES } ?: return false
            return first in REQUEST_OPENERS
        }
    }
}
