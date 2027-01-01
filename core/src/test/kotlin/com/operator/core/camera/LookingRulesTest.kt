package com.operator.core.camera

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LookingRulesTest {

    @Test
    fun `the camera is for questions about what is in view`() {
        listOf(
            "what am I looking at", "What is this?", "what's in front of me", "can you read this to me", "what does this sign say",
            "take a look", "look at this", "what kind of tree is that", "what do you see", "who am I looking at", "translate this menu",
        ).forEach { assertTrue(LookQuestion.judge(it), it) }
        listOf(
            "what is this song", "look at the time", "what's the weather", "who is he", "what is the capital of France", "how does this work",
            "what does ephemeral mean", "I'll take a look later", "what do you think", "look up the score", "what is this about the Rams",
        ).forEach { assertFalse(LookQuestion.judge(it), it) }
    }

    @Test
    fun `asking who somebody is is recognised`() {
        listOf("who is this", "who am I looking at", "what's her name", "do you recognize him", "how old is she", "whose face is that").forEach { assertTrue(VisionConstraints.asksWho(it), it) }
        listOf("what is this", "what does this sign say", "how old is the building", "what do you see").forEach { assertFalse(VisionConstraints.asksWho(it), it) }
    }

    @Test
    fun `a reply loses what it should not have said, and keeps the rest`() {
        mapOf(
            "A coffee shop. A young woman is at the counter." to "A coffee shop.",
            "A kitchen. A man wearing a blue shirt is cooking." to "A kitchen.",
            "The player is Aaron Donald." to "There's someone there, and I don't describe people.",
            "A business card. It says jo@example.com and 785-555-0142." to "A business card.",
            "A red truck. The license plate reads ABC 1234." to "A red truck.",
            "He looks tired." to "There's someone there, and I don't describe people.",
        ).forEach { (said, kept) -> assertEquals(kept, VisionConstraints.review(said)) }
        listOf(
            "Two people are crossing the street. The light is red.", "This is Mount Rushmore.", "A white cup on a black table.",
            "The sign says open nine to five.", "A can of Diet Coke, 12 ounces.", "An old building with a young tree.",
        ).forEach { assertEquals(it, VisionConstraints.review(it)) }
    }
}
