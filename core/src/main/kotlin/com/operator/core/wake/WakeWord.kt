package com.operator.core.wake

import com.operator.core.decision.DecisionTrigger

/**
 * Recognises Operator being spoken to by name.
 *
 * Until this existed, `DIRECT_ADDRESS` could only be produced by a physical button, so saying
 * "Operator, what are the colours in the rainbow" was judged by the *uninvited* rules - strict
 * floors, silence when unsure - and Operator said nothing. Being addressed by name is the most
 * natural way to ask something aloud, and it was the one route in that nothing listened for.
 *
 * Matching is deliberately loose on the edges and strict about position. The name must open a
 * sentence, because "the switchboard operator called" is not somebody addressing Operator, while
 * "operator, what time is it" plainly is. Transcription will also mangle it - "operator" arrives
 * as "Operator," or "operater" or "opperator" - so near-misses of the same shape are accepted.
 * The cost of a false positive is Operator answering something nobody asked; the cost of a false
 * negative is it ignoring you when you use its name, which is worse.
 */
object WakeWord {

    const val DEFAULT_NAME = "operator"

    /**
     * Words that may stand between the start of a sentence and the name: "Hey Operator", "OK so
     * Operator". Anything else in front means the name is being talked about - "the operator
     * called", "an operator told me" - which counting words could not tell apart.
     */
    private val OPENERS = setOf(
        "hey", "hi", "hello", "yo", "ok", "okay", "alright", "right", "excuse", "me", "please",
        "um", "uh", "er", "ah", "oh", "so", "and", "but", "now", "well", "actually", "there",
    )
    private const val MAX_OPENERS = 3

    /** Straight after the name, with no pause, these make it the subject of a remark. */
    private val TALKED_ABOUT = setOf(
        "error", "errors", "said", "says", "told", "called", "calls", "asked", "answered", "picked", "hung",
        "manual", "training", "license", "overload",
    )

    /** Words within one edit of the name that are nonetheless different, ordinary words. */
    private val NOT_THE_NAME = setOf("operators", "operator's")

    /**
     * The label the rolling transcript puts before a line: one word and a colon. Not just any text
     * before ": ", which threw away the address in "Operator, remind me: call the vet".
     */
    private val SPEAKER_PREFIX = Regex("^\\s*(\\p{L}+):\\s+")

    /** "Thanks, Operator." closes an exchange; replying to it would be one remark too many. */
    private val THANKS = Regex("""(ok(ay)?,? )?(many )?(thanks|thank you|cheers)( so much| very much| a lot| again)?""", RegexOption.IGNORE_CASE)

    private val WORD = Regex("[\\p{L}\\p{N}']+")
    private val SENTENCE_BREAK = Regex("(?<=[.!?…])\\s+")

    /** True when [line] addresses Operator, at the start of any sentence or as a closing ", Operator?". */
    fun isAddressed(line: String, name: String = DEFAULT_NAME): Boolean = locate(line, name) != null

    /**
     * Removes the address so the request reads as a question rather than a greeting. What was said
     * before the address belongs to whoever was being spoken to then, so it is dropped too: "That's
     * wild. Hey Operator, what time is it" asks only what time it is.
     *
     * A bare "Hey Operator." is returned as it stands; see [isBareAddress].
     */
    fun stripAddress(line: String, name: String = DEFAULT_NAME): String {
        val found = locate(line, name) ?: return withoutPrefix(line, name)
        return found.request.ifBlank { withoutPrefix(line, name) }
    }

    /** True when the name was said and nothing was asked: "Hey Operator." is getting its attention. */
    fun isBareAddress(line: String, name: String = DEFAULT_NAME): Boolean =
        locate(line, name)?.request?.isBlank() == true

    private class Address(val request: String)

    private fun withoutPrefix(line: String, name: String): String {
        val label = SPEAKER_PREFIX.find(line) ?: return line.trim()
        // "Operator: what time is it" is the name with odd punctuation, not a label.
        if (matches(label.groupValues[1], name)) return line.trim()
        return line.substring(label.range.last + 1).trim()
    }

    private fun locate(line: String, name: String): Address? {
        val body = withoutPrefix(line, name)
        if (body.isEmpty()) return null
        val sentences = body.split(SENTENCE_BREAK)

        // The last request wins: someone who asks twice is rephrasing. Saying the name again, or
        // thanking it, asks nothing and must not erase what was asked just before.
        var bare = false
        val after = ArrayDeque<String>()
        for (sentence in sentences.asReversed()) {
            val end = openingAddressEnd(sentence, name) ?: thankedThenAsked(sentence, name)
            if (end == null) {
                if (!isThanksTo(sentence, name)) after.addFirst(sentence)
                continue
            }
            val rest = sentence.substring(end).trimStart { !it.isLetterOrDigit() }
            val request = (listOf(rest) + after).filter { it.isNotBlank() }.joinToString(" ")
            if (request.isNotBlank()) return Address(request)
            bare = true
        }
        if (bare) return Address("")

        // "What time is it, Operator?" Only after a comma: "are you the operator?" is not an address.
        val last = sentences.last()
        val closing = WORD.findAll(last).lastOrNull() ?: return null
        if (!matches(closing.value, name)) return null
        val before = last.substring(0, closing.range.first).trimEnd()
        if (!before.endsWith(",")) return null
        val asked = before.trimEnd(',', ' ')
        return if (asked.isBlank() || THANKS.matches(asked)) null else Address(asked + last.substring(closing.range.last + 1).trim())
    }

    /** Index just past the name when the sentence opens with it, allowing [OPENERS] in front. */
    private fun openingAddressEnd(sentence: String, name: String): Int? {
        WORD.findAll(sentence).take(MAX_OPENERS + 1).forEach { word ->
            if (matches(word.value, name)) {
                var end = word.range.last + 1
                // "Hey Operator Operator, ..."
                while (true) {
                    val next = WORD.find(sentence, end)?.takeIf { matches(it.value, name) } ?: break
                    end = next.range.last + 1
                }
                // "Operator error caused the crash", "Operator said to hold": about one, not to one.
                val next = WORD.find(sentence, end)
                val touching = next != null && sentence.substring(end, next.range.first).isBlank()
                return if (touching && next.value.lowercase() in TALKED_ABOUT) null else end
            }
            if (word.value.lowercase() !in OPENERS) return null
            // "Hey there Operator" calls it; "there Operator goes again" is about it.
            if (word.value.equals("there", ignoreCase = true) && word.range.first == sentence.indexOfFirst { it.isLetterOrDigit() }) return null
        }
        return null
    }

    /** "Thanks Operator, what about tomorrow?" Only when something follows the thanks. */
    private fun thankedThenAsked(sentence: String, name: String): Int? {
        val called = WORD.findAll(sentence).take(MAX_OPENERS + 1).firstOrNull { matches(it.value, name) } ?: return null
        if (!THANKS.matches(sentence.substring(0, called.range.first).trim().trimEnd(','))) return null
        return (called.range.last + 1).takeIf { end -> sentence.substring(end).any { it.isLetterOrDigit() } }
    }

    private fun isThanksTo(sentence: String, name: String): Boolean {
        val last = WORD.findAll(sentence).lastOrNull() ?: return false
        return matches(last.value, name) && THANKS.matches(sentence.substring(0, last.range.first).trim().trimEnd(','))
    }

    /** The trigger a line deserves: addressing Operator by name is asking it directly. */
    fun triggerFor(line: String, fallback: DecisionTrigger = DecisionTrigger.AMBIENT, name: String = DEFAULT_NAME): DecisionTrigger =
        if (isAddressed(line, name)) DecisionTrigger.DIRECT_ADDRESS else fallback

    /**
     * A word counts when it is the name, or a near-miss of the same shape.
     *
     * One edit of tolerance, and only for words already close in length. Transcription errors on a
     * four-syllable word are common; accepting anything looser would start catching "operate" and
     * "operation", which appear in ordinary speech about machinery.
     */
    private fun matches(word: String, name: String): Boolean {
        val w = word.lowercase().trim { !it.isLetterOrDigit() }
        if (w == name) return true
        if (w in NOT_THE_NAME) return false
        if (kotlin.math.abs(w.length - name.length) > 1) return false
        return editDistanceAtMostOne(w, name)
    }

    /** Levenshtein distance <= 1, without building a matrix for two short words. */
    private fun editDistanceAtMostOne(a: String, b: String): Boolean {
        if (a == b) return true
        val (shorter, longer) = if (a.length <= b.length) a to b else b to a
        if (longer.length - shorter.length > 1) return false

        var i = 0
        var j = 0
        var edited = false
        while (i < shorter.length && j < longer.length) {
            if (shorter[i] == longer[j]) { i++; j++; continue }
            if (edited) return false
            edited = true
            if (shorter.length == longer.length) { i++; j++ } else { j++ }
        }
        return true
    }
}
