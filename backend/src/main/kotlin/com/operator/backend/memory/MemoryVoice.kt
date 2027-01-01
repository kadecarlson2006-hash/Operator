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
 * Forgetting something found by its words is checked first, because the words may have been misheard
 * and a deletion cannot be undone. Forgetting what was stored a moment ago is not.
 */
class MemoryVoice(
    private val engine: MemoryWriteEngine,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private class Held(val memory: Memory, val untilMillis: Long)

    /** The one a "yes" would delete. */
    private var pending: Held? = null
    private var justStored: Held? = null

    /** Null when this is not about memory. */
    suspend fun answer(question: String, mode: OperatorMode, sourceReference: String? = null): MemoryReply? = try {
        reply(question, mode, sourceReference)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalArgumentException) {
        MemoryReply("I can't store that in this mode.")
    } catch (e: Exception) {
        log.warn("Memory command failed: {}", e::class.simpleName)
        MemoryReply("Sorry, I couldn't do that. My memory isn't answering.")
    }

    private suspend fun reply(question: String, mode: OperatorMode, sourceReference: String?): MemoryReply? {
        val q = question.lowercase().replace('’', '\'').trim { !it.isLetterOrDigit() }.replace(POLITE, "")
        val waiting = pending?.takeIf { clock() <= it.untilMillis }?.memory
        pending = null
        if (waiting != null) {
            if (YES.containsMatchIn(q)) return forget(waiting, "Forgotten.")
            if (NO.containsMatchIn(q)) return MemoryReply("Okay, I'll keep it.")
        }
        if (EVERYTHING.matches(q)) return MemoryReply("I only forget one thing at a time. Tell me which.")
        if (THAT.matches(q)) {
            val last = justStored?.takeIf { clock() <= it.untilMillis }?.memory ?: return MemoryReply("Tell me what to forget, like: forget the garage code.")
            return forget(last, "Forgotten: ${last.aloud()}.")
        }
        ABOUT.matchEntire(q)?.groupValues?.get(1)?.let { subject ->
            val words = words(subject).ifEmpty { return null }
            val found = find(words, mode)
            val first = found.firstOrNull() ?: return MemoryReply("I don't have anything about ${SecondPerson.of(subject)}.")
            pending = Held(first, clock() + ANSWER_MILLIS)
            return MemoryReply(if (found.size == 1) "Forget that ${first.aloud()}?" else "I have ${found.size} things about that. Forget that ${first.aloud()}?")
        }
        if (WHAT_DO_YOU_KNOW.matches(q)) return MemoryReply(summary(mode))

        val command = engine.detect(question) ?: return null
        replaced(command, mode)?.let { return it }
        val stored = engine.write(command, mode = mode, sourceReference = sourceReference)
        justStored = Held(stored.memory, clock() + RECENT_MILLIS)
        return MemoryReply(stored.confirmation)
    }

    private suspend fun forget(memory: Memory, said: String): MemoryReply {
        engine.store.delete(DEFAULT_USER_ID, UUID.fromString(memory.id))
        justStored = null
        return MemoryReply(said, forgot = true)
    }

    /**
     * "The garage code is 5521" when it was 4417: the newer one wins, or both would be recalled. Only
     * for what there is one of. "Dana is my sister" does not contradict "Dana is allergic to nuts".
     */
    private suspend fun replaced(command: ExplicitMemoryCommand, mode: OperatorMode): MemoryReply? {
        val (subject, value) = fact(command.content) ?: return null
        val old = find(words(subject), mode).firstOrNull { m -> fact(m.content)?.let { it.first == subject && !it.second.equals(value, ignoreCase = true) } == true } ?: return null
        val changed = engine.replace(old, command.content)
        justStored = Held(changed, clock() + RECENT_MILLIS)
        return MemoryReply("Updated. It was ${SecondPerson.of(fact(old.content)!!.second)}.")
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
        val said = all.take(SAID_ALOUD).joinToString(". ") { it.aloud().replaceFirstChar(Char::titlecase) }
        val count = if (all.size >= MOST) "at least $MOST" else "${all.size}"
        return if (all.size <= SAID_ALOUD) "$said." else "I remember $count things. The latest: $said."
    }

    private fun scopes(mode: OperatorMode) = MemoryScopePolicy.allowedScopes(mode, RetrievalTrigger.DIRECT_REQUEST)

    private fun Memory.aloud(): String = SecondPerson.of(content.trim().trimEnd('.')).let { s ->
        // Stored with a capital, and said here in the middle of a sentence. Names keep theirs.
        if (s.substringBefore(' ').lowercase() in SMALL_WORDS) s.replaceFirstChar(Char::lowercase) else s
    }

    private fun words(text: String): List<String> = text.lowercase().split(Regex("[^\\p{L}\\p{N}']+"))
        .filter { it.length > 1 && it !in SMALL_WORDS }.map { it.removeSuffix("'s").let { w -> if (w.length > 3) w.removeSuffix("s") else w } }.distinct()

    private companion object {
        val log = LoggerFactory.getLogger(MemoryVoice::class.java)
        const val ANSWER_MILLIS = 30_000L
        const val RECENT_MILLIS = 10 * 60_000L
        const val MOST = 200
        const val SAID_ALOUD = 3
        val POLITE = Regex("""^(?:(?:please|can you|could you|would you|okay|ok|and|now|i want you to),? )+""")
        val YES = Regex("""^(yes|yeah|yep|yup|sure|do it|go ahead|please do|correct|right|that's right|that one)\b""")
        val NO = Regex("""^(no|nope|don't|keep it|wait|not that)\b""")
        val EVERYTHING = Regex("""(?:forget|delete|erase) (?:everything|all of it|it all|all (?:my |the |your )?memor(?:y|ies))(?: .*)?""")
        val THAT = Regex("""(?:forget|delete|erase) (?:that|this|(?:what|that thing) i just (?:said|told you)|(?:the|that) last (?:one|thing|memory))(?: please)?""")
        val ABOUT = Regex("""forget (?!to\b|it$|about it$)(?:about |that |(?:what|everything|anything) (?:i|you) (?:said|told you|know|remember|have)(?: about| on)? |the memory (?:about|of) )?(.+)""")
        val WHAT_DO_YOU_KNOW = Regex("""what (?:do|all do) you (?:know|remember|have)(?: (?:about|on) me)?|what have i (?:told you|asked you to remember)(?: to remember)?|tell me what you (?:know|remember) about me""")
        val IS = Regex("""(.+?) (?:is now|is|are) (.+)""", RegexOption.IGNORE_CASE)
        val ONLY_ONE = setOf("code", "password", "pin", "combination", "number", "address", "birthday", "anniversary", "appointment", "size", "deadline", "spot", "plate", "passcode", "username")
        val SMALL_WORDS = setOf(
            "the", "a", "an", "my", "your", "our", "his", "her", "their", "you", "we", "he", "she", "they", "it", "that", "this", "there", "is", "are", "was", "were", "of", "to", "in", "on", "at",
            "for", "and", "or", "about", "with", "me", "us", "be", "has", "have", "had", "do", "does", "did", "what", "said", "told", "please", "anymore",
        )
    }
}
