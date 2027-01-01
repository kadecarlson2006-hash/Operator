package com.operator.backend.memory

import com.operator.core.model.OperatorMode
import com.operator.core.tools.SecondPerson
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory
import java.util.UUID

/** What was done about a memory and what to say about it. [forgot] tells the phone to forget too. */
data class MemoryReply(val text: String, val forgot: Boolean = false)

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

    /** Null when this is not about memory. */
    suspend fun answer(question: String, mode: OperatorMode, sourceReference: String? = null, named: Boolean = true): MemoryReply? = try {
        reply(question, mode, sourceReference, named)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalArgumentException) {
        MemoryReply("I can't store that in this mode.")
    } catch (e: Exception) {
        log.warn("Memory command failed: {}", e::class.simpleName)
        MemoryReply("Sorry, I couldn't do that. My memory isn't answering.")
    }

    private suspend fun reply(question: String, mode: OperatorMode, sourceReference: String?, named: Boolean): MemoryReply? {
        val q = question.lowercase().replace('’', '\'').trim { !it.isLetterOrDigit() }.replace(POLITE, "").replace(AFTERTHOUGHT, "")
        if (!named) return if (isCommand(q, question)) MemoryReply(NAME_FIRST) else null
        val waiting = pending?.takeIf { clock() <= it.untilMillis }
        val stored = justStored?.takeIf { clock() <= it.untilMillis }?.memory
        pending = null
        justStored = null
        if (waiting != null) {
            // The whole of it has to be a yes: "right now, what's the temperature" is not one.
            if (YES.matches(q)) return if (waiting.outdated) setAside(waiting.memory) else forget(waiting.memory)
            if (NO.matches(q)) return MemoryReply("Okay, I'll keep it.")
        }
        if (EVERYTHING.matches(q)) return MemoryReply("I've dropped this conversation. Saved memories I only forget one at a time. Tell me which.", forgot = true)
        if (THAT.matches(q)) return if (stored != null) forget(stored) else MemoryReply("I've dropped this conversation. Nothing saved has changed.", forgot = true)
        ABOUT.matchEntire(q)?.groupValues?.get(1)?.let { subject ->
            val words = words(subject).ifEmpty { return null }
            val found = find(words, mode)
            val named = SecondPerson.of(subject)
            if (found.size > 1) return MemoryReply("I have ${found.size} things about $named. Tell me more of the one to forget.")
            pending = Held(found.firstOrNull() ?: return MemoryReply("I don't have anything about $named."), clock() + ANSWER_MILLIS)
            return MemoryReply("Forget what I have about $named? Say: Operator, yes.")
        }
        if (WHAT_DO_YOU_KNOW.matches(q)) return MemoryReply(summary(mode))

        val command = engine.detect(question) ?: return if (engine.saysTooLittle(question)) MemoryReply("Tell me the whole thing, like: remember the gate sticks when it rains.") else null
        val done = engine.write(command, mode = mode, sourceReference = sourceReference)
        if (done.updatedExisting) return MemoryReply(done.confirmation)
        justStored = Held(done.memory, clock() + RECENT_MILLIS)
        val old = outdatedBy(done.memory, mode) ?: return MemoryReply(done.confirmation)
        pending = Held(old, clock() + ANSWER_MILLIS, outdated = true)
        return MemoryReply("${done.confirmation} I also have an older ${fact(old.content)!!.first}. To drop the old one, say: Operator, yes.")
    }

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
        val whole = words.map { Regex("\\b${Regex.escape(it)}", RegexOption.IGNORE_CASE) }
        return engine.store.search(DEFAULT_USER_ID, MemorySearch(text = longest, privacyScopes = scopes(mode), limit = MOST))
            .filter { m -> whole.all { it.containsMatchIn(m.content) } }.sortedByDescending { it.createdAt }
    }

    private suspend fun summary(mode: OperatorMode): String {
        val all = engine.store.search(DEFAULT_USER_ID, MemorySearch(privacyScopes = scopes(mode), limit = MOST)).sortedByDescending { it.createdAt }
        if (all.isEmpty()) return "You haven't asked me to remember anything."
        val said = all.take(SAID_ALOUD).joinToString(". ") { (secret(it) ?: it.aloud()).replaceFirstChar(Char::titlecase) }
        val count = if (all.size >= MOST) "at least $MOST" else "${all.size}"
        return if (all.size <= SAID_ALOUD) "$said." else "I remember $count things. The latest: $said."
    }

    /** Codes and passwords are named and not said. To hear one it has to be asked for. */
    private fun secret(memory: Memory): String? = fact(memory.content)?.first?.takeIf { it.split(' ').last() in SECRETS }?.let { "I have your $it" }

    private fun scopes(mode: OperatorMode) = MemoryScopePolicy.allowedScopes(mode, RetrievalTrigger.DIRECT_REQUEST)

    private fun Memory.aloud(): String = SecondPerson.of(content.trim().trimEnd('.')).let { s ->
        // Stored with a capital, and said here in the middle of a sentence. Names keep theirs.
        if (s.substringBefore(' ').lowercase() in SMALL_WORDS) s.replaceFirstChar(Char::lowercase) else s
    }

    private fun words(text: String): List<String> = text.lowercase().split(Regex("[^\\p{L}\\p{N}']+"))
        .filter { it.length > 1 && it !in SMALL_WORDS }.map { it.removeSuffix("'s").let { w -> if (w.length > 3) w.removeSuffix("s") else w } }.distinct()

    internal companion object {
        val log = LoggerFactory.getLogger(MemoryVoice::class.java)
        const val ANSWER_MILLIS = 30_000L
        const val RECENT_MILLIS = 60_000L
        const val NAME_FIRST = "Say my name first, and I'll do that."
        const val MOST = 200
        const val SAID_ALOUD = 3
        val POLITE = Regex("""^(?:(?:please|can you|could you|would you|okay|ok|and|now|i want you to),? )+""")
        val AFTERTHOUGHT = Regex(""",? (?:please|okay|ok|will you|would you)$""")
        val YES = Regex("""(?:yes|yeah|yep|yup|sure)(?:,? (?:do it|forget it|drop it|go ahead|that's right|drop the old one))?|do it|go ahead|please do|correct|that's right""")
        val NO = Regex("""(?:no|nope)(?:,? (?:don't|keep it|keep both|thanks|leave it))?|don't|keep it|keep both|wait|not that(?: one)?|leave it""")
        val DATE = Regex("""\b(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]* \d{1,2}\b|\b\d{1,2}(?:st|nd|rd|th)?(?: of)? (?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)|^(?:next |this )?(?:mon|tues|wednes|thurs|fri|satur|sun)day\b""", RegexOption.IGNORE_CASE)
        val EVERYTHING = Regex("""(?:forget|delete|erase) (?:everything|all of it|it all|all (?:my |the |your )?memor(?:y|ies))(?: .*)?""")
        val THAT = Regex("""(?:forget|delete|erase) (?:that|this|(?:what|that thing) i just (?:said|told you)|(?:the|that) last (?:one|thing|memory))(?: please)?""")
        val ABOUT = Regex("""forget (?!to\b|it$|about it$)(?:about |that |(?:what|everything|anything) (?:i|you) (?:said|told you|know|remember|have)(?: about| on)? |the memory (?:about|of) )?(.+)""")
        val WHAT_DO_YOU_KNOW = Regex("""what (?:do|all do) you (?:know|remember|have)(?: (?:about|on) me)?|what have i (?:told you|asked you to remember)(?: to remember)?|tell me what you (?:know|remember) about me""")
        val IS = Regex("""(.+?) (?:is now|is|are) (.+)""", RegexOption.IGNORE_CASE)
        val ONLY_ONE = setOf("code", "password", "pin", "combination", "number", "address", "birthday", "anniversary", "appointment", "size", "deadline", "spot", "plate", "passcode", "username")
        val SECRETS = setOf("code", "password", "pin", "combination", "number", "passcode", "username")
        val SMALL_WORDS = setOf(
            "the", "a", "an", "my", "your", "our", "his", "her", "their", "you", "we", "he", "she", "they", "it", "that", "this", "there", "is", "are", "was", "were", "of", "to", "in", "on", "at",
            "for", "and", "or", "about", "with", "me", "us", "be", "has", "have", "had", "do", "does", "did", "what", "said", "told", "please", "anymore",
        )
    }
}
