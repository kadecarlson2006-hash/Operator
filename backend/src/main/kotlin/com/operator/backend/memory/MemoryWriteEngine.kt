package com.operator.backend.memory

import com.operator.backend.ai.ProviderError
import com.operator.core.wake.WakeWord
import com.operator.backend.ai.AIProviderException
import com.operator.backend.ai.EmbeddingProvider
import com.operator.core.memory.MemoryType
import com.operator.core.model.OperatorMode
import org.slf4j.LoggerFactory
import java.util.UUID

/** What an explicit memory command turned into. */
data class MemoryWriteResult(
    val memory: Memory,
    val updatedExisting: Boolean,
    val embedded: Boolean,
    val confirmation: String,
)

/** A recognised "remember that…" command and the fact it carries. */
data class ExplicitMemoryCommand(val content: String, val phrase: String)

/**
 * The explicit-memory path: the user says "remember that X" and X is stored (ADR-027).
 *
 * Command detection is deterministic string matching, not a model call. Two reasons: the brief
 * requires explicit user commands to be treated as high confidence, and a phrase the user
 * deliberately spoke should never be lost to a model's judgement, or cost a round trip. Detection
 * happens before any model call, so storing a memory is fast and free.
 *
 * The flow follows the brief: extract, normalise, look for a duplicate, create or update, embed,
 * confirm briefly.
 */
class MemoryWriteEngine(
    internal val store: MemoryStore,
    private val embeddings: EmbeddingProvider,
) {

    /** Returns the fact to store, or null when this is an ordinary question. */
    fun detect(input: String): ExplicitMemoryCommand? = read(input)?.takeIf { isWhole(it.content) }

    /** "Remember it", "note that down": a command with nothing in it worth keeping. */
    fun saysTooLittle(input: String): Boolean = read(input)?.let { !isWhole(it.content) } ?: false

    private fun read(input: String): ExplicitMemoryCommand? {
        // "Remember: buy milk" looks like a speaker's label, and lost the very word that matters.
        val said = input.trim().takeIf { i -> TRIGGERS.any { i.startsWith(it, ignoreCase = true) } } ?: WakeWord.stripAddress(input)
        val politely = POLITELY.find(said)
        // "Can you remember that the gate sticks?" is a request for all its question mark, but
        // "can you remember that guy's name?" is not.
        val trimmed = said.substring(politely?.range?.last?.plus(1) ?: 0)
            .let { if (politely != null && it.split(' ').size >= FEWEST_WORDS_IN_A_FACT) it.trimEnd('?', ' ') else it }
        val lower = trimmed.lowercase().replace('’', '\'')
        val phrase = TRIGGERS.firstOrNull { lower.startsWith(it) } ?: return null
        val rest = trimmed.substring(phrase.length)
        // "Remembering names is hard" opens with the letters of the command, not the word.
        if (rest.firstOrNull()?.isLetterOrDigit() == true) return null
        // "Remember when we went to Paris?" is reminiscing, and "remember what I said?" is a question.
        if (trimmed.endsWith("?") || (phrase == "remember" && QUESTION_AFTER_REMEMBER.containsMatchIn(rest))) return null
        if (REMINISCING.containsMatchIn(rest) && !IS.containsMatchIn(rest)) return null
        // Something to do is a reminder, which the phone keeps. Stored here it would never be said.
        if (TO_DO.containsMatchIn(rest) && (phrase == "remember" || phrase.endsWith("forget"))) return null
        val content = normalise(rest)
        // "Make a note", "keep that in mind": of what?
        if (content.isBlank()) return if (phrase == "remember") null else ExplicitMemoryCommand("it", phrase)
        return ExplicitMemoryCommand(content, phrase)
    }

    private fun isWhole(content: String): Boolean {
        val words = content.lowercase().split(' ')
        // "The gate code is", and then a pause. The code alone would come next, as a line of its own.
        val last = words.last().trimEnd('.', ',')
        // "Where the car is" and "vitamin A" are whole.
        if (last in LEFT_HANGING && !(last == "is" && WH.containsMatchIn(content)) && !content.trimEnd('.').endsWith(" A")) return false
        if (words.last() in NEEDS_A_VALUE && !IS.containsMatchIn(content)) return false
        return !NOTHING_SAID.containsMatchIn(content) && (words.size > 2 || words.size == 2 && words[0] !in setOf("the", "a", "my", "our", "that", "this"))
    }

    suspend fun write(
        command: ExplicitMemoryCommand,
        userId: UUID = DEFAULT_USER_ID,
        mode: OperatorMode = OperatorMode.ACTIVE,
        sourceReference: String? = null,
    ): MemoryWriteResult {
        val scope = MemoryScopePolicy.defaultWriteScope(mode)
        require(MemoryScopePolicy.mayWrite(mode, scope)) { "writing is not permitted in $mode" }

        val person = store.listPeople(userId).firstOrNull { p ->
            (listOf(p.name) + p.aliases).any { it.isNotBlank() && Regex("\\b${Regex.escape(it)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(command.content) }
        }
        val project = store.listProjects(userId).firstOrNull { command.content.contains(it.name, ignoreCase = true) }

        val candidate = NewMemory(
            memoryType = classify(command.content, person != null),
            content = command.content,
            sourceType = SourceType.EXPLICIT_USER,
            sourceReference = sourceReference,
            importance = EXPLICIT_IMPORTANCE,
            confidence = EXPLICIT_CONFIDENCE,
            personId = person?.id,
            projectId = project?.id,
            privacyScope = scope,
        )

        var updatedExisting = false
        val stored = try {
            store.create(userId, candidate)
        } catch (e: DuplicateMemoryException) {
            // Saying it again is a reaffirmation, not an error: refresh confidence and importance.
            updatedExisting = true
            store.update(
                userId, UUID.fromString(e.existingId),
                MemoryUpdate(confidence = EXPLICIT_CONFIDENCE, importance = EXPLICIT_IMPORTANCE, isActive = true),
            )
        }

        val embedded = embed(userId, stored)
        return MemoryWriteResult(stored, updatedExisting, embedded, confirmation(updatedExisting, stored.id))
    }

    private suspend fun embed(userId: UUID, memory: Memory): Boolean {
        if (!embeddings.available) return false
        val model = embeddings.modelId ?: return false
        return try {
            val vector = embeddings.embed(listOf(memory.content)).firstOrNull() ?: return false
            store.putEmbedding(userId, UUID.fromString(memory.id), EmbeddingInput(model, vector))
            true
        } catch (e: AIProviderException) {
            // A stored memory without a vector is still findable lexically; never lose the write.
            log.warn("Stored memory {} without an embedding: {}", memory.id, ProviderError.forLog(e.message))
            false
        }
    }

    /**
     * Deliberately shallow typing. A wrong guess here is visible and correctable in the memory
     * screen, whereas a model call would add latency and a new way to be wrong.
     */
    private fun classify(content: String, mentionsPerson: Boolean): MemoryType {
        val lower = content.lowercase()
        return when {
            COMMITMENT_CUES.any { it in lower } -> MemoryType.COMMITMENT
            DECISION_CUES.any { it in lower } -> MemoryType.DECISION
            GOAL_CUES.any { it in lower } -> MemoryType.GOAL
            PREFERENCE_CUES.any { it in lower } -> MemoryType.PREFERENCE
            mentionsPerson -> MemoryType.PERSON
            else -> MemoryType.LONG_TERM_MEMORY
        }
    }

    /** Short, in character, and never chatty. */
    private fun confirmation(updated: Boolean, id: String): String {
        if (updated) return "I had that already."
        val index = (id.hashCode().toLong() and 0xFFFF).toInt() % CONFIRMATIONS.size
        return CONFIRMATIONS[index]
    }

    private fun normalise(raw: String): String =
        raw.trim()
            .trimStart(':', ',', '-', ' ')
            .replace(Regex("\\s+"), " ")
            .trimEnd('.', ',', ';')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

    internal companion object {
        val log = LoggerFactory.getLogger(MemoryWriteEngine::class.java)
        const val EXPLICIT_IMPORTANCE = 0.8f
        val QUESTION_AFTER_REMEMBER = Regex("""^\s+(when|what|who|where|why|how|if|whether)\b""", RegexOption.IGNORE_CASE)
        val POLITELY = Regex("""^(?:(?:please|okay|ok|hey|and|so|now|also|(?:can|could|would|will) you(?: please)?|i (?:want|need) you to|i'd like you to),?\s+)+""", RegexOption.IGNORE_CASE)
        const val FEWEST_WORDS_IN_A_FACT = 5

        /** "Remember that time we went to Paris": a story starting, not a fact to keep. */
        val REMINISCING = Regex("""^\s+(the |that )?(time|day|night|trip|summer|winter|guy|girl|man|woman|lady|place|song|movie|one)\s+(we|i|you|he|she|they|when|in|at|from|with|who|that)\b""", RegexOption.IGNORE_CASE)
        val IS = Regex("""\b(is|are|was|has|needs|likes)\b""", RegexOption.IGNORE_CASE)
        val TO_DO = Regex("""^,?\s+to\s""", RegexOption.IGNORE_CASE)
        val NOTHING_SAID = Regex("""^(for (me|us|later|next time)|down|it|this|that|me|everything|all of (it|that))( please| for me| down| later)*$""", RegexOption.IGNORE_CASE)
        /** "My wife's birthday" says nothing until it says when. */
        val WH = Regex("""\b(?:where|what|who|when|how|which)\b""", RegexOption.IGNORE_CASE)
        val LEFT_HANGING = setOf("is", "was", "were", "at", "the", "a", "an", "my", "our", "of", "and", "or", "because")
        val NEEDS_A_VALUE = setOf("birthday", "anniversary", "code", "password", "pin", "number", "address", "appointment", "name", "size")
        const val EXPLICIT_CONFIDENCE = 0.95f

        /** Longest first, so "remember that" wins over "remember". */
        val TRIGGERS = listOf(
            "don't let me forget that", "dont let me forget that", "don't let me forget", "dont let me forget",
            "remember that", "remember this", "remember", "make a note that", "make a note of", "make a note",
            "note that", "store this", "store that", "keep in mind that", "keep in mind", "keep that in mind", "keep this in mind", "don't forget that", "dont forget that",
        ).sortedByDescending { it.length }

        val CONFIRMATIONS = listOf("Stored.", "Understood.", "Consider it remembered.", "Noted.")
        val COMMITMENT_CUES = listOf("promised", "i will", "i'll", "by friday", "by monday", "deadline", "owe", "due")
        val DECISION_CUES = listOf("decided", "we are not", "i am not", "not buying", "chose", "going with")
        val GOAL_CUES = listOf("goal", "aim to", "want to ship", "target")
        val PREFERENCE_CUES = listOf("prefer", "likes", "dislikes", "hates", "favourite", "favorite")
    }
}
