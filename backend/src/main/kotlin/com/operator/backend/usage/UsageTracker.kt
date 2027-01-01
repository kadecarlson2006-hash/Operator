package com.operator.backend.usage

import kotlinx.serialization.Serializable
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** One provider call. Cost is only present when the provider reports it. */
@Serializable
data class UsageRecord(
    val at: String,
    val kind: String,
    val provider: String,
    val model: String,
    val tier: String? = null,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val characters: Int = 0,
    val latencyMillis: Long = 0,
    val costUsd: Double? = null,
    val sessionId: String? = null,
    val failed: Boolean = false,
)

@Serializable
data class UsageTotals(
    val calls: Int = 0,
    val failures: Int = 0,
    val inputTokens: Long = 0,
    val outputTokens: Long = 0,
    val characters: Long = 0,
    val costUsd: Double? = null,
    val averageLatencyMillis: Long = 0,
)

@Serializable
data class UsageReport(
    val today: UsageTotals,
    val month: UsageTotals,
    val allTime: UsageTotals,
    val byModel: Map<String, UsageTotals>,
    val recent: List<UsageRecord>,
    val note: String,
    /** What it all cost, including the calls a question makes along the way. */
    val spend: SpendReport? = null,
)

/**
 * In-process usage accounting (brief: track transcription, tokens, TTS characters, provider,
 * model, timestamp, session; support daily/monthly/session totals). Milestone 6 records model
 * calls; transcription and TTS use the same [record] with a different `kind`.
 *
 * Deliberately in-memory and bounded for now: it is diagnostics, not billing, and it must not
 * become a second database write on the latency path. Persisting it is a later step, which is
 * why nothing is stored (ADR-024). Money is the exception: see [SpendMeter].
 */
class UsageTracker(
    private val capacity: Int = 500,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    private val lock = ReentrantLock()
    private val records = ArrayDeque<UsageRecord>()
    private var allTime = UsageTotals()
    /** Kept running: the last 500 calls can be under three hours of a talkative day. */
    private var day = LocalDate.now(clock)
    private var today = UsageTotals()
    private var month = UsageTotals()
    private var costSeen = false

    fun record(
        kind: String,
        provider: String,
        model: String,
        tier: String? = null,
        inputTokens: Int = 0,
        outputTokens: Int = 0,
        characters: Int = 0,
        latencyMillis: Long = 0,
        costUsd: Double? = null,
        sessionId: String? = null,
        failed: Boolean = false,
    ): UsageRecord {
        val record = UsageRecord(
            at = Instant.now(clock).toString(), kind = kind, provider = provider, model = model, tier = tier,
            inputTokens = inputTokens, outputTokens = outputTokens, latencyMillis = latencyMillis,
            characters = characters, costUsd = costUsd, sessionId = sessionId, failed = failed,
        )
        lock.withLock {
            records.addLast(record)
            while (records.size > capacity) records.removeFirst()
            if (costUsd != null) costSeen = true
            allTime = allTime.add(record, costSeen)
            turnPage()
            today = today.add(record, costSeen)
            month = month.add(record, costSeen)
        }
        return record
    }

    fun report(recentLimit: Int = 20): UsageReport = lock.withLock {
        turnPage()
        UsageReport(
            today = today,
            month = month,
            allTime = allTime,
            byModel = records.groupBy { it.model }.mapValues { (_, rs) -> totals(rs) },
            recent = records.toList().takeLast(recentLimit).reversed(),
            note = "In-process counters since startup; the last $capacity calls are retained. " +
                "Costs appear only for providers that report them. Not billing-grade.",
        )
    }

    private fun turnPage() {
        val now = LocalDate.now(clock)
        if (now == day) return
        if (now.withDayOfMonth(1) != day.withDayOfMonth(1)) month = UsageTotals()
        today = UsageTotals()
        day = now
    }

    private fun totals(rs: List<UsageRecord>): UsageTotals = rs.fold(UsageTotals()) { acc, r -> acc.add(r, costSeen) }

    private fun UsageTotals.add(r: UsageRecord, trackCost: Boolean): UsageTotals {
        val calls = this.calls + 1
        val totalLatency = averageLatencyMillis * this.calls + r.latencyMillis
        return UsageTotals(
            calls = calls,
            failures = failures + if (r.failed) 1 else 0,
            inputTokens = inputTokens + r.inputTokens,
            outputTokens = outputTokens + r.outputTokens,
            characters = characters + r.characters,
            costUsd = if (!trackCost) null else (costUsd ?: 0.0) + (r.costUsd ?: 0.0),
            averageLatencyMillis = totalLatency / calls,
        )
    }
}
