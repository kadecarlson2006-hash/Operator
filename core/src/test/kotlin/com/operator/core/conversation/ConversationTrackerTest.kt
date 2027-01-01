package com.operator.core.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConversationTrackerTest {

    private val tracker = ConversationTracker()

    @Test
    fun `asked in one breath`() {
        assertEquals(
            Turn.Question("what's the weather in Salina today"),
            tracker.onHeard("Hey Operator, what's the weather in Salina today", 0, 2_000),
        )
    }

    @Test
    fun `the name, a pause, then the question`() {
        // The failure this exists for: two utterances, and the second has no name in it.
        assertEquals(Turn.Attention, tracker.onHeard("Hey Operator.", 0, 800))
        assertEquals(Turn.Question("who do the Chiefs play next"), tracker.onHeard("who do the Chiefs play next", 3_000, 5_000))
    }

    @Test
    fun `after the bare name anything counts, but not forever`() {
        tracker.onHeard("Operator", 0, 500)
        assertEquals(Turn.Ambient, tracker.onHeard("pass the salt", 20_000))
        tracker.onHeard("Operator", 30_000, 30_500)
        assertEquals(Turn.Question("the capital of France"), tracker.onHeard("the capital of France", 32_000))
    }

    @Test
    fun `the name buys one question, not every line that follows`() {
        tracker.onHeard("Operator", 0, 500)
        tracker.onHeard("what time is it", 1_000, 2_000)
        assertEquals(Turn.Ambient, tracker.onHeard("anyway I told her no", 6_000))
    }

    @Test
    fun `a follow-up needs no name`() {
        tracker.onHeard("Operator, what's the weather in Salina", 0, 2_000)
        tracker.onOperatorFinished(9_000)
        assertEquals(Turn.Question("what about tomorrow", unnamed = true), tracker.onHeard("what about tomorrow", 11_000, 12_000))
        tracker.onOperatorFinished(18_000)
        assertEquals(Turn.Question("And Kansas City?", unnamed = true), tracker.onHeard("And Kansas City?", 20_000))
    }

    @Test
    fun `the room going back to talking is not a follow-up`() {
        tracker.onOperatorFinished(0)
        assertEquals(Turn.Ambient, tracker.onHeard("see, I told you it would rain", 2_000))
        assertEquals(Turn.Ambient, tracker.onHeard("what about dinner", 30_000), "the window has closed")
    }

    @Test
    fun `a pause inside a question is the same question`() {
        assertEquals(Turn.Question("what's the weather"), tracker.onHeard("Operator, what's the weather", 0, 1_500))
        assertEquals(
            Turn.Question("what's the weather in Kansas City tomorrow", continues = true),
            tracker.onHeard("in Kansas City tomorrow", 2_400, 3_500),
        )
        assertEquals(Turn.Ambient, tracker.onHeard("did you feed the dog", 9_000), "long after, it is someone else's sentence")
    }

    @Test
    fun `once the answer starts the question is closed`() {
        tracker.onHeard("Operator, what's the weather", 0, 1_500)
        tracker.onAnswering()
        assertEquals(Turn.Ambient, tracker.onHeard("in here it's freezing", 2_000))
    }

    @Test
    fun `never mind means never mind`() {
        tracker.onHeard("Operator", 0, 500)
        assertEquals(Turn.Dismissed, tracker.onHeard("Never mind.", 1_500))
        assertEquals(Turn.Ambient, tracker.onHeard("what time is dinner", 3_000), "and the window is closed")
        assertEquals(Turn.Dismissed, tracker.onHeard("Operator, stop.", 10_000))
        tracker.onOperatorFinished(20_000)
        assertEquals(Turn.Ambient, tracker.onHeard("Thank you.", 21_000), "which a knock is written down as")
        assertEquals(Turn.Question("what about tomorrow?", unnamed = true), tracker.onHeard("what about tomorrow?", 23_000), "so it ends nothing")
    }

    @Test
    fun `spoken in time counts however late the transcript is judged`() {
        tracker.onHeard("Operator", 0, 500)
        assertTrue(tracker.attentive(8_000))
        assertEquals(Turn.Question("what time is it"), tracker.onHeard("what time is it", 8_400, 12_000))
        assertFalse(tracker.attentive(13_000))
    }

    @Test
    fun `ordinary talk is ambient`() {
        assertEquals(Turn.Ambient, tracker.onHeard("what time is dinner?", 0))
        assertEquals(Turn.Ambient, tracker.onHeard("the operator called back", 1_000))
        assertEquals(Turn.Ambient, tracker.onHeard("  ", 2_000))
    }

    @Test
    fun `the room cannot keep adding to a question`() {
        val t = ConversationTracker()
        assertEquals(Turn.Question("what's the weather?"), t.onHeard("Hey Operator, what's the weather?", 0, 1_500))
        assertEquals(Turn.Ambient, t.onHeard("lol that is so funny dude", 1_900, 2_900))
        val open = ConversationTracker()
        open.onHeard("Hey Operator, what's the weather in", 0, 1_500)
        assertEquals(Turn.Question("what's the weather in Salina", continues = true), open.onHeard("Salina", 2_000, 2_500))
        assertEquals(Turn.Ambient, open.onHeard("yeah I know right", 2_700, 3_200))
        assertEquals(Turn.Ambient, open.onHeard("anyway where were we", 3_300, 4_000))
    }

    @Test
    fun `a second half joins even after the transcriber closed the first`() {
        val t = ConversationTracker()
        t.onHeard("Operator, what's the weather?", 0, 1_500)
        assertEquals(Turn.Question("what's the weather? In Kansas City.", continues = true), t.onHeard("In Kansas City.", 2_200, 3_000))
    }

    @Test
    fun `thanks closes nothing it should not, and fragments follow up`() {
        val t = ConversationTracker()
        assertEquals(Turn.Question("what's the weather."), t.onHeard("Hey Operator what's the weather. Thanks, Operator.", 0, 2_000))
        val u = ConversationTracker()
        assertEquals(Turn.Ambient, u.onHeard("Thanks, Operator.", 0, 1_000))
        assertEquals(Turn.Ambient, u.onHeard("so anyway I told Dana the price", 2_000, 4_000))
        for (line in listOf("and tomorrow", "in Kansas City")) {
            val v = ConversationTracker().apply { onOperatorFinished(0) }
            assertEquals(Turn.Question(line, unnamed = true), v.onHeard(line, 1_000, 2_000))
        }
        val w = ConversationTracker()
        assertEquals(Turn.Dismissed, w.onHeard("Hey Operator, stop talking", 0, 1_000))
    }

    @Test
    fun `a name the phone heard but the transcript mangled is still an address`() {
        fun heard(line: String, named: Boolean = true) = ConversationTracker().onHeard(line, 0, 1_000, named)
        assertEquals(Turn.Question("what's the weather?", byEar = true), heard("Hey operate her, what's the weather?"))
        assertEquals(Turn.Question("what time is it", byEar = true), heard("Opera Tor, what time is it"))
        assertEquals(Turn.Attention, heard("Hey operate her."))
        assertEquals(Turn.Ambient, heard("Hey operate her, what's the weather?", named = false))
        // What the phone is known to mistake for the name.
        listOf("We went to the opera tonight.", "He is a proper actor, honestly.", "The operation went fine, thanks.",
            "Operation was fine.", "Cooperate with her and it will be over sooner.").forEach { assertEquals(Turn.Ambient, heard(it), it) }
    }

    @Test
    fun `only a question that used the name says so`() {
        fun unnamed(t: Turn) = (t as Turn.Question).unnamed
        val t = ConversationTracker()
        assertFalse(unnamed(t.onHeard("Operator, what is that?", 0, 1_000)))
        t.onOperatorFinished(5_000)
        assertTrue(unnamed(t.onHeard("What's that?", 6_000, 7_000)), "a bystander or a television, for all anyone knows")
        assertTrue(unnamed(t.onHeard("In the corner.", 7_500, 8_000)), "and adding to it does not change that")
        t.onHeard("Hey Operator.", 30_000, 30_500)
        assertFalse(unnamed(t.onHeard("what am I looking at", 32_000, 33_000)))
        assertFalse(unnamed(ConversationTracker().onHeard("Hey operate her, what is this?", 0, 1_000, named = true)))
    }

    @Test
    fun `a question ending in that is finished`() {
        val t = ConversationTracker()
        t.onHeard("Operator, what is that?", 0, 1_000)
        assertEquals(Turn.Ambient, t.onHeard("Lovely day.", 2_000, 2_500))
    }

    @Test
    fun `a question from Operator can be answered in a word, once, and only while it is waiting`() {
        fun asked() = ConversationTracker().apply { expectReply(); onOperatorFinished(0) }
        assertEquals(Turn.Question("Salina.", unnamed = true, reply = true), asked().onHeard("Salina.", 1_000, 1_500))
        assertEquals(Turn.Question("Salina", reply = true), asked().onHeard("Operator, Salina", 1_000, 1_500))
        assertEquals(Turn.Ambient, ConversationTracker().apply { onOperatorFinished(0) }.onHeard("Salina.", 1_000, 1_500))
        assertEquals(Turn.Ambient, asked().onHeard("I was telling your brother about it yesterday", 1_000, 2_500))
        asked().let { t ->
            t.onHeard("Salina.", 1_000, 1_500)
            t.onOperatorFinished(5_000)
            assertEquals(Turn.Ambient, t.onHeard("Lovely day.", 6_000, 6_500))
        }
        listOf<(ConversationTracker) -> Unit>({ it.reset() }, { it.onHeard("never mind", 1_000, 1_200) }, { it.onHeard("Lovely day.", 20_000, 21_000) }, { it.onAnswering() }).forEach { ends ->
            asked().let { t -> ends(t); t.onOperatorFinished(30_000); assertEquals(Turn.Ambient, t.onHeard("Lovely day.", 31_000, 31_500)) }
        }
    }

    @Test
    fun `asking with a tap is as good as the name`() {
        val t = ConversationTracker()
        t.invite(1_000)
        assertEquals(true to false, t.attentive(8_000) to t.attentive(9_001))
        assertEquals(Turn.Question("Salina, Kansas"), t.onHeard("Salina, Kansas", 2_000, 3_000))
        assertEquals(Turn.Ambient, t.onHeard("Lovely day.", 6_000, 6_500), "one question")
    }

    @Test
    fun `somebody's question is not the rest of a memory`() {
        listOf("Did you feed the dog?" to false, "did you feed the dog" to false, "is 123" to true, "123" to true).forEach { (next, joined) ->
            val t = ConversationTracker()
            t.onHeard("Operator, remember that my pin", 0, 1_000)
            assertEquals(if (joined) Turn.Question("remember that my pin $next", continues = true) else Turn.Ambient, t.onHeard(next, 1_500, 2_000), next)
        }
    }

    @Test
    fun `what somebody says after a whole memory is not added to it`() {
        listOf("she said yes" to false, "and the shed code is 5" to true).forEach { (next, joined) ->
            val t = ConversationTracker()
            t.onHeard("Operator, remember that my pin is 123", 0, 1_000)
            assertEquals(joined, (t.onHeard(next, 1_500, 2_000) as? Turn.Question)?.continues == true, next)
        }
    }

    @Test
    fun `a memory heard by ear alone keeps its first word`() {
        val t = ConversationTracker()
        t.nameHeard(500)
        assertEquals(Turn.Question("remember that my pin is 123", byEar = true), t.onHeard("remember that my pin is 123", 0, 1_000, named = true))
    }

    @Test
    fun `the floor is the user's for eight seconds after the name`() = listOf(8_900L to true, 9_100L to false).forEach { (at, asked) ->
        val t = ConversationTracker()
        t.onHeard("Hey Operator.", 0, 1_000)
        assertEquals(asked, t.onHeard("the tallest mountain in Africa", at, at + 1_500) is Turn.Question, "$at")
    }

    @Test
    fun `thanks with the name after it ends the conversation`() = listOf("Thanks, Operator.", "thank you operator", "Stop, Operator!").forEach {
        val t = ConversationTracker()
        t.onOperatorFinished(0)
        assertEquals(Turn.Dismissed, t.onHeard(it, 1_000, 1_500), it)
    }

    @Test
    fun `thanks does not take back what was asked`() = listOf("Never mind." to true, "cancel that" to true, "Operator, thank you." to false, "stop" to false).forEach { (said, back) ->
        val t = ConversationTracker()
        t.onHeard("Operator, set a timer for ten minutes", 0, 1_000)
        t.onOperatorFinished(2_000)
        assertEquals(Turn.Dismissed, t.onHeard(said, 3_000, 3_500))
        assertEquals(false to back, t.tookBack to t.wantedBack, "anyone may have said: $said")
        assertEquals(Turn.Dismissed, t.onHeard("Operator, $said", 4_000, 4_500))
        assertEquals(back to false, t.tookBack to t.wantedBack, said)
    }

    @Test
    fun `a press is for what is said after it, and outlives the answer it cut short`() {
        val t = ConversationTracker()
        t.invite(10_000)
        assertEquals(Turn.Ambient, t.onHeard("So I told him the deadline is Thursday.", 8_000, 10_500), "already being said")
        assertEquals(false to true, t.attentive(9_000) to t.attentive(9_800))
        t.onOperatorFinished(10_200)
        assertEquals(Turn.Question("the deadline for the press line"), t.onHeard("the deadline for the press line", 11_000, 12_000))
        assertEquals(Turn.Ambient, t.onHeard("the deadline for the press line.", 15_000, 16_000), "once")
    }

    @Test
    fun `once the phone has answered its name the question is wanted, however the name was written`() {
        listOf("Hey.", "Hay operator", "A operator", "The operator.", "Oprah.").forEach {
            val byEar = "operator" !in it
            val t = ConversationTracker()
            t.nameHeard(1_200)
            t.onHeard(it, 0, 1_700, named = true)
            assertEquals(Turn.Question("the population of Salina", byEar = byEar), t.onHeard("the population of Salina", 3_000, 4_000), it)
        }
        val t = ConversationTracker()
        t.nameHeard(1_200)
        assertEquals(Turn.Question("what's the weather"), t.onHeard("Hay operator, what's the weather", 0, 2_500, named = true))
        assertEquals(Turn.Ambient, ConversationTracker().onHeard("The opera tonight, what's it about", 0, 2_500, named = true), "nobody was told to go ahead")
    }

    @Test
    fun `the phone's ear alone gives nobody the powers of the name`() {
        fun misheard() = ConversationTracker().apply { nameHeard(1_200); onHeard("The opera tonight.", 0, 1_700, named = true) }
        assertEquals(Turn.Question("look at that", byEar = true), misheard().onHeard("look at that", 3_000, 4_000))
        misheard().let { t ->
            assertEquals(Turn.Question("remind me", byEar = true), t.onHeard("remind me", 3_000, 4_000))
            assertEquals(Turn.Question("remind me at five to call Dana", continues = true, byEar = true), t.onHeard("at five to call Dana", 4_500, 5_500))
        }
        misheard().let { t -> assertEquals(Turn.Dismissed, t.onHeard("never mind", 3_000, 3_500)); assertEquals(false to true, t.tookBack to t.wantedBack) }
        misheard().let { t ->
            assertEquals(Turn.Attention, t.onHeard("Hey Operator.", 3_000, 3_500))
            assertEquals(Turn.Question("look at that"), t.onHeard("look at that", 5_000, 6_000), "the name was written down after all")
        }
        misheard().let { t -> t.invite(3_000); t.nameHeard(3_500); assertEquals(Turn.Question("look at that"), t.onHeard("look at that", 4_000, 5_000), "a press is no mishearing") }
    }

    @Test
    fun `the word operator in what was heard is not the name being used`() {
        fun promised(line: String) = ConversationTracker().let { t -> t.nameHeard(1_200); t to t.onHeard(line, 0, 2_500, named = true) }
        assertEquals(Turn.Question("Remember that the code is 4412.", byEar = true), promised("I told the operator. Remember that the code is 4412.").second)
        assertEquals(Turn.Question("remember that the operator code is 4412.", byEar = true), promised("Okay, remember that the operator code is 4412.").second)
        assertEquals(Turn.Question("Look at that.", byEar = true), promised("Smooth operator. Look at that.").second)
        listOf("Call the operator.", "I'm the operator.", "Smooth operator.").forEach {
            assertEquals(Turn.Question("look at that", byEar = true), promised(it).first.onHeard("look at that", 3_500, 4_000), it)
        }
    }

    @Test
    fun `a mishearing makes what was sure last no longer`() {
        ConversationTracker().let { t ->
            assertEquals(Turn.Attention, t.onHeard("Hey Operator.", 0, 1_000))
            t.nameHeard(6_000)
            assertEquals(Turn.Question("set a timer", byEar = true), t.onHeard("set a timer", 11_000, 12_000))
        }
        ConversationTracker().let { t ->
            t.invite(0); t.nameHeard(5_000); t.nameHeard(10_000)
            assertEquals(Turn.Question("remember that", byEar = true), t.onHeard("remember that", 12_000, 13_000))
        }
        // In the middle of the question itself, it changes nothing.
        ConversationTracker().let { t ->
            t.onHeard("Hey Operator.", 0, 1_000); t.nameHeard(4_000)
            assertEquals(Turn.Question("look up who wrote the opera Carmen"), t.onHeard("look up who wrote the opera Carmen", 2_500, 5_000, named = true))
        }
    }

    @Test
    fun `forget it is about what was just remembered, for whoever used the name`() {
        fun after(line: String, atMillis: Long = 2_000, kept: Boolean = true) = ConversationTracker().apply { if (kept) onKept(0); onOperatorFinished(0) }.onHeard(line, atMillis, atMillis + 500)
        assertEquals(Turn.Question("forget that"), after("Operator, forget it."))
        assertEquals(Turn.Dismissed, after("Operator, forget it.", kept = false))
        assertEquals(Turn.Dismissed, after("forget it"), "anybody")
        ConversationTracker().let { t ->
            t.onKept(0); t.onAnswering(); t.onOperatorFinished(1_000)
            assertEquals(Turn.Dismissed, t.onHeard("Operator, forget it.", 2_000, 2_500), "something else was said since")
        }
        listOf("never mind", "cancel that", "undo", "scratch that").forEach { assertEquals(Turn.Question("forget that"), after("Operator, $it"), "$it: it is asked about before anything goes") }
        assertEquals(Turn.Dismissed, after("never mind"), "anybody")
        assertEquals(Turn.Dismissed, after("Operator, forget it", atMillis = 60_000), "a minute later it is about something else")
    }

    @Test
    fun `a follow-up is for somebody else only when it is somebody it is said to`() {
        fun after(line: String, asked: Boolean = false) = ConversationTracker().apply { if (asked) expectReply(); onOperatorFinished(0) }.onHeard(line, 1_000, 2_000)
        listOf(
            "Dana, can you pass the salt?", "Sarah! What time is it?", "Hey Mike, what time is the game?",
            "So, Dana, what did you think?", "Hey Siri, what time is it?", "Hey Google, what time is it?", "mom, where are my shoes?", "Alexa, play some music", "Google, what's the weather?",
        ).forEach { assertEquals(Turn.Ambient, after(it), it) }
        listOf(
            "what do you think, Dana?", "Dana can you pass the salt?", "can you hear me Dad", // For the model to stay silent on.
            "Seriously, what about tomorrow?", "Honestly, will it rain?", "Again, what was that?", "Good, and tomorrow?", "Denver, then?", "who wrote it, Melville?",
            "what about the capital, Topeka?", "how about next month, April?", "And in denver, Colorado?", "Will it rain?", "Taylor Swift, when does she tour?", "what about Dana?", "and John?", "Mom?", "who wrote it, Stephen?", "taylor swift, when does she tour?", "Peter the Great, when did he rule?", "Adam and Eve, who were they?", "Jack, how do I change a tire with one?", "Robin, what kind of bird is it?",
            "Can you tell me about Michael?", "What do you know about Taylor?", "how do you spell Eleanor", "could you remind me to call Mom", "can you call Dad",
        ).forEach { assertEquals(Turn.Question(it, unnamed = true), after(it), it) }
        listOf("Salina, Kansas", "Denver, Colorado", "Paris, France").forEach { assertEquals(Turn.Question(it, unnamed = true, reply = true), after(it, asked = true), it) }
    }

    @Test
    fun `manners do not stop it from being taken back`() {
        listOf("cancel that please", "okay, cancel that", "please cancel", "never mind, thanks", "never mind").forEach {
            val t = ConversationTracker().apply { onOperatorFinished(0) }
            assertEquals(Turn.Dismissed, t.onHeard("Operator, $it", 1_000, 2_000), it)
            assertTrue(t.tookBack, it)
        }
        val t = ConversationTracker().apply { onOperatorFinished(0) }
        assertEquals(Turn.Dismissed, t.onHeard("Operator, thank you", 1_000, 2_000))
        assertTrue(!t.tookBack)
    }

    @Test
    fun `a reminder being said, and the room, do not change whose turn it is`() {
        val t = ConversationTracker().apply { onKept(0); onOperatorFinished(0); onAnnounced() }
        assertEquals(Turn.Dismissed, t.onHeard("Operator, forget it.", 1_000, 2_000), "about the reminder, not the memory")
        val asked = ConversationTracker().apply { expectReply(); onOperatorFinished(0) }
        assertEquals(Turn.Question("make it snappy", unnamed = true, reply = true), asked.onHeard("make it snappy", 1_000, 2_000))
        asked.wasNotForUs()
        assertEquals(Turn.Question("the second one", unnamed = true, reply = true), asked.onHeard("the second one", 3_000, 4_000))
    }
}
