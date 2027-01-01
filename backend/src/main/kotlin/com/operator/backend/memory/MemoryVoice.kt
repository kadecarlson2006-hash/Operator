package com.operator.backend.memory

import com.operator.core.conversation.Turns
import com.operator.core.conversation.Answers
import com.operator.core.conversation.ConversationTracker
import com.operator.core.memory.MemoryTalk
import com.operator.core.model.OperatorMode
import com.operator.core.tools.SecondPerson
import com.operator.core.transcription.Speaker
import com.operator.core.wake.WakeWord
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

/** What was done about a memory and what to say about it. [forgot] tells the phone to forget too. */
data class MemoryReply(val text: String, val forgot: Boolean = false, /** Stored just now, so that "forget it" can be about it. */ val kept: Boolean = false, /** What was stored, for when the phone put it together from more than one line. */ val readBack: String? = null)

/**
 * Remembering, forgetting and listing, said aloud (R-41). Nothing here asks a model, so what it says
 * was done was done.
 *
 * Anybody in the room can speak, so all of it needs Operator's name. Forgetting something found by its
 * words also needs a "yes", because the words may have been misheard and a deletion cannot be undone.
 * What a memory says is never read back to ask about it: that would tell the room the code.
 */
class MemoryVoice(
    private val engine: MemoryWriteEngine,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private class Held(val memory: Memory, val untilMillis: Long, val outdated: Boolean = false)

    /** The one a "yes" would delete, or set aside if it is only [Held.outdated]. */
    private var pending: Held? = null

    /** Stored by the last thing said. Anything said since means that "forget that" is about something else. */
    private var justStored: Held? = null

    /** The phone's count when this last heard from it. */
    private var lastTurn: Long? = null

    /** "Remember my wife's birthday", and until when what it is may still be said. */
    private var half: Pair<String, Long>? = null

    /** What was begun was given up for something else, and the user has not heard so yet. */
    private var dropped = false

    /** True once, when a memory was begun and something else was asked for. */
    fun takeDropped(): Boolean = dropped.also { dropped = false }

    private var left = false

    /** A deletion that lapsed because Operator said something else, and the user has not heard so yet. */
    private var owed = false

    /** True once when a deletion that was asked about was not done, because something else was said. */
    fun takeLeft(): Boolean = left.also { left = false }

    /** What [takeLeft] gave was not said after all. */
    fun stillOwed() { owed = true }

    /**
     * Operator is saying something that is not about memory. A "yes" after it is an answer to that, and
     * "forget that" is about that, whoever it was said to.
     */
    fun saidElse(asked: Boolean = false) {
        if (pending?.let { !it.outdated && clock() <= it.untilMillis } == true) owed = true
        pending = null
        justStored = null
        // What was said to somebody else does not end the wait for the rest of a memory. Something Operator asked does.
        if (asked) half = null
    }

    /** Null when this is not about memory. */
    suspend fun answer(question: String, mode: OperatorMode, sourceReference: String? = null, named: Boolean = true, turn: Long? = null, zone: ZoneId = ZoneId.systemDefault()): MemoryReply? = try {
        reply(question, mode, sourceReference, named, turn, zone)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalArgumentException) {
        MemoryReply("I can't store that in this mode.")
    } catch (e: Exception) {
        log.warn("Memory command failed: {}", e::class.simpleName)
        MemoryReply("Sorry, I couldn't do that. My memory isn't answering.")
    }

    private suspend fun reply(question: String, mode: OperatorMode, sourceReference: String?, named: Boolean, turn: Long?, zone: ZoneId): MemoryReply? {
        val q = plain(question)
        if (!named) return if (isCommand(q, question)) MemoryReply(NAME_FIRST) else null
        left = owed
        dropped = false
        owed = false
        val asked = pending
        // The phone answered something itself since, or the user said never mind. "That" is no longer this.
        val last = lastTurn
        if (turn != null && last != null && turn != last + 1) {
            left = left || pending?.let { !it.outdated && clock() <= it.untilMillis } == true
            pending = null
            val gap = turn - last - 1
            if (gap !in 0 until Turns.SPOKE) justStored = null
            if (gap !in 0 until Turns.NEVER_MIND) half = null
        }
        lastTurn = turn
        val waiting = pending?.takeIf { clock() <= it.untilMillis }
        val stored = justStored?.takeIf { clock() <= it.untilMillis }?.memory
        pending = null
        justStored = null
        val begun = half?.takeIf { clock() <= it.second }?.first
        half = null
        if (begun != null && (Answers.no(q) || THAT.matches(q))) return MemoryReply("Okay, I've dropped that.")
        if (waiting != null) {
            // The whole of it has to be a yes: "right now, what's the temperature" is not one.
            if (isYes(q, question) && !question.trim().endsWith("?")) return if (waiting.outdated) setAside(waiting.memory) else forget(waiting.memory)
            // To "drop the old one?", "forget it" is a no.
            if (Answers.no(q) || waiting.outdated && THAT.matches(q)) return MemoryReply("Okay, I'll keep it.")
            // Likely a yes, and too little of one to delete something on.
            if (q == "sure") { pending = waiting; return MemoryReply("To do that, say: Operator, yes.") }
            left = !waiting.outdated
        } else if (asked != null && isYes(q, question)) {
            return MemoryReply(if (asked.outdated) "Nothing was dropped. I have both." else "Nothing was forgotten. If you still want it gone, ask me again.")
        }
        // It was being stored when they said so.
        if (stored != null && TAKE_BACK.matches(q)) { justStored = Held(stored, clock() + RECENT_MILLIS); return MemoryReply("It's stored. To remove it, say: Operator, forget that.") }
        if (EVERYTHING.matches(q)) return MemoryReply("I've dropped this conversation. Saved memories I only forget one at a time. Tell me which.", forgot = true)
        if (THAT.matches(q)) return if (stored != null) { pending = Held(stored, clock() + ANSWER_MILLIS); MemoryReply("Forget what I just stored? Say: Operator, yes.") } else MemoryReply("I've dropped this conversation. Nothing saved has changed.", forgot = true)
        ABOUT.matchEntire(q)?.groupValues?.get(1)?.let { subject ->
            val words = words(subject).ifEmpty { return null }
            val found = find(words, mode)
            val about = SecondPerson.of(subject)
            if (found.size > 1) return MemoryReply("I have ${found.size} things about $about. Tell me more of the one to forget.")
            val one = found.firstOrNull() ?: return MemoryReply("I don't have anything about $about.")
            pending = Held(one, clock() + ANSWER_MILLIS)
            // In the words just used, and when it was saved. Its own words may be what nobody should hear.
            return MemoryReply("Forget the one about $about, saved ${saved(one, zone)}? Say: Operator, yes.")
        }
        if (WHAT_DO_YOU_KNOW.matches(q)) return MemoryReply(summary(mode, zone))

        val rest = begun?.takeIf { engine.detect(question) == null }?.let { MemoryTalk.completed(it, question) }?.let(engine::detect)
        val command = rest ?: engine.detect(question) ?: return if (engine.saysTooLittle(question)) {
            half = question to clock() + MemoryTalk.REST_ON_COMPUTER_MILLIS
            MemoryReply("${MemoryTalk.WHOLE_THING}, like: remember the gate sticks when it rains.")
        } else { dropped = begun != null; null }
        val done = engine.write(command, mode = mode, sourceReference = sourceReference)
        if (done.updatedExisting) return MemoryReply(done.confirmation)
        justStored = Held(done.memory, clock() + RECENT_MILLIS)
        // Put together from two halves, it may be wrong, and is heard at once. Otherwise it was just said, and is not said again.
        val readBack = "Stored: ${SecondPerson.of(done.memory.content)}."
        val confirmed = if (rest != null) readBack else done.confirmation
        val old = outdatedBy(done.memory, mode) ?: return MemoryReply(confirmed, kept = true, readBack = readBack)
        pending = Held(old, clock() + ANSWER_MILLIS, outdated = true)
        val also = "I also have an older ${fact(old.content)!!.first}. To drop the old one, say: Operator, yes."
        return MemoryReply("$confirmed $also", kept = true, readBack = "$readBack $also")
    }

    /**
     * [lines] without what was said to and about memory, for a question from nobody in particular. The phone leaves it out as well;
     * this does not depend on that.
     */
    fun withoutMemory(lines: List<String>): List<String> {
        fun own(line: String) = line.startsWith("${Speaker.OPERATOR.label}: ")
        fun words(line: String) = WakeWord.stripAddress(line.substringAfter(": "), WakeWord.DEFAULT_NAME)
        fun command(said: String) = isCommand(plain(said), said) || engine.saysTooLittle(said)
        fun join(a: String, b: String) = "${a.trimEnd('.', ' ')} $b"
        var dropped = false
        // What was said of it so far, while the line after it may be more of it: "my pin" ... "is" ... "123".
        var soFar: String? = null
        var asked = false
        return lines.filterIndexed { i, line ->
            if (own(line)) {
                if (soFar != null || dropped) asked = line.substringAfter(": ").startsWith(MemoryTalk.WHOLE_THING)
                soFar = null
                return@filterIndexed !dropped
            }
            val said = words(line)
            val before = soFar?.takeIf { !WakeWord.isAddressed(line.substringAfter(": "), WakeWord.DEFAULT_NAME) }
            val next = lines.getOrNull(i + 1)?.takeIf { !own(it) }
            // The answer to "tell me the whole thing".
            val answer = asked && !ConversationTracker.soundsLikeARequest(said)
            asked = false
            if (before != null) {
                dropped = true
                soFar = join(before, said).takeIf { engine.saysTooLittle(it) }
            } else {
                dropped = answer || command(said) || next != null && command(join(said, words(next)))
                soFar = said.takeIf { dropped && !answer && said.trimEnd().lastOrNull() !in listOf('!', '?') }
            }
            !dropped
        }
    }

    private fun plain(question: String): String =
        question.lowercase().replace('’', '\'').trim { !it.isLetterOrDigit() }.replace(POLITE, "").replace(AFTERTHOUGHT, "")

    private fun isCommand(q: String, question: String): Boolean =
        EVERYTHING.matches(q) || THAT.matches(q) || ABOUT.matches(q) || WHAT_DO_YOU_KNOW.matches(q) || engine.detect(question) != null

    private suspend fun forget(memory: Memory): MemoryReply {
        engine.store.delete(DEFAULT_USER_ID, UUID.fromString(memory.id))
        return MemoryReply("Forgotten.", forgot = true)
    }

    /** No longer recalled, but still on the memory screen in case it was the right one. */
    private suspend fun setAside(memory: Memory): MemoryReply {
        engine.store.update(DEFAULT_USER_ID, UUID.fromString(memory.id), MemoryUpdate(isActive = false))
        return MemoryReply("Done. I'll go by the new one.")
    }

    /**
     * "The garage code is 5521" when it was 4417. Both are kept until the user says, and it is only
     * asked where there is one of the thing and the two values are of one sort: "the password is hard
     * to type" is not a new password.
     */
    private suspend fun outdatedBy(new: Memory, mode: OperatorMode): Memory? {
        val (subject, value) = fact(new.content) ?: return null
        val sort = sort(value) ?: return null
        return find(words(subject), mode).firstOrNull { m -> m.id != new.id && fact(m.content)?.let { it.first == subject && sort(it.second) == sort } == true }
    }

    private fun sort(value: String): String? = when {
        DATE.containsMatchIn(value) -> "date"
        ' ' !in value -> if (value.any(Char::isDigit)) "code" else "word"
        value.first().isDigit() -> "address"
        else -> null
    }

    private fun fact(content: String): Pair<String, String>? = IS.matchEntire(content.trim().trimEnd('.'))?.destructured?.let { (subject, value) ->
        val name = subject.lowercase().removePrefix("the ").removePrefix("my ").removePrefix("our ").trim()
        if (name.split(' ').last() in ONLY_ONE) name to value.trim() else null
    }

    /** Every word has to be there: the wrong memory deleted is worse than none found. */
    private suspend fun find(words: List<String>, mode: OperatorMode): List<Memory> {
        val longest = words.maxByOrNull { it.length } ?: return emptyList()
        // Whole words: "the car" is not the carpenter.
        val whole = words.map { Regex("\\b${Regex.escape(it)}(?:${if (ES.containsMatchIn(it)) "es" else "s"}|['’]s|s['’])?(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE) }
        return engine.store.search(DEFAULT_USER_ID, MemorySearch(text = longest, privacyScopes = scopes(mode), limit = MOST))
            .filter { m -> whole.all { it.containsMatchIn(m.content) } }.sortedByDescending { it.createdAt }
    }

    private suspend fun summary(mode: OperatorMode, zone: ZoneId): String {
        val all = engine.store.search(DEFAULT_USER_ID, MemorySearch(privacyScopes = scopes(mode), limit = MOST)).sortedByDescending { it.createdAt }
        if (all.isEmpty()) return "You haven't asked me to remember anything."
        // Not even what they are about: "swordfish is the wifi password" is about swordfish.
        val count = if (all.size == 1) "one thing" else if (all.size >= MOST) "at least $MOST things" else "${all.size} things"
        val today = all.count { saved(it, zone).startsWith("today") }
        val since = if (today == 0) "" else if (today == all.size) ", saved today" else ", $today of them saved today"
        return "I remember $count$since. Ask me about something to hear it, or see the list in the app."
    }

    private fun saved(memory: Memory, zone: ZoneId): String {
        val at = runCatching { OffsetDateTime.parse(memory.createdAt).atZoneSameInstant(zone) }.getOrNull() ?: return "earlier"
        val day = at.toLocalDate()
        val today = Instant.ofEpochMilli(clock()).atZone(zone).toLocalDate()
        return when (ChronoUnit.DAYS.between(day, today)) {
            0L -> "today at ${at.format(TIME)}"
            1L -> "yesterday"
            in 2L..6L -> "on ${day.format(WEEKDAY)}"
            else -> "on ${day.format(DAY)}"
        }
    }

    /** "Please do" is a yes. "Do" by itself is half a sentence, and nothing is deleted for that. */
    private fun isYes(q: String, question: String): Boolean = Answers.yes(q) || q == "do" && question.contains("please", ignoreCase = true)

    private fun scopes(mode: OperatorMode) = MemoryScopePolicy.allowedScopes(mode, RetrievalTrigger.DIRECT_REQUEST)

    private fun words(text: String): List<String> = text.lowercase().split(Regex("[^\\p{L}\\p{N}']+"))
        .filter { it.length > 1 && it !in SMALL_WORDS }.map { it.removeSuffix("'s").let { w -> if (w.length > 3 && !w.endsWith("ss")) w.removeSuffix("s") else w } }.distinct()

    internal companion object {
        val log = LoggerFactory.getLogger(MemoryVoice::class.java)
        const val ANSWER_MILLIS = 30_000L
        const val RECENT_MILLIS = 60_000L
        const val NAME_FIRST = "Say my name first, and I'll do that."
        const val MOST = 200
        val WEEKDAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.US)
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM d", Locale.US)
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

        /** What English makes plural with "es". "Cares" is not more than one car. */
        val ES = Regex("(?:s|x|z|ch|sh)$")
        val POLITE = Regex("""^(?:(?:please|can you|could you|would you|okay|ok|and|now|i want you to),? )+""")
        val AFTERTHOUGHT = Regex(""",? (?:please|okay|ok|will you|would you)$""")
        val DATE = Regex("""\b(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]* \d{1,2}\b|\b\d{1,2}(?:st|nd|rd|th)?(?: of)? (?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)|^(?:next |this )?(?:mon|tues|wednes|thurs|fri|satur|sun)day\b""", RegexOption.IGNORE_CASE)
        val EVERYTHING = Regex("""(?:forget|delete|erase) (?:everything|all of it|it all|all (?:my |the |your )?memor(?:y|ies))(?: .*)?""")
        val TAKE_BACK = Regex("""no|nope|undo(?: that| it)?|scratch that|cancel (?:that|it)|take that back""")
        val THAT = Regex("""(?:forget|delete|erase) (?:that|this|(?:what|that thing) i just (?:said|told you)|(?:the|that) last (?:one|thing|memory))(?: please)?""")
        val ABOUT = Regex("""forget (?!to\b|it$|about it\b)(?:about |that |(?:what|everything|anything) (?:i|you) (?:said|told you|know|remember|have)(?: about| on)? |the memory (?:about|of) )?(.+)""")
        val WHAT_DO_YOU_KNOW = Regex("""what (?:do|all do) you (?:know|remember|have)(?: (?:about|on) me)?|what have i (?:told you|asked you to remember)(?: to remember)?|tell me what you (?:know|remember) about me""")
        val IS = Regex("""(.+?) (?:is now|is|are) (.+)""", RegexOption.IGNORE_CASE)
        val ONLY_ONE = setOf("code", "password", "pin", "combination", "number", "address", "birthday", "anniversary", "appointment", "size", "deadline", "spot", "plate", "passcode", "username")
        val SMALL_WORDS = setOf(
            "the", "a", "an", "my", "your", "our", "his", "her", "their", "you", "we", "he", "she", "they", "it", "that", "this", "there", "is", "are", "was", "were", "of", "to", "in", "on", "at",
            "for", "and", "or", "about", "with", "me", "us", "be", "has", "have", "had", "do", "does", "did", "what", "said", "told", "please", "anymore",
        )
    }
}
