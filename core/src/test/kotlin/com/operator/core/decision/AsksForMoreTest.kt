package com.operator.core.decision

import com.operator.core.conversation.ConversationTracker
import com.operator.core.conversation.Turn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AsksForMoreTest {
    private val goingOn = listOf("Go on.", "Keep going.", "Continue.", "More.", "Tell me more.", "Why?", "And then?", "Give me more.", "The long version.", "Tell me more about that.", "Okay, go on please.")

    @Test
    fun `asking for more needs no name right after an answer`() = goingOn.forEach {
        assertTrue(AsksForMore.judge(it), it)
        val t = ConversationTracker()
        assertEquals(Turn.Ambient, t.onHeard(it.replace("?", "."), 500).let { turn -> if (turn is Turn.Question) turn else Turn.Ambient }, it)
        t.onOperatorFinished(1_000)
        assertTrue(t.onHeard(it, 3_000) is Turn.Question, it)
    }

    @Test
    fun `enough is enough, and then something else may be asked`() {
        fun after(line: String) = ConversationTracker().apply { onOperatorFinished(1_000) }.onHeard(line, 3_000)
        listOf("No more.", "Enough!", "That is enough.", "Okay, that's enough.", "No more, thanks.", "That's all, thank you.", "Stop, please.").forEach { assertEquals(Turn.Dismissed, after(it), it); assertFalse(AsksForMore.judge(it), it) }
        assertTrue(after("No, more.") is Turn.Question)
        listOf("That's enough about that, what about tomorrow?", "Okay, that's enough. What about Sunday").forEach { assertEquals(Turn.Question(it, unnamed = true), after(it), it) }
        listOf("That's enough salt for the soup, I think.", "Go ahead.", "Carry on.", "Enough people came.", "That's enough, tell him to stop.").forEach { assertEquals(Turn.Ambient, after(it), it) }
    }

    @Test
    fun `some things take longer to answer`() =
        listOf("How do I change a tire?", "Explain how tides work", "Can you explain inflation?", "Give me a recipe for chili", "Tell me a story", "Describe it in detail").forEach { assertTrue(AsksForMore.judge(it), it) }

    @Test
    fun `a new question is not asking for more`() = listOf(
        "How do you spell necessary?", "Tell me more about the weather in Denver", "Does the rain continue tomorrow?", "Should I go on the trip?",
        "What else is on at the Stiefel tonight?", "How do you say thank you in Spanish?", "Why is the sky blue?", "Do they have more chairs?",
    ).forEach { assertFalse(AsksForMore.judge(it), it) }
}
