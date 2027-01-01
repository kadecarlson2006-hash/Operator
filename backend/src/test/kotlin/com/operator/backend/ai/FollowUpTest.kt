package com.operator.backend.ai

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FollowUpTest {
    @Test
    fun `questions that need what came before`() {
        listOf("what about tomorrow", "And Kansas City?", "did they win", "when does it start", "why", "tell me more").forEach {
            assertTrue(FollowUp.leansOnContext(it), it)
        }
    }

    @Test
    fun `questions that stand alone`() {
        listOf("what's the weather in Salina today", "who won the Rams game", "what time is dinner").forEach {
            assertFalse(FollowUp.leansOnContext(it), it)
        }
    }
}
