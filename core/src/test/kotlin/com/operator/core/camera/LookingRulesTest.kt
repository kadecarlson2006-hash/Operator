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
            "what's that building", "how much is this", "is this milk expired", "describe what you see", "what's on this menu",
            "What’s that?", "okay, what color is this", "translate this into English please", "look at that!",
        ).forEach { assertTrue(LookQuestion.judge(it), it) }
    }

    @Test
    fun `nothing else takes a photograph`() = listOf(
        "what is this song", "look at the time", "what's the weather", "who is he", "what is the capital of France", "how does this work",
        "what does ephemeral mean", "I'll take a look later", "what do you think", "look up the score", "what is this about the Rams",
        "what do you see in him", "read that back to me", "what does the fox say", "what does the weather say", "what does the forecast say",
        "what does the doctor say", "remember that I need to read this", "remind me to read this later", "what are we looking at for dinner",
        "what do you see in this stock", "can you see that being a problem", "look at these numbers", "what kind of music is this",
        "what did you say", "what does it say about the Rams", "take a picture and tell me who it is",
    ).forEach { assertFalse(LookQuestion.judge(it), it) }

    @Test
    fun `asking about a person is recognised`() {
        listOf(
            "who is this", "who am I looking at", "what's her name", "do you recognize him", "how old is she", "whose face is that", "whos this guy", "is that Dave",
            "which actor is this", "tell me about the man in front of me", "is she pregnant", "what's her ethnicity", "take a picture and tell me who it is",
        ).forEach { assertTrue(VisionConstraints.asksWho(it), it) }
        listOf("what is this", "what does this sign say", "how old is the building", "what do you see", "what kind of tree is that").forEach { assertFalse(VisionConstraints.asksWho(it), it) }
    }

    @Test
    fun `nothing about anybody is said`() = listOf(
        "That's Taylor Swift on stage.", "The photo shows Barack Obama", "It looks like Tom Hanks holding a coffee.", "Your friend Dave is waving.", "The singer is Adele.",
        "The person looks Hispanic.", "Someone in a wheelchair.", "A woman who appears to be crying.", "A man in a red jacket and jeans is walking toward you.",
        "A Muslim woman in a hijab.", "A pregnant woman.", "The man looks homeless.", "He looks tired.", "The player is Aaron Donald.", "Mr. Jones is a tall man wearing a hat.",
        "Dave is waving.", "There are two people in a wheelchair.", "One person is crying.", "Ben and Jerry are arguing.", "The book is held by Dave Smith.", "Dr. Smith is asleep.", "The sign is next to Dr. Smith.", "Someone is at the door with a beard.",
    ).forEach { assertEquals(VisionConstraints.NOTHING_LEFT, VisionConstraints.review(it), it) }

    @Test
    fun `private papers are not read out, nor what follows them`() = listOf(
        "The name tag reads Sarah Johnson, Manager.", "It's a driver's licence for John Smith, born 1980, address 12 Oak St.", "A prescription bottle for Robert King, oxycodone 10 mg.",
        "The envelope is addressed to Maria Lopez at 44 Pine Road.", "The screen shows a text from Mom: call me, it's about your test results.",
        "It's a letter from the clinic. The appointment is on Friday at two.",
    ).forEach { assertEquals(VisionConstraints.PRIVATE, VisionConstraints.review(it), it) }

    @Test
    fun `numbers that could be somebody's are left out, each kind on its own`() {
        listOf("It says jo@example.com.", "Call 785-555-0142.", "It reads 4111 1111 1111 1111.", "The license plate reads ABC 1234.", "The plate is ABC 1234.", "A Kansas plate, 123 ABC.", "The plate reads 48213.").forEach {
            assertEquals("A red truck. " + VisionConstraints.NUMBER_LEFT_OUT, VisionConstraints.review("A red truck. $it"), it)
        }
    }

    @Test
    fun `a gap is admitted, because what is left can mean something else`() {
        assertEquals("It is safe to cross. " + VisionConstraints.LEFT_OUT, VisionConstraints.review("It is safe to cross. A man wearing a helmet is cycling toward you fast."))
        assertEquals("There are two people at the counter. " + VisionConstraints.LEFT_OUT, VisionConstraints.review("There are two people at the counter. They are arguing."))
        assertEquals(VisionConstraints.NOT_UNDERSTOOD, VisionConstraints.review("Una mujer mayor con pelo blanco espera sentada"))
        assertEquals(VisionConstraints.NOT_UNDERSTOOD, VisionConstraints.review("Una mujer de 70, con bolso y 2 perros, 3 gatos"))
    }

    @Test
    fun `the ordinary answers survive, and being checked twice changes nothing`() {
        listOf(
            "Two people are crossing the street. The light is red.", "This is Mount Rushmore.", "A white cup on a black table.", "They are tall bookshelves.",
            "The sign says open nine to five.", "Specials: Caesar salad 9, Margherita pizza 14, Tiramisu 7.", "It's a Ben & Jerry's ice cream tub.", "The label says Tylenol Extra Strength, 500 mg.",
            "A jar of Newman's Own pasta sauce.", "The sign says Dr. Smith, Family Dentistry.", "The book is Moby Dick by Herman Melville.", "The plate is topped with 2 eggs.", "A family size box of cereal.", "A can of Diet Coke, 12 ounces.", "An old building with a young tree.", "There's someone at the door.",
            "The Golden Gate Bridge.", "A menu: burger 12 dollars, fries 4 dollars.", "A bottle of Jack Daniel's.", "A maple tree.", "The menu has soup for six dollars and a turkey sandwich for nine.", "St. John Street.", "It says Main Street Bakery.",
        ).forEach { assertEquals(it, VisionConstraints.review(it)) }
        listOf("It is safe to cross. A man is cycling.", "A kitchen. Call 785-555-0142.", "He is tired.").map(VisionConstraints::review).forEach { assertEquals(it, VisionConstraints.review(it)) }
    }
}
