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
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/** Today's money is used up. Nothing was sent. */
class SpendLimitException : AIProviderException(SpendMeter.REACHED)

/**
 * Who a paid call is for, which decides how much of the day it may use. Set by the route and carried
 * by the coroutine, so the clients underneath need not be told.
 */
enum class Spender(val share: Double) : CoroutineContext.Element {
    /** Nobody asked: what was overheard, and whether to remark on it. Goes first, or talk in the room makes Operator deaf to its name. */
    ROOM(0.60),

    /** Somebody asked. */
    ASKED(1.0);

    override val key: CoroutineContext.Key<*> get() = Key

    companion object Key : CoroutineContext.Key<Spender>
}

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
 * The day is used up in an order: the room, then searches and pictures, then everything else. What is
 * left at the end is for hearing and answering a question put to Operator by name.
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
    /** What a character of speech is counted at: the owner's figure from `.env`, or the guess. */
    val speechUsdPerCharacter: Double = SPEECH_USD_PER_CHARACTER,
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

    /** Admitted and not yet paid for, so that several at once cannot all fit under the last cent. */
    private var reservedUsd = 0.0
    private var ledger: Ledger = read() ?: Ledger(today())

    private fun today(): String = LocalDate.now(clock).toString()

    @Synchronized
    private fun current(): Ledger {
        val day = today()
        // A clock put back does not hand the day's money back. One that had been far ahead must not
        // keep the day from ever ending, so it takes the real date and what was spent goes with it.
        if (day < ledger.day) {
            if (LocalDate.parse(day).plusDays(1).toString() < ledger.day) ledger = ledger.copy(day = day)
        } else if (ledger.day != day) {
            val sameMonth = ledger.day.take(MONTH_CHARS) == day.take(MONTH_CHARS)
            ledger = Ledger(day, monthBeforeUsd = if (sameMonth) ledger.monthBeforeUsd + ledger.todayUsd else 0.0)
        }
        return ledger
    }

    /** Whether one more call of this kind fits in its share of the day. */
    @Synchronized
    fun affords(kind: Paid, expectedUsd: Double, spender: Spender = Spender.ASKED): Boolean {
        val limit = limitUsd ?: return true
        val share = when (kind) {
            Paid.SEARCH, Paid.VISION -> minOf(EXTRAS_SHARE, spender.share)
            // What is about to be said has been paid for already, so it may go a little past the end.
            Paid.SPEECH -> SPEECH_SHARE
            else -> spender.share
        }
        return current().todayUsd + reservedUsd + expectedUsd <= limit * share
    }

    /** Sets money aside. Whoever does so gives it back with [release], after counting what it really cost. */
    @Synchronized
    fun reserve(kind: Paid, usd: Double, spender: Spender): Boolean = affords(kind, usd, spender).also { if (it) reservedUsd += usd }

    @Synchronized
    fun release(usd: Double) { reservedUsd = (reservedUsd - usd).coerceAtLeast(0.0) }

    /** Runs [send], which makes one paid request, unless the day is spent. [send] itself [add]s what it cost, before the money set aside is free again. */
    suspend fun <T> sending(kind: Paid, expectedUsd: Double, send: suspend () -> T): T {
        if (!reserve(kind, expectedUsd, coroutineContext[Spender] ?: Spender.ASKED)) throw SpendLimitException()
        return try {
            send()
        } catch (e: Exception) {
            lost(kind, e, expectedUsd)
            throw e
        } finally {
            release(expectedUsd)
        }
    }

    /** A request that ended in [why] with no answer. Cancelled and timed-out ones may be billed all the same. */
    fun lost(kind: Paid, why: Throwable, expectedUsd: Double) {
        if (!neverLeft(why)) add(kind, null, expectedUsd)
    }

    /** [costUsd] as reported, or null to count [expectedUsd]. Free is not believed: it can mean billed elsewhere. */
    @Synchronized
    fun add(kind: Paid, costUsd: Double?, expectedUsd: Double) {
        val reported = costUsd?.takeIf { it.isFinite() && it > 0 }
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

    /** Something to say when most of the day's money is gone. Offered until the phone reports that it was [heard]. */
    @Synchronized
    fun warning(): String? = NEARLY.takeIf { limitUsd != null && !current().warned && current().todayUsd >= limitUsd * WARN_AT }

    @Synchronized
    fun heard() {
        // One that comes too early, or late from yesterday, must not use up a notice not yet given.
        if (warning() == null) return
        ledger = current().copy(warned = true)
        write()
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
        private const val SEARCH_BASE_USD = 0.015
        private const val SEARCH_RESULT_USD = 0.005
        fun searchUsd(results: Int): Double = SEARCH_BASE_USD + SEARCH_RESULT_USD * results
        const val MEMORY_USD = 0.0001
        const val VISION_USD = 0.01
        const val HEARING_USD_PER_SECOND = 0.0002
        // The guess, when .env gives no price. Was 0.0003, which used a third of a $2 day in 20 minutes
        // on the phone (2027-01-01). Prices seen for the Flash model are near 0.00005, so this is about double.
        const val SPEECH_USD_PER_CHARACTER = com.operator.core.config.OperatorConfig.DEFAULT_SPEECH_USD_PER_THOUSAND / 1_000

        private const val WARN_AT = 0.8
        private const val EXTRAS_SHARE = 0.85
        private const val SPEECH_SHARE = 1.25
        private const val MONTH_CHARS = 7
        private const val MAX_CAUSES = 10
        private val JSON = Json { ignoreUnknownKeys = true }
        private val log = LoggerFactory.getLogger(SpendMeter::class.java)
    }
}
