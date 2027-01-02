package com.operator.core.config

import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OperatorConfigTest {

    @Test
    fun `defaults are sensible and secret-free`() {
        val c = OperatorConfig()
        assertEquals(OperatorMode.STANDBY, c.defaultMode)
        assertEquals(WitLevel.NORMAL, c.defaultWit)
        assertNull(c.fastModelId)
        assertNull(c.elevenLabsVoiceId)
    }

    @Test
    fun `fromMap parses known keys case-insensitively and ignores unknown ones`() {
        val c = OperatorConfig.fromMap(
            mapOf(
                OperatorConfig.Keys.DEFAULT_MODE to "work",
                OperatorConfig.Keys.DEFAULT_WIT to "SHARP",
                OperatorConfig.Keys.FAST_MODEL_ID to "  some/model  ",
                OperatorConfig.Keys.ROLLING_CONTEXT_SECONDS to "120",
                OperatorConfig.Keys.RECORD_TEST_DURATION_MILLIS to "5000",
                "SOMETHING_ELSE" to "x",
            ),
        )
        assertEquals(OperatorMode.WORK, c.defaultMode)
        assertEquals(WitLevel.SHARP, c.defaultWit)
        assertEquals("some/model", c.fastModelId)
        assertEquals(120, c.rollingContextSeconds)
        assertEquals(5_000, c.recordTestDurationMillis)
    }

    @Test
    fun `malformed or empty values fall back to defaults`() {
        val c = OperatorConfig.fromMap(
            mapOf(
                OperatorConfig.Keys.DEFAULT_MODE to "banana",
                OperatorConfig.Keys.ROLLING_CONTEXT_SECONDS to "lots",
                OperatorConfig.Keys.FAST_MODEL_ID to "",
            ),
        )
        assertEquals(OperatorMode.STANDBY, c.defaultMode)
        assertEquals(60, c.rollingContextSeconds)
        assertNull(c.fastModelId)
    }

    @Test
    fun `record test duration is bounded`() {
        assertFailsWith<IllegalArgumentException> { OperatorConfig(recordTestDurationMillis = 100) }
        assertFailsWith<IllegalArgumentException> { OperatorConfig(recordTestDurationMillis = 60_000) }
    }

    @Test
    fun `web search is on unless it is switched off`() {
        // Pinned because it is a default that spends money and changes answers, and because
        // nothing caught the reversal when it was made. Off, Operator answers from training data
        // and sounds exactly as sure as when it has looked.
        assertTrue(OperatorConfig().webSearchEnabled)
        assertFalse(OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.WEB_SEARCH_ENABLED to "false")).webSearchEnabled)
        assertTrue(OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.WEB_SEARCH_ENABLED to "true")).webSearchEnabled)
    }

    @Test
    fun `decision reasoning is low unless told otherwise`() {
        fun effort(v: String?) = OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.DECISION_REASONING_EFFORT to v)).decisionReasoningEffort
        assertEquals("low", OperatorConfig().decisionReasoningEffort)
        assertEquals("low", effort(null))
        assertEquals("minimal", effort("Minimal"))
        assertNull(effort("default"), "default leaves it to the model")
        assertEquals("low", effort("turbo"), "an unknown value falls back rather than being sent")
    }

    @Test
    fun `searched answers think minimally unless told otherwise`() {
        fun effort(v: String?) = OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.SEARCH_REASONING_EFFORT to v)).searchReasoningEffort
        assertEquals("minimal", OperatorConfig().searchReasoningEffort)
        assertEquals("low", effort("low"))
        assertNull(effort("default"))
        assertEquals("minimal", effort("fast please"))
    }

    @Test
    fun `the rewrite gets long enough to finish`() {
        // Live it took 1-3s; a 2s cap cut off 7 of 8.
        fun timeout(v: String?) = OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.SEARCH_REWRITE_TIMEOUT_MS to v)).searchRewriteTimeoutMillis
        assertEquals(3_500L, OperatorConfig().searchRewriteTimeoutMillis)
        assertEquals(5_000L, timeout("5000"))
        assertEquals(500L, timeout("10"), "clamped: zero would never let it run")
        assertEquals(3_500L, timeout("soon"))
    }

    @Test
    fun `decision fallbacks are a comma list and empty by default`() {
        fun fallbacks(v: String?) = OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.DECISION_FALLBACK_MODEL_IDS to v)).decisionFallbackModelIds
        assertEquals(emptyList(), OperatorConfig().decisionFallbackModelIds)
        assertEquals(listOf("google/gemini-3.5-flash-lite"), fallbacks("google/gemini-3.5-flash-lite"))
        assertEquals(listOf("a/one", "b/two"), fallbacks(" a/one , ,b/two "))
        assertEquals(emptyList(), fallbacks(""))
    }

    @Test
    fun `a privacy switch is never silently ignored`() {
        fun zdr(v: String) = OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.ZERO_DATA_RETENTION to v)).zeroDataRetention
        listOf("true", "1", "yes", "ON").forEach { assertTrue(zdr(it), it) }
        assertFalse(zdr("no"))
        assertFailsWith<IllegalArgumentException> { zdr("enabled please") }
    }

    @Test
    fun `the price of speech is the owner's figure, or the guess and said to be one`() {
        fun price(v: String?) = OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.SPEECH_USD_PER_1000_CHARACTERS to v))
        assertEquals(0.10, OperatorConfig().speechUsdPerThousandCharacters)
        assertEquals(true, OperatorConfig().speechPriceIsGuess)
        assertEquals(0.05, price("0.05").speechUsdPerThousandCharacters)
        assertEquals(false, price("0.05").speechPriceIsGuess)
        assertEquals(0.3, price("$0,30").speechUsdPerThousandCharacters)
        listOf("", "cheap", "0", "-1", "NaN", "50").forEach {
            assertEquals(0.10, price(it).speechUsdPerThousandCharacters, it)
            assertEquals(true, price(it).speechPriceIsGuess, it)
        }
    }

    @Test
    fun `a spending limit is only ever removed on purpose`() {
        fun limit(v: String?) = OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.DAILY_SPEND_LIMIT_USD to v)).dailySpendLimitUsd
        assertEquals(2.0, OperatorConfig().dailySpendLimitUsd)
        assertEquals(5.5, limit("$5.50"))
        listOf("five", "0", "-1", "NaN", "", "1e-9").forEach { assertEquals(2.0, limit(it), it) }
        listOf("off", "None", "unlimited", "false").forEach { assertNull(limit(it), it) }
        assertEquals(2.5, limit("2,50"))
        fun ignored(v: String?) = OperatorConfig.fromMap(mapOf(OperatorConfig.Keys.DAILY_SPEND_LIMIT_USD to v)).dailySpendLimitIgnored
        listOf("five", "0", "1,000").forEach { assertTrue(ignored(it), it) }
        listOf(null, "3", "off").forEach { assertFalse(ignored(it), it) }
    }

    @Test
    fun `a nonsense number is corrected, not a crash as the app opens`() {
        val c = OperatorConfig.fromMap(mapOf("MIN_COMMENT_INTERVAL_SECONDS" to "-1", "MAX_COMMENTS_PER_5_MINUTES" to "-1", "OPERATOR_RECORD_TEST_DURATION_MILLIS" to "5"))
        assertEquals(0, c.minCommentIntervalSeconds)
        assertEquals(1_000L, c.recordTestDurationMillis)
    }
}
