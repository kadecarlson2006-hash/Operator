package com.operator.backend.usage

import com.operator.backend.ai.AIProviderException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.io.File
import java.net.ConnectException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Clock
import java.time.LocalDate

/** Today's money is used up. Nothing was sent. */
class SpendLimitException : AIProviderException(SpendMeter.REACHED)

enum class Paid { MODEL, SEARCH, MEMORY, VISION, HEARING, SPEECH }

@Serializable
data class SpendReport(
    val day: String,
    val todayUsd: Double,
    /** How much of [todayUsd] is a guess, because whoever was paid did not say. */
    val estimatedUsd: Double,
    val monthUsd: Double,
    val limitUsd: Double?,
    val byKind: Map<String, Double>,
)

/**
 * What today has cost, and the point at which it stops (ADR-060).
 *
 * It sits in the clients that send the requests, not in the routes: one spoken question can be a
 * rewrite, an embedding, a search, a fallback and a voice, and a route sees one answer.
 *
 * A call that may have been served is counted even when its answer never arrived. What was not
 * priced in the reply is counted at a guess on the high side, since the failure that matters is
 * spending more than it says.
 */
class SpendMeter(
    /** Null for no limit. */
    private val limitUsd: Double? = null,
    private val clock: Clock = Clock.systemDefaultZone(),
    /** Kept so that restarting the backend does not start the day again. */
    private val file: File? = null,
) {
    @Serializable
    private data class Ledger(
        val day: String,
        val byKind: Map<String, Double> = emptyMap(),
        val estimatedUsd: Double = 0.0,
        val monthBeforeUsd: Double = 0.0,
        val warned: Boolean = false,
    ) {
        val todayUsd: Double get() = byKind.values.sum()
    }

    private var ledger: Ledger = read() ?: Ledger(today())

    private fun today(): String = LocalDate.now(clock).toString()

    @Synchronized
    private fun current(): Ledger {
        val day = today()
        if (ledger.day != day) {
            val sameMonth = ledger.day.take(MONTH_CHARS) == day.take(MONTH_CHARS)
            ledger = Ledger(day, monthBeforeUsd = if (sameMonth) ledger.monthBeforeUsd + ledger.todayUsd else 0.0)
        }
        return ledger
    }

    fun spent(): Boolean = limitUsd != null && current().todayUsd >= limitUsd

    /** Runs [send], which makes one paid request, unless the day is spent. The caller then [add]s what it cost. */
    suspend fun <T> sending(kind: Paid, expectedUsd: Double, send: suspend () -> T): T {
        if (spent()) throw SpendLimitException()
        return try {
            send()
        } catch (e: Exception) {
            lost(kind, e, expectedUsd)
            throw e
        }
    }

    /** A request that ended in [why] with no answer. Cancelled and timed-out ones may be billed all the same. */
    fun lost(kind: Paid, why: Throwable, expectedUsd: Double) {
        if (!neverLeft(why)) add(kind, null, expectedUsd)
    }

    /** [costUsd] as reported, or null to count [expectedUsd]. */
    @Synchronized
    fun add(kind: Paid, costUsd: Double?, expectedUsd: Double) {
        val reported = costUsd?.takeIf { it.isFinite() && it >= 0 }
        val usd = reported ?: expectedUsd
        val now = current()
        ledger = now.copy(
            byKind = now.byKind + (kind.name to (now.byKind[kind.name] ?: 0.0) + usd),
            estimatedUsd = now.estimatedUsd + if (reported == null) usd else 0.0,
        )
        if (!now.isSpent() && ledger.isSpent()) log.warn("Today's spending limit of \${} is reached; nothing more is sent until tomorrow", limitUsd)
        write()
    }

    private fun Ledger.isSpent() = limitUsd != null && todayUsd >= limitUsd

    /** Something to say once a day, when most of it is gone. */
    @Synchronized
    fun takeWarning(): String? {
        val now = current()
        if (limitUsd == null || now.warned || now.todayUsd < limitUsd * WARN_AT) return null
        ledger = now.copy(warned = true)
        write()
        return NEARLY
    }

    @Synchronized
    fun report(): SpendReport = current().let {
        SpendReport(it.day, it.todayUsd, it.estimatedUsd, it.monthBeforeUsd + it.todayUsd, limitUsd, it.byKind)
    }

    private fun read(): Ledger? = file?.takeIf { it.isFile }?.let {
        runCatching { JSON.decodeFromString<Ledger>(it.readText()).also { l -> LocalDate.parse(l.day) } }
            .onFailure { log.warn("Could not read what was spent earlier today; counting from zero") }.getOrNull()
    }

    private fun write() {
        val target = file ?: return
        runCatching {
            val next = File(target.path + ".new")
            next.writeText(JSON.encodeToString(Ledger.serializer(), ledger))
            Files.move(next.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { log.warn("Could not save what was spent: {}", it::class.simpleName) }
    }

    /** No connection was made, so nobody can have charged for it. An evening offline must not use up the day. */
    private fun neverLeft(e: Throwable): Boolean = generateSequence(e) { it.cause }.take(MAX_CAUSES)
        .any { it is ConnectException || it is UnknownHostException || it is UnresolvedAddressException }

    companion object {
        const val FILE_NAME = ".operator-spend.json"
        const val REACHED = "Today's spending limit is reached."
        const val NEARLY = "By the way, most of today's spending limit is used."

        // Guesses for replies that carry no price, meant to be high. Not anybody's price list.
        const val MODEL_USD = 0.01
        const val SEARCH_USD = 0.03
        const val MEMORY_USD = 0.0001
        const val VISION_USD = 0.01
        const val HEARING_USD_PER_SECOND = 0.0001
        const val SPEECH_USD_PER_CHARACTER = 0.0002

        private const val WARN_AT = 0.8
        private const val MONTH_CHARS = 7
        private const val MAX_CAUSES = 10
        private val JSON = Json { ignoreUnknownKeys = true }
        private val log = LoggerFactory.getLogger(SpendMeter::class.java)
    }
}
