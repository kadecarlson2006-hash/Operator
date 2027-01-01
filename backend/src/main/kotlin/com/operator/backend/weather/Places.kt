package com.operator.backend.weather

import java.text.Normalizer
import java.util.zip.GZIPInputStream

/** A US town. [state] is its two letters. */
data class Town(val name: String, val state: String, val latitude: Double, val longitude: Double, val population: Long) {
    val label: String get() = "$name, ${Places.STATES[state] ?: state}"
}

/** Where a question is about. */
sealed interface Whereabouts {
    data class In(val town: Town) : Whereabouts

    /** Somewhere was named, and it is not a US town this can be sure of. */
    data object Elsewhere : Whereabouts

    /** Nowhere was named. */
    data object Unsaid : Whereabouts
}

/**
 * Finds towns in what was said, on this computer.
 *
 * The first version sent whatever followed "in" or "for" to a lookup service, so "do I need a jacket
 * for Sarah's funeral" sent "Sarah's funeral" to a stranger. Nothing said is sent anywhere from here:
 * a phrase either matches the list or it is not a place. The list is GeoNames (CC BY 4.0), US towns
 * of 500 people or more, with the large cities of other countries so that Paris is not taken for Texas.
 */
object Places {
    val STATES: Map<String, String> = (
        "AL Alabama,AK Alaska,AZ Arizona,AR Arkansas,CA California,CO Colorado,CT Connecticut,DE Delaware,DC District of Columbia," +
            "FL Florida,GA Georgia,HI Hawaii,ID Idaho,IL Illinois,IN Indiana,IA Iowa,KS Kansas,KY Kentucky,LA Louisiana,ME Maine," +
            "MD Maryland,MA Massachusetts,MI Michigan,MN Minnesota,MS Mississippi,MO Missouri,MT Montana,NE Nebraska,NV Nevada," +
            "NH New Hampshire,NJ New Jersey,NM New Mexico,NY New York,NC North Carolina,ND North Dakota,OH Ohio,OK Oklahoma,OR Oregon," +
            "PA Pennsylvania,RI Rhode Island,SC South Carolina,SD South Dakota,TN Tennessee,TX Texas,UT Utah,VT Vermont,VA Virginia," +
            "WA Washington,WV West Virginia,WI Wisconsin,WY Wyoming"
        ).split(',').associate { it.substringBefore(' ') to it.substringAfter(' ') }

    private val STATE_BY_NAME = STATES.entries.associate { (code, name) -> name.lowercase() to code }

    private val ALSO_CALLED = mapOf(
        "new york" to "new york city", "nyc" to "new york city", "vegas" to "las vegas", "philly" to "philadelphia",
        "washington dc" to "washington", "dc" to "washington", "bronx" to "the bronx",
    )

    private val ABROAD = setOf(
        "france", "england", "uk", "scotland", "wales", "ireland", "italy", "spain", "germany", "greece", "canada", "ontario", "quebec",
        "mexico", "australia", "japan", "china", "india", "russia", "brazil", "europe", "africa", "asia",
    )

    /** What follows "in" or "for" without being anywhere, several of them real towns. */
    private val NOT_A_PLACE = (
        "the a an my our your his her their here there it that this these those me us you him them home work school church town outside " +
            "today tonight tomorrow yesterday later now next about all any some which what who when why how " +
            "monday tuesday wednesday thursday friday saturday sunday weekend week month morning afternoon evening night noon midnight " +
            "lunch lunchtime dinner breakfast bedtime sunrise sunset dawn dusk early late " +
            "january february march april may june july august september october november december spring summer fall autumn winter " +
            "christmas easter thanksgiving halloween independence labor memorial " +
            "one two three four five six seven eight nine ten eleven twelve twenty thirty half another few couple " +
            "celsius fahrenheit degrees inches general case normal surprise hope real total golf tennis baseball football soccer " +
            "running walking driving hiking camping fishing flying travel rain snow storm wind"
        ).split(' ').toSet()

    /** May follow a place without changing what the question is about. */
    private val TIME = setOf(
        "today", "tonight", "tomorrow", "this", "next", "on", "later", "now", "right", "over", "at", "in", "for", "then", "too", "instead",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
    )

    private val LEADS = setOf("in", "for", "at", "near", "around")
    private val LEADS_TO_A_PLACE = setOf("in", "near", "around")
    private const val LONGEST_NAME = 4
    private const val WELL_KNOWN = 20_000L
    private const val LARGE = 500_000L

    private val WORD = Regex("""[\p{L}\p{M}\d.'’]+|[,;?!]""")

    private class Listing(val towns: Map<String, List<Town>>, val abroad: Map<String, Long>)

    private val listing: Listing by lazy {
        val towns = HashMap<String, MutableList<Town>>()
        val abroad = HashMap<String, Long>()
        val stream = checkNotNull(Places::class.java.getResourceAsStream("/places.tsv.gz")) { "places.tsv.gz is missing" }
        GZIPInputStream(stream).bufferedReader().useLines { lines ->
            lines.filterNot { it.startsWith("#") }.forEach { line ->
                val f = line.split('\t')
                val key = f[0].split(' ', '-').joinToString(" ", transform = ::plain)
                if (f[1] == "-") abroad[key] = f[4].toLong()
                else towns.getOrPut(key) { ArrayList(1) } += Town(f[0], f[1], f[2].toDouble(), f[3].toDouble(), f[4].toLong())
            }
        }
        Listing(towns, abroad)
    }

    private val MARKS = Regex("""\p{M}""")

    /** "St. Louis", "Saint Louis" and "Lee's Summit" however they were written down. */
    private fun plain(word: String): String =
        when (val w = Normalizer.normalize(word, Normalizer.Form.NFD).replace(MARKS, "").lowercase().filter { it.isLetterOrDigit() }) {
            "saint" -> "st"
            "fort" -> "ft"
            "mount" -> "mt"
            else -> w
        }

    private class Found(val where: Whereabouts, val end: Int)

    /**
     * The place in [said]. [near] is the user's own town, which decides between towns of one name.
     * [followUp] also takes "and Denver?", where nothing but the place is said.
     */
    fun find(said: String, near: Town? = null, followUp: Boolean = false): Whereabouts {
        val words = WORD.findAll(said).map { it.value }.toList()
        var elsewhere = false
        for (i in words.indices) {
            val before = words.getOrNull(i - 1)?.lowercase()
            if (before in LEADS) {
                val found = at(words, i, near)
                if (found?.where is Whereabouts.In) return found.where
                if (found != null || before in LEADS_TO_A_PLACE && couldBeAPlace(words[i])) elsewhere = true
            } else if (followUp && (i == 0 || before == "about" || before == "and")) {
                val found = at(words, i, near) ?: continue
                val rest = words.drop(found.end).firstOrNull { it[0].isLetterOrDigit() }
                if (rest == null || i > 0 && rest.lowercase() in TIME) return found.where
            }
        }
        return if (elsewhere) Whereabouts.Elsewhere else Whereabouts.Unsaid
    }

    /** The town a setting such as "Salina, Kansas" means. */
    fun town(setting: String): Town? {
        val words = WORD.findAll(setting).map { it.value }.toList()
        return (words.takeIf { it.isNotEmpty() }?.let { at(it, 0, null) }?.where as? Whereabouts.In)?.town
    }

    private fun couldBeAPlace(word: String): Boolean =
        word[0].isLetter() && plain(word) !in NOT_A_PLACE && word.none { it == '\'' || it == '’' }

    private fun at(words: List<String>, start: Int, near: Town?): Found? {
        for (length in minOf(LONGEST_NAME, words.size - start) downTo 1) {
            val phrase = words.subList(start, start + length)
            if (phrase.any { !it[0].isLetterOrDigit() }) continue
            val spoken = phrase.joinToString(" ", transform = ::plain)
            if (length == 1 && spoken in NOT_A_PLACE) return null
            val end = start + length
            val key = ALSO_CALLED[spoken] ?: spoken
            // A whole state has no one forecast.
            if (spoken in ABROAD || key == spoken && spoken in STATE_BY_NAME && spoken != "washington") return Found(Whereabouts.Elsewhere, end)
            val towns = listing.towns[key].orEmpty()
            val large = listing.abroad[key]
            if (towns.isEmpty() && large == null) continue

            val next = if (words.getOrNull(end) == ",") end + 1 else end
            val (state, after) = stateAt(words, next)
            if (state == null && plain(words.getOrElse(next) { "" }).let { it in ABROAD || spoken == "washington" && it == "state" }) {
                return Found(Whereabouts.Elsewhere, next + 1)
            }
            val town = towns.filter { state == null || it.state == state }.maxByOrNull { pull(it, near) }
                ?: return Found(Whereabouts.Elsewhere, after)
            // One small-town word in lower case is more often a word: Early, Texas.
            if (length == 1 && state == null && phrase[0][0].isLowerCase() && town.population < WELL_KNOWN && town.state != near?.state) return null
            val meantAbroad = state == null && town.state != near?.state && large != null && large >= LARGE && large >= 10 * town.population
            return Found(if (meantAbroad) Whereabouts.Elsewhere else Whereabouts.In(town), after)
        }
        return null
    }

    private fun stateAt(words: List<String>, i: Int): Pair<String?, Int> {
        for (length in 3 downTo 1) {
            if (i + length > words.size) continue
            STATE_BY_NAME[words.subList(i, i + length).joinToString(" ", transform = ::plain)]?.let { return it to i + length }
        }
        // Capitals only: "in", "or", "me" and "ok" are all states.
        val code = words.getOrNull(i)?.filter { it != '.' }
        return if (code != null && code in STATES) code to i + 1 else null to i
    }

    /** Big and far against small and near: from Salina, Abilene is the one up the road and Austin is still Texas. */
    private fun pull(town: Town, near: Town?): Double {
        if (near == null) return town.population.toDouble()
        val north = (town.latitude - near.latitude) * 111
        val east = (town.longitude - near.longitude) * 111 * Math.cos(Math.toRadians(near.latitude))
        return town.population / (north * north + east * east + 100)
    }
}
