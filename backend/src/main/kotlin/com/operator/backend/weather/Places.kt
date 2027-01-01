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

    /** "Here", "outside", "at home": where the user is, whatever was being talked about. */
    data object Here : Whereabouts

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
 * a phrase either matches the list or it is not a place.
 *
 * Which town of several was meant is not worth being clever about: the state if it was said, a town
 * that really is near home, or else the largest. The answer names it, so a wrong one is heard.
 * The list is GeoNames (CC BY 4.0), US towns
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
        "jordan", "lebanon", "cuba", "peru", "panama", "chile", "egypt", "israel", "turkey", "norway", "sweden", "poland", "austria", "denmark", "netherlands",
        "holland", "switzerland", "portugal", "iceland", "finland", "korea", "vietnam", "thailand", "argentina", "colombia", "jamaica", "bahamas",
    )

    /** Too small for the list of large cities, and still what the name means to most people. */
    private val FAMOUS_ABROAD = setOf("nice", "belfast", "geneva", "florence", "venice", "vancouver")

    /** Towns whose names are ordinary words when written small. */
    private val ALSO_WORDS = setOf("reading", "mobile", "orange", "buffalo", "corona", "bend", "nice")

    /** After a town's name, these make it the name of something else: Jackson Hole, Union Station. */
    private val PART_OF_A_NAME = setOf(
        "park", "field", "station", "stadium", "hole", "county", "day", "game", "arena", "center", "centre", "beach", "lake", "river", "mountain", "mountains",
        "valley", "springs", "falls", "heights", "canyon", "island", "national", "street", "avenue", "road",
    )

    /** State codes that are also words, and so need a comma: "is the weather in Miami OK". */
    private val CODES_THAT_ARE_WORDS = setOf("OK", "IN", "OR", "ME", "HI", "OH")

    private val FORECAST_FOR = setOf("weather", "forecast", "like", "outlook", "temperature", "temp", "conditions", "alerts", "warnings", "today", "tonight", "tomorrow", "weekend", "week")
    private val HERE = Regex("""\b(here|outside|at home|out there|my (area|town|city|neighbou?rhood|house|place))\b""", RegexOption.IGNORE_CASE)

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
            "bay running walking driving hiking camping fishing flying travel rain snow storm wind"
        ).split(' ').toSet()

    /** May follow a place without changing what the question is about. */
    private val TIME = setOf(
        "today", "tonight", "tomorrow", "this", "next", "on", "later", "now", "right", "over", "at", "in", "for", "then", "too", "instead",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "area", "please",
    )

    private val LEADS = setOf("in", "for", "at", "near", "around")
    private val LEADS_TO_A_PLACE = setOf("in", "near", "around")
    private const val LONGEST_NAME = 4
    private const val WELL_KNOWN = 20_000L
    private const val LARGE = 500_000L
    private const val NEARBY_KM = 150.0
    /** How many times larger a far city must be before it is the one meant and not the town up the road. */
    private const val FAR_LARGER = 30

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
                // Largest first, so a second entry for the same town is the lesser one.
                else towns.getOrPut(key) { ArrayList(1) }.let { all ->
                    if (all.none { it.state == f[1] }) all += Town(f[0], f[1], f[2].toDouble(), f[3].toDouble(), f[4].toLong())
                }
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
                // "the Kansas City area", "the UK"; but "in the morning" is not a place.
                val named = words[i].equals("the", ignoreCase = true) && words.getOrNull(i + 1)?.first()?.isUpperCase() == true
                val found = at(words, if (named) i + 1 else i, near)
                // "A jacket for Jackson" may be for a boy. Searching suits him and the city alike.
                val sure = before != "for" || words.getOrNull(i - 2)?.lowercase() in FORECAST_FOR
                if (found?.where is Whereabouts.In && sure) return found.where
                if (found != null || before in LEADS_TO_A_PLACE && (named || couldBeAPlace(words[i]))) elsewhere = true
            } else if (followUp && (i == 0 || before == "about" || before == "and")) {
                val found = at(words, i, near) ?: continue
                val rest = words.drop(found.end).firstOrNull { it[0].isLetterOrDigit() }
                if (rest == null || rest.lowercase() in TIME) return found.where
            }
        }
        return if (elsewhere) Whereabouts.Elsewhere else if (HERE.containsMatchIn(said)) Whereabouts.Here else Whereabouts.Unsaid
    }

    /** The town a setting such as "Salina, Kansas" or "salina ks" means. The state has to be there. */
    fun town(setting: String): Town? {
        val words = WORD.findAll(setting).map { it.value }.filter { it[0].isLetterOrDigit() }.toList()
        for (length in 3 downTo 1) {
            if (words.size <= length) continue
            val last = words.takeLast(length)
            val state = STATE_BY_NAME[last.joinToString(" ", transform = ::plain)]
                ?: last.singleOrNull()?.filter { it != '.' }?.uppercase()?.takeIf { it in STATES } ?: continue
            val name = words.dropLast(length).joinToString(" ", transform = ::plain)
            return listing.towns[ALSO_CALLED[name] ?: name]?.firstOrNull { it.state == state }
        }
        return null
    }

    private fun couldBeAPlace(word: String): Boolean =
        word[0].isLetter() && plain(word) !in NOT_A_PLACE && word.none { it == '\'' || it == '’' }

    private fun at(words: List<String>, start: Int, near: Town?): Found? {
        for (length in minOf(LONGEST_NAME, words.size - start) downTo 1) {
            val phrase = words.subList(start, start + length)
            if (phrase.any { !it[0].isLetterOrDigit() }) continue
            val spoken = phrase.joinToString(" ", transform = ::plain)
            val end = start + length
            val key = ALSO_CALLED[spoken] ?: spoken
            val next = if (words.getOrNull(end) == ",") end + 1 else end
            val (state, after) = stateAt(words, next, comma = next > end)
            val towns = listing.towns[key].orEmpty()
            // Said in full, it is that town, even one called Normal, Nevada or Home.
            if (state != null) towns.firstOrNull { it.state == state }?.let { return Found(Whereabouts.In(it), after) }

            val small = phrase[0][0].isLowerCase()
            if (length == 1 && (spoken in NOT_A_PLACE || small && spoken in ALSO_WORDS)) return null
            val local = towns.filter { near != null && kilometres(it, near) <= NEARBY_KM }.maxByOrNull { it.population }
            // A whole state has no one forecast.
            if (spoken in ABROAD || key == spoken && spoken in STATE_BY_NAME && spoken != "washington") return Found(Whereabouts.Elsewhere, end)
            val large = listing.abroad[key]
            if (towns.isEmpty() && large == null) continue
            val following = words.getOrNull(next)
            if (state != null || following != null && plain(following).let { it in ABROAD || spoken == "washington" && it == "state" }) return Found(Whereabouts.Elsewhere, after)
            if (next == end && following != null && following.lowercase() !in TIME && (plain(following) in PART_OF_A_NAME || following[0].isUpperCase())) {
                // A field or a station is somewhere near home; anything else is looked up.
                return if (words.getOrNull(start - 1).equals("at", ignoreCase = true)) null else Found(Whereabouts.Elsewhere, end)
            }

            val largest = towns.maxByOrNull { it.population }
            val meant = local?.takeIf { largest!!.population < FAR_LARGER * it.population } ?: largest
            // One small-town word in lower case is more often a word: Early, Texas.
            if (length == 1 && small && meant != null && meant.population < WELL_KNOWN && meant != local) return null
            val abroad = when {
                meant == null -> true
                meant == local -> large != null && large >= FAR_LARGER * meant.population
                spoken in FAMOUS_ABROAD -> true
                else -> large != null && large >= LARGE && large >= 10 * meant.population
            }
            return Found(if (abroad) Whereabouts.Elsewhere else Whereabouts.In(meant!!), end)
        }
        return null
    }

    private fun stateAt(words: List<String>, i: Int, comma: Boolean): Pair<String?, Int> {
        for (length in 3 downTo 1) {
            if (i + length > words.size) continue
            STATE_BY_NAME[words.subList(i, i + length).joinToString(" ", transform = ::plain)]?.let { return it to i + length }
        }
        // Capitals only: "in", "or", "me" and "ok" are all states.
        val code = words.getOrNull(i)?.filter { it != '.' }
        return if (code != null && code in STATES && (comma || code !in CODES_THAT_ARE_WORDS)) code to i + 1 else null to i
    }

    private fun kilometres(a: Town, b: Town): Double {
        val north = (a.latitude - b.latitude) * 111
        val east = (a.longitude - b.longitude) * 111 * Math.cos(Math.toRadians(b.latitude))
        return Math.hypot(north, east)
    }
}
