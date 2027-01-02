package com.operator.core.config

import com.operator.core.model.OperatorMode
import com.operator.core.model.WitLevel

/**
 * Centralized, immutable runtime configuration.
 *
 * Values originate from `local.properties` / environment (via the app's BuildConfig) or a
 * backend-provided config in later milestones. Secrets are deliberately NOT part of this
 * class: provider API keys belong to the backend (see docs/DECISIONS.md ADR-005).
 *
 * Model IDs, voice IDs, and provider names are nullable strings on purpose: nothing is
 * hard-coded, and "not configured" is a first-class state that the UI can display.
 */
data class OperatorConfig(
    val defaultMode: OperatorMode = OperatorMode.STANDBY,
    val defaultWit: WitLevel = WitLevel.NORMAL,

    /** Base URL of the Operator backend (Milestone 4+). */
    val backendUrl: String? = null,

    // Model routing (Milestone 6+). Never hard-code model names.
    val fastModelId: String? = null,
    val deepModelId: String? = null,
    val decisionModelId: String? = null,
    /**
     * Tried in order when the decision model cannot answer, sent as OpenRouter's `models`. Empty by
     * default: a fallback decides whether Operator speaks, so it has to be chosen and tested, not
     * assumed - the fast model leaked its reasoning into the reply and took 24-35 s when tried.
     */
    val decisionFallbackModelIds: List<String> = emptyList(),
    /**
     * How hard the decision model may think: "minimal", "low", "medium", "high", or "default"
     * to leave it to the model. Low by default. The first live run of the weather question
     * came back empty: a reasoning model spent its whole output budget thinking and never
     * answered. Low also keeps a spoken answer fast, which is the point of this path.
     */
    val decisionReasoningEffort: String? = "low",
    /**
     * Reasoning effort for an answer backed by live search. Minimal by default: the results carry
     * the facts and the answer mostly reads them back, so thinking is the largest part of the wait
     * that can be cut. Set "low" to trade speed back for care. Same values as above.
     */
    val searchReasoningEffort: String? = "minimal",
    val visionModelId: String? = null,
    /** Embedding model for semantic memory retrieval (Milestone 7). */
    val embeddingModelId: String? = null,
    /**
     * Whether answers may search the web for current information (ADR-052).
     *
     * On by default, which is a reversal. It was off because search is billed per call and adds
     * latency - but that reasoning assumed search ran on everything, and the gate that decides
     * per question now holds: greetings, arithmetic and settled facts do not search, and
     * "I don't know" no longer does either.
     *
     * What the old default actually bought was the failure it was meant to avoid being invisible.
     * Asked who wears 95 for the Rams, Operator answered from 2024 training data - fluently,
     * confidently, wrongly - and nothing in the answer said it had not looked. A stale answer
     * delivered with confidence is worth less than a fraction of a cent saved.
     *
     * Set OPERATOR_WEB_SEARCH=false to go back to answering from recollection only.
     */
    val webSearchEnabled: Boolean = true,
    /**
     * Rewrite what was said into a search query before searching. On by default: people talk in
     * shorthand, and live, "the rams ... traveling to AUS" searched for Austin and found nothing.
     * Costs one short extra call per searched question.
     */
    val searchQueryRewrite: Boolean = true,
    /**
     * How long the rewrite may take before the words as spoken are searched instead. Measured live
     * it took 1-3s; a 2s cap cut off 7 of 8 Rams rewrites, wasting the two seconds and then
     * searching "AUS" as spoken - which is how "Austin" came back. Clamped to 0.5-10s.
     */
    val searchRewriteTimeoutMillis: Long = 3_500,
    /** The most a spoken answer may take to decide, everything included. Past it Operator says it could not. */
    val answerDeadlineMillis: Long = 15_000,
    /** How many results to pull in. More context, more cost. */
    val webSearchMaxResults: Int = 3,
    /** Dollars a day, after which nothing paid is sent until midnight (ADR-060). Null for no limit. */
    val dailySpendLimitUsd: Double? = 2.0,
    /** What was written could not be understood, and the usual limit applies. Worth saying at startup. */
    val dailySpendLimitIgnored: Boolean = false,
    /**
     * What a thousand characters of speech are counted at, in dollars. The voice service does not
     * say its price with each answer, so this is the owner's own figure, or a guess until they give one.
     */
    val speechUsdPerThousandCharacters: Double = DEFAULT_SPEECH_USD_PER_THOUSAND,
    /** Nobody has set it: the figure above is the guess. */
    val speechPriceIsGuess: Boolean = true,
    /** Ask the US National Weather Service directly instead of searching (ADR-058). */
    val officialWeather: Boolean = true,
    /** The place meant when none is named, such as "Salina, Kansas". */
    val homeLocation: String? = null,
    /**
     * Route only to endpoints that do not retain prompts (ADR-053). Off by default because it
     * restricts which providers can serve a model and may make one unavailable - but for a device
     * that transcribes rooms containing other people, it is the setting to want.
     */
    val zeroDataRetention: Boolean = false,
    /** "latency", "throughput" or "price". Null lets OpenRouter choose. */
    val providerSort: String? = null,
    /**
     * Overrides the OpenRouter endpoint. Empty uses the real one. Mirrors
     * `OPERATOR_TRANSCRIPTION_BASE_URL`, and exists for the same reasons: pointing at a
     * self-hosted proxy, and exercising the whole request path against a local server without a
     * live key or a live bill.
     */
    val openRouterBaseUrl: String? = null,

    // Hearing (Milestone 8). The base URL is configurable because the OpenAI-compatible
    // transcription shape is implemented by several vendors and by self-hosted Whisper servers.
    val transcriptionProvider: String? = null,
    val transcriptionModelId: String? = null,
    val transcriptionBaseUrl: String? = null,
    /** Optional language hint; null lets the model detect it. */
    val transcriptionLanguage: String? = null,

    // Voice (Milestone 9).
    val ttsProvider: String? = null,
    val elevenLabsVoiceId: String? = null,
    val elevenLabsModelId: String? = null,

    // Conversation / anti-annoyance (Milestone 11+).
    val rollingContextSeconds: Int = 60,
    val minCommentIntervalSeconds: Int = 45,
    val maxCommentsPer5Minutes: Int = 3,
    /**
     * How often Operator may *ask* whether to speak (Milestone 13). Distinct from the comment
     * limits above, which bound nothing while Operator stays silent — and staying silent is the
     * common case.
     */
    val minDecisionIntervalSeconds: Int = 20,
    val maxDecisionsPer5Minutes: Int = 12,

    // Milestone 1 audio test.
    val recordTestDurationMillis: Long = 4_000,
) {
    init {
        require(rollingContextSeconds > 0) { "rollingContextSeconds must be > 0" }
        require(minCommentIntervalSeconds >= 0) { "minCommentIntervalSeconds must be >= 0" }
        require(maxCommentsPer5Minutes >= 0) { "maxCommentsPer5Minutes must be >= 0" }
        require(minDecisionIntervalSeconds >= 0) { "minDecisionIntervalSeconds must be >= 0" }
        require(maxDecisionsPer5Minutes >= 0) { "maxDecisionsPer5Minutes must be >= 0" }
        require(recordTestDurationMillis in 1_000..30_000) { "recordTestDurationMillis must be 1s..30s" }
    }

    companion object {
        /**
         * Reads an on/off setting. Anything unrecognised is an error rather than "off": a privacy
         * setting written as `=1` or `=yes` was silently ignored while its owner believed it was on.
         */
        fun flag(key: String, value: String?): Boolean? = when (value?.trim()?.lowercase()) {
            null, "" -> null
            "true", "1", "yes", "on" -> true
            "false", "0", "no", "off" -> false
            else -> throw IllegalArgumentException("$key must be true or false")
        }

        /** The values OpenRouter accepts for reasoning effort. */
        val REASONING_EFFORTS = setOf("none", "minimal", "low", "medium", "high", "xhigh")

        /**
         * Builds a config from a flat key/value map (e.g. BuildConfig fields, a .env file, or
         * system properties). Unknown keys are ignored; malformed numbers fall back to defaults.
         * Keys use the OPERATOR_* naming from the project spec.
         */
/** Less than this answers nothing at all, so it is taken for a slip. */
private const val LEAST_LIMIT_USD = 0.05

        /** A guess, about double the prices seen for the fast voice model. See `.env.example`. */
        const val DEFAULT_SPEECH_USD_PER_THOUSAND = 0.10

        /** More than this a thousand characters is a slip of the hand, not a price. */
        const val MOST_SPEECH_USD_PER_THOUSAND = 5.0
private val NO_LIMIT = setOf("off", "none", "no", "false", "unlimited")
        private val DECIMAL_COMMA = Regex(""",(\d{1,2})$""")

        fun fromMap(values: Map<String, String?>): OperatorConfig {
            val defaults = OperatorConfig()
            fun str(key: String): String? = values[key]?.trim()?.takeIf { it.isNotEmpty() }
            fun int(key: String, default: Int): Int = str(key)?.toIntOrNull() ?: default
            fun long(key: String, default: Long): Long = str(key)?.toLongOrNull() ?: default
            val spendLimit = str(Keys.DAILY_SPEND_LIMIT_USD)?.lowercase()?.removePrefix("$")
            // "2,50" is two and a half to much of the world. A typo keeps a limit: only saying so turns it off.
            val spendLimitUsd = spendLimit?.replace(DECIMAL_COMMA, ".$1")?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= LEAST_LIMIT_USD }
            val speechPrice = str(Keys.SPEECH_USD_PER_1000_CHARACTERS)?.removePrefix("$")?.replace(DECIMAL_COMMA, ".$1")?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it > 0 && it <= MOST_SPEECH_USD_PER_THOUSAND }
            return OperatorConfig(
                defaultMode = str(Keys.DEFAULT_MODE)?.let { v -> OperatorMode.entries.firstOrNull { it.name.equals(v, ignoreCase = true) } } ?: defaults.defaultMode,
                defaultWit = str(Keys.DEFAULT_WIT)?.let { v -> WitLevel.entries.firstOrNull { it.name.equals(v, ignoreCase = true) } } ?: defaults.defaultWit,
                backendUrl = str(Keys.BACKEND_URL),
                fastModelId = str(Keys.FAST_MODEL_ID),
                deepModelId = str(Keys.DEEP_MODEL_ID),
                decisionModelId = str(Keys.DECISION_MODEL_ID),
                decisionFallbackModelIds = str(Keys.DECISION_FALLBACK_MODEL_IDS)
                    ?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                    ?: defaults.decisionFallbackModelIds,
                decisionReasoningEffort = when (val effort = str(Keys.DECISION_REASONING_EFFORT)?.lowercase()) {
                    null -> defaults.decisionReasoningEffort
                    "default" -> null
                    in REASONING_EFFORTS -> effort
                    else -> defaults.decisionReasoningEffort
                },
                searchReasoningEffort = when (val effort = str(Keys.SEARCH_REASONING_EFFORT)?.lowercase()) {
                    null -> defaults.searchReasoningEffort
                    "default" -> null
                    in REASONING_EFFORTS -> effort
                    else -> defaults.searchReasoningEffort
                },
                visionModelId = str(Keys.VISION_MODEL_ID),
                embeddingModelId = str(Keys.EMBEDDING_MODEL_ID),
                webSearchEnabled = flag(Keys.WEB_SEARCH_ENABLED, str(Keys.WEB_SEARCH_ENABLED)) ?: defaults.webSearchEnabled,
                searchQueryRewrite = flag(Keys.SEARCH_QUERY_REWRITE, str(Keys.SEARCH_QUERY_REWRITE)) ?: defaults.searchQueryRewrite,
                searchRewriteTimeoutMillis = str(Keys.SEARCH_REWRITE_TIMEOUT_MS)?.toLongOrNull()?.coerceIn(500, 10_000)
                    ?: defaults.searchRewriteTimeoutMillis,
                answerDeadlineMillis = str(Keys.ANSWER_DEADLINE_SECONDS)?.toLongOrNull()?.coerceIn(5, 15)?.times(1_000)
                    ?: defaults.answerDeadlineMillis,
                webSearchMaxResults = str(Keys.WEB_SEARCH_MAX_RESULTS)?.toIntOrNull()?.coerceIn(1, 10)
                    ?: defaults.webSearchMaxResults,
                dailySpendLimitUsd = if (spendLimit in NO_LIMIT) null else spendLimitUsd ?: defaults.dailySpendLimitUsd,
                dailySpendLimitIgnored = spendLimit != null && spendLimit !in NO_LIMIT && spendLimitUsd == null,
                speechUsdPerThousandCharacters = speechPrice ?: defaults.speechUsdPerThousandCharacters,
                speechPriceIsGuess = speechPrice == null,
                officialWeather = flag(Keys.OFFICIAL_WEATHER, str(Keys.OFFICIAL_WEATHER)) ?: defaults.officialWeather,
                homeLocation = str(Keys.HOME_LOCATION),
                zeroDataRetention = flag(Keys.ZERO_DATA_RETENTION, str(Keys.ZERO_DATA_RETENTION)) ?: defaults.zeroDataRetention,
                providerSort = str(Keys.PROVIDER_SORT)?.lowercase()
                    ?.takeIf { it in setOf("latency", "throughput", "price") },
                openRouterBaseUrl = str(Keys.OPENROUTER_BASE_URL),
                transcriptionProvider = str(Keys.TRANSCRIPTION_PROVIDER),
                transcriptionModelId = str(Keys.TRANSCRIPTION_MODEL_ID),
                transcriptionBaseUrl = str(Keys.TRANSCRIPTION_BASE_URL),
                transcriptionLanguage = str(Keys.TRANSCRIPTION_LANGUAGE),
                ttsProvider = str(Keys.TTS_PROVIDER),
                elevenLabsVoiceId = str(Keys.ELEVENLABS_VOICE_ID),
                elevenLabsModelId = str(Keys.ELEVENLABS_MODEL_ID),
                rollingContextSeconds = int(Keys.ROLLING_CONTEXT_SECONDS, defaults.rollingContextSeconds).coerceAtLeast(10),
                minCommentIntervalSeconds = int(Keys.MIN_COMMENT_INTERVAL_SECONDS, defaults.minCommentIntervalSeconds).coerceAtLeast(0),
                maxCommentsPer5Minutes = int(Keys.MAX_COMMENTS_PER_5_MINUTES, defaults.maxCommentsPer5Minutes).coerceAtLeast(0),
                minDecisionIntervalSeconds = int(Keys.MIN_DECISION_INTERVAL_SECONDS, defaults.minDecisionIntervalSeconds).coerceAtLeast(0),
                maxDecisionsPer5Minutes = int(Keys.MAX_DECISIONS_PER_5_MINUTES, defaults.maxDecisionsPer5Minutes).coerceAtLeast(0),
                recordTestDurationMillis = long(Keys.RECORD_TEST_DURATION_MILLIS, defaults.recordTestDurationMillis).coerceIn(1_000, 30_000),
            )
        }
    }

    /** Canonical configuration key names. Shared by local.properties, .env, and BuildConfig. */
    object Keys {
        const val DEFAULT_MODE = "OPERATOR_DEFAULT_MODE"
        const val DEFAULT_WIT = "OPERATOR_DEFAULT_WIT"
        const val BACKEND_URL = "OPERATOR_BACKEND_URL"
        const val FAST_MODEL_ID = "OPERATOR_FAST_MODEL_ID"
        const val DEEP_MODEL_ID = "OPERATOR_DEEP_MODEL_ID"
        const val DECISION_MODEL_ID = "OPERATOR_DECISION_MODEL_ID"
        const val DECISION_FALLBACK_MODEL_IDS = "OPERATOR_DECISION_FALLBACK_MODEL_IDS"
        const val DECISION_REASONING_EFFORT = "OPERATOR_DECISION_REASONING_EFFORT"
        const val SEARCH_REASONING_EFFORT = "OPERATOR_SEARCH_REASONING_EFFORT"
        const val VISION_MODEL_ID = "OPERATOR_VISION_MODEL_ID"
        const val EMBEDDING_MODEL_ID = "OPERATOR_EMBEDDING_MODEL_ID"
        const val WEB_SEARCH_ENABLED = "OPERATOR_WEB_SEARCH"
        const val SEARCH_QUERY_REWRITE = "OPERATOR_SEARCH_QUERY_REWRITE"
        const val SEARCH_REWRITE_TIMEOUT_MS = "OPERATOR_SEARCH_REWRITE_TIMEOUT_MS"
        const val ANSWER_DEADLINE_SECONDS = "OPERATOR_ANSWER_DEADLINE_SECONDS"
        const val WEB_SEARCH_MAX_RESULTS = "OPERATOR_WEB_SEARCH_MAX_RESULTS"
        const val DAILY_SPEND_LIMIT_USD = "OPERATOR_DAILY_SPEND_LIMIT_USD"
        const val SPEECH_USD_PER_1000_CHARACTERS = "OPERATOR_SPEECH_USD_PER_1000_CHARACTERS"
        const val OFFICIAL_WEATHER = "OPERATOR_OFFICIAL_WEATHER"
        const val HOME_LOCATION = "OPERATOR_HOME_LOCATION"
        const val ZERO_DATA_RETENTION = "OPERATOR_ZERO_DATA_RETENTION"
        const val PROVIDER_SORT = "OPERATOR_PROVIDER_SORT"
        const val OPENROUTER_BASE_URL = "OPENROUTER_BASE_URL"
        const val TRANSCRIPTION_PROVIDER = "OPERATOR_TRANSCRIPTION_PROVIDER"
        const val TRANSCRIPTION_MODEL_ID = "OPERATOR_TRANSCRIPTION_MODEL_ID"
        const val TRANSCRIPTION_BASE_URL = "OPERATOR_TRANSCRIPTION_BASE_URL"
        const val TRANSCRIPTION_LANGUAGE = "OPERATOR_TRANSCRIPTION_LANGUAGE"
        const val TTS_PROVIDER = "OPERATOR_TTS_PROVIDER"
        const val ELEVENLABS_VOICE_ID = "OPERATOR_ELEVENLABS_VOICE_ID"
        const val ELEVENLABS_MODEL_ID = "OPERATOR_ELEVENLABS_MODEL_ID"
        const val ROLLING_CONTEXT_SECONDS = "ROLLING_CONTEXT_SECONDS"
        const val MIN_COMMENT_INTERVAL_SECONDS = "MIN_COMMENT_INTERVAL_SECONDS"
        const val MAX_COMMENTS_PER_5_MINUTES = "MAX_COMMENTS_PER_5_MINUTES"
        const val MIN_DECISION_INTERVAL_SECONDS = "MIN_DECISION_INTERVAL_SECONDS"
        const val MAX_DECISIONS_PER_5_MINUTES = "MAX_DECISIONS_PER_5_MINUTES"
        const val RECORD_TEST_DURATION_MILLIS = "OPERATOR_RECORD_TEST_DURATION_MILLIS"
    }
}
