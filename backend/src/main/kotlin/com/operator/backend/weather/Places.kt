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
 * Be sure or search. A search is always an acceptable answer, and a forecast for the wrong town said
 * as fact is not. So a town is only given when its state was said, when it is the user's own, or when
 * it is the one large city of that name with no other near enough in size or to home to be meant.
 * Anything else that might be a place is [Whereabouts.Elsewhere].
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

    /** Large towns whose names more often mean something else. They need their state. */
    private val MEANS_SOMETHING_ELSE = setOf(
        "washington", "uptown", "spring", "normal", "surprise", "sunrise", "paradise", "enterprise", "centennial", "independence", "hollywood", "manhattan",
        "deer valley", "bethlehem", "odessa", "toledo", "cordova", "vancouver", "cambridge", "jamaica", "allen", "tyler", "gary", "carson", "davis", "kendall", "elizabeth", "irving", "jackson",
        "center city", "financial district", "university of texas",
    )

    /** Towns whose names are ordinary words when written small. */
    private val ALSO_WORDS = setOf("reading", "mobile", "orange", "buffalo", "corona", "bend", "nice")

    /** "West Texas" is not the town of West, Texas. With a comma it is. */
    private val PARTS_OF_A_STATE = "north south east west central northern southern eastern western upper lower".split(' ').toSet()

    /** With "Day" after them. Denver, day after tomorrow, is not one. */
    private val HOLIDAYS = setOf("independence", "labor", "memorial", "christmas", "thanksgiving", "presidents", "veterans", "valentines", "mothers", "fathers", "patricks")

    /** Written with a capital and still no place. */
    private val CAPITALS = (
        "i im ill ive id operator am pm day eve fourth veterans valentines mothers fathers hey hi hello ok okay please thanks and but so or if " +
            "will is are was what whats how hows when where do does did should would could can may any has have give tell " +
            "temperature temperatures temp temps conditions outlook humidity high low " +
            "tornado flash flood severe thunderstorm blizzard winter heat hurricane warning watch advisory weather forecast national service"
        ).split(' ').toSet()

    /** After a town's name, these make it the name of something else: Jackson Hole, Union Station. */
    private val PART_OF_A_NAME = setOf(
        "park", "field", "station", "stadium", "hole", "county", "day", "game", "arena", "center", "centre", "beach", "lake", "river", "mountain", "mountains",
        "state", "valley", "springs", "falls", "heights", "canyon", "island", "national", "street", "avenue", "road",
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
            "christmas easter thanksgiving halloween " +
            "one two three four five six seven eight nine ten eleven twelve twenty thirty half another few couple " +
            "celsius fahrenheit degrees inches general case normal surprise hope real total golf tennis baseball football soccer " +
            "bay running walking driving hiking camping fishing flying travel rain snow storm wind"
        ).split(' ').toSet()

    /** May follow a place without changing what the question is about. */
    private val TIME = setOf(
        "today", "tonight", "tomorrow", "this", "next", "on", "later", "now", "right", "over", "at", "in", "for", "then", "too", "instead",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "area", "please",
    )

    /**
     * Ordinary words that are also towns. Written small they are the word. With a capital, after "in",
     * they are somewhere: "weather in Surprise" was given home's forecast without a word about it.
     */
    private val ORDINARY = (
        "home work school church town outside general case normal surprise hope real total golf tennis baseball football soccer bay running walking driving hiking camping " +
            "fishing flying travel rain snow storm wind spring summer fall autumn winter sunrise sunset dawn dusk early late christmas easter thanksgiving halloween " +
            "hurricane tornado heat blizzard high low outlook flash flood warning watch advisory severe thunderstorm service national ok okay eve independence labor memorial day please hey"
        ).split(' ').toSet()
    /** "For Christmas" and "for Spring" say when. */
    private val TIMES_OF_YEAR = setOf("spring", "summer", "fall", "autumn", "winter", "sunrise", "sunset", "dawn", "dusk", "christmas", "easter", "thanksgiving", "halloween", "early", "late", "day", "labor", "memorial", "independence", "eve")

    /** What may stand before "weather" without being where it is. */
    private val KINDS_OF_WEATHER = (
        "current latest local severe good bad nice great awful hot cold warm cool dry wet rainy sunny snowy stormy weekend hourly daily weekly extended full whole same crazy terrible beautiful lovely outside outdoor " +
            "high low highest lowest average record overnight morning afternoon evening night day daytime nighttime outdoors " +
            "check get give tell show and is was will be to of more much better worse winter summer actual official usual typical normal"
        ).split(' ').toSet()
    private val SKY = "anything sunny rainy snowy cold hot warm dry windy nice storms showers thunderstorms umbrella jacket sun clouds cloudy humid sir thing things raining snowing rain snow hail windy foggy icy freezing muggy breezy stormy chilly".split(' ').toSet()
    private val WHEN_NEXT = setOf("this", "today", "tonight", "tomorrow", "next", ",")

    internal val OPENING = Regex("""^(?:(?:(?:also|sorry|wait|hold on|then|by the way|btw|quick question|excuse me|hi|hello|thanks|please|seriously|honestly|again|good|nice|great|cool)\b(?=[\s]*[,.!])|(?:well|u+m+|u+h+|e+r+|h+m+|oh|yeah|yes|no|nope|so|okay|ok|alright|all right|right|and|hey|anyway|actually|listen|look|now|man|wow)\b)[\s,.!]+)+""", RegexOption.IGNORE_CASE)

    /** Before "weather" and with a capital only because the question begins there. */
    private fun saysWhen(word: String) = plain(word).let { it in KINDS_OF_WEATHER || it.removeSuffix("s") in setOf("today", "tomorrow", "tonight", "weekend", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday") }

    /** What may follow "at" and be where the user is, or be no place at all. */
    private const val AT_HOME = "noon|midnight|night|dawn|dusk|sunrise|sunset|lunch|lunchtime|dinner|breakfast|bedtime|christmas|easter|thanksgiving|halloween|home|work|school|church|town|office|game|lake(?! (?!today|tonight|tomorrow|this|on|in|right|now|later)\\w)|park|pool|airport|gym|store|" +
        "moment|minute|end|start|beginning|time|same|weekend|all|any|least|most|once|first|last|this|that|it|what|which|about|around|approximately|exactly|my|our|your|his|her|their|a|an|" +
        "one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|half|quarter|present|hand|my|me|us|you|him|them|some|another|every|each|no|practice|rehearsal|recess|class|kickoff|tipoff|halftime|pickup|dropoff|daybreak|nightfall|sundown|sunup|dismissal|graduation|baseball|football|" +
        "soccer|softball|basketball|tennis|golf|swim|track|prom|happy|tee|launch|showtime|brunch|supper|midday|be|see|get|go|going|do|check|know|tell|bring|wear"
    private const val ON_A_DAY = "monday|tuesday|wednesday|thursday|friday|saturday|sunday|mondays|tuesdays|wednesdays|thursdays|fridays|saturdays|sundays|weekend|weekends|weekday|weekdays|" +
        "january|february|march|april|may|june|july|august|september|october|november|december|christmas|easter|thanksgiving|halloween|new|labor|memorial|independence|valentine|valentines|mother|mothers|father|fathers|veterans|presidents|" +
        "first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth|eleventh|twelfth|thirteenth|fourteenth|fifteenth|sixteenth|seventeenth|eighteenth|nineteenth|twentieth|twenty|thirtieth|thirty|last|next|that|this|it|my|our|your|his|her|their|a|an|" +
        "average|top|radar|way|ground|road|roads|streets|lake|water|day|days|night|nights|evening|evenings|morning|mornings|afternoon|afternoons|drive|commute|walk|run|trip|deck|patio|porch|grill|tap|and|right|now|today|tomorrow|what|which|all|any|both|me|us|you|him|them|everyone|everybody|game|race|match|opening|election|payday|trash|school|work|holiday|holidays|campus|foot|site|track|time|schedule|average|horseback|vacation"

    /** "At the ballpark" is where the user is, as far as anyone knows. These are more often somewhere else. */
    private const val AWAY = "cabins?|cottage|lake ?house|beach ?house|coast|shore|seaside|beach|ocean|sea|border|canyon|alamo|hamptons|keys|cape|islands?|falls|mountains?|summit|peak|slopes|resort|hotel|motel|campground|campsite|rental|airbnb|condo|villa|cruise|" +
        "olympics|super ?bowl|rose bowl|bowl|masters|derby|speedway|dells|ozarks|rockies|smokies|poconos|catskills|adirondacks|everglades|gorge|dunes|badlands|vineyard|capitol|white house|statue|monument|tower|dam|needle|strip|vatican|pyramids|equator|pole|" +
        "national park|state park|reservation|venue|destination|other|next"
    private const val FAMILY = "mom|dad|mother|father|sister|brother|parent|grandma|grandpa|grandmother|grandfather|grandparent|uncle|aunt|friend|cousin|son|daughter|boyfriend|girlfriend|neighbor|in-?law"

    /** Somewhere that is not where the user is, without its name. */
    private val SOMEWHERE_ELSE = listOf(
        Regex("""\b(?:up|down|back|out) (?:north|south|east|west)\b|\bto the (?:north|south|east|west)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:weather|forecast|raining|snowing|rain|snow|cold|hot|warm|like)\b.*\bwhere (?!(?:i am|i'm|we are|we're|i live|we live)(?: (?:at|standing|sitting|parked|working))?(?: (?:now|right now|today|tonight|tomorrow|this \w+|next \w+))*\W*$)\w+""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:overseas|abroad|in (?:the )?(?:us|u\.s\.?|usa|united states|states|country|nation)(?! \w+ly)|(?:the|that) (?:\w+ )?coast)\b""", RegexOption.IGNORE_CASE),
        // "In martha's vineyard", and not "in today's forecast".
        Regex("""\b(?:in|at|on) (?!today|tomorrow|tonight)\w+['’]s\b(?! (?:day|eve|game|party|birthday|wedding|practice|recital|graduation)\b)""", RegexOption.IGNORE_CASE),
        // Small letters hide a name: "at lake tahoe", "on maui", "heading to yellowstone".
        Regex("""\b[Aa]t (?!the\b|(?:$AT_HOME)\b)[a-z]\w+|\b[Oo]n (?!the\b|(?:$ON_A_DAY)\b|\w+(?: \w+)? day\b)[a-z]\w+|\b(?:driving|drive|headed|heading|flying|trip|travell?ing|way) to (?!the\b|(?:$AT_HOME)\b)[a-z]\w+"""),
        Regex("""\b(?:at|on|to|near|by) (?:the|my|our) (?:\w+ ){0,2}?(?:$AWAY)\b""", RegexOption.IGNORE_CASE),
        // "At my sister's", and not "at my sister's game".
        Regex("""\b(?:at|to|near|by) (?:my|our) (?:\w+ )?(?:\w+['’]s|\w+s['’]|(?:$FAMILY)s)(?= (?:today|tonight|tomorrow|this|on|right|now|later|next|place)\b|[\s?.!,]*$)""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:my|our) (?!own\b)[\w'’]+ (?:house|home|place|apartment|town|city|cabin|farm|ranch)\b|\b(?:his|her|their|your) (?:house|home|place|apartment|town|city|cabin|farm|ranch)\b""", RegexOption.IGNORE_CASE),
    )
    /** "In Denver or here" is two places. */
    private val AND_HERE = Regex("""\b(?:or|and|versus|vs\.?|than|as well as|compared (?:to|with))(?: (?:then|also|maybe|even|back))* (?:here|at home|home|at my (?:house|place))\b|\b(?:here|home) (?:or|and|versus|vs\.?|compared)\b""", RegexOption.IGNORE_CASE)

    /** Large cities that are first names too. "What about Austin" may be about his jacket. */
    private val ALSO_PEOPLE = setOf("austin", "charlotte", "eugene", "norman", "madison", "savannah", "lincoln", "orlando", "aurora", "dallas", "phoenix", "houston", "chandler", "garland", "grant", "jordan", "paris")

    private val LEADS = setOf("in", "near", "around", "at", "for", "on", "to", "from", "over")
    private val LEADS_TO_A_PLACE = setOf("in", "near", "around")
    private val OF_A_PLACE = setOf("weather", "forecast", "temperature", "temps")
    private const val LONGEST_NAME = 4
    /** The size from which a city may be meant by its name alone, and how much smaller all others of that name must be. */
    private const val LARGE = 100_000L
    private const val TIMES_LARGER = 10
    private const val NEARBY_KM = 150.0

    private val WORD = Regex("""[\p{L}\p{M}\d.'’]+|[,;?!]""")

    private val STOPS = setOf("?", "!", ";")
    private val FILLER_BEFORE = Regex("""^(?:(?:um|uh|oh|yeah|it's|its|i'm|im|i am|we're|we are|i mean|i meant|in|at|near|the one in)\b[\s,]*)+""", RegexOption.IGNORE_CASE)
    private val FILLER_AFTER = Regex("""(?:[\s,]*\b(?:please|i think|i guess|thanks|thank you|area))*[\s.!?]*$""", RegexOption.IGNORE_CASE)

    /** [lesser] are further towns of the same name in the same state, which count only against being sure. */
    private class Listing(val towns: Map<String, List<Town>>, val abroad: Map<String, Long>, val lesser: Map<String, List<Town>>)

    private val listing: Listing by lazy {
        val towns = HashMap<String, MutableList<Town>>()
        val abroad = HashMap<String, Long>()
        val lesser = HashMap<String, MutableList<Town>>()
        val stream = checkNotNull(Places::class.java.getResourceAsStream("/places.tsv.gz")) { "places.tsv.gz is missing" }
        GZIPInputStream(stream).bufferedReader().useLines { lines ->
            lines.filterNot { it.startsWith("#") }.forEach { line ->
                val f = line.split('\t')
                val key = f[0].split(' ', '-').joinToString(" ", transform = ::plain)
                if (f[1] == "-") abroad[key] = f[4].toLong()
                // Largest first, so a second entry for the same town is the lesser one.
                else towns.getOrPut(key) { ArrayList(1) }.let { all ->
                    val town = Town(f[0], f[1], f[2].toDouble(), f[3].toDouble(), f[4].toLong())
                    if (all.none { it.state == f[1] }) all += town else lesser.getOrPut(key) { ArrayList(1) } += town
                }
            }
        }
        towns.values.forEach { all -> all.sortByDescending { it.population } }
        Listing(towns, abroad, lesser)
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
     * The place in what was [spoken]. [near] is the user's own town. [followUp] also takes "and Denver?", where
     * nothing but the place is said.
     */
    fun find(spoken: String, near: Town? = null, followUp: Boolean = false): Whereabouts {
        // "Well, what's the weather": the first word is not a place, whatever it is.
        val said = OPENING.replace(spoken, "").ifBlank { spoken }
        val words = WORD.findAll(said).map { it.value }.toList()
        val found = LinkedHashSet<Town>()
        var i = 0
        while (i < words.size) {
            val word = words[i]
            val previous = words.getOrNull(i - 1)
            // "the Kansas City area" is led to by the word before "the".
            val before = (if (previous.equals("the", ignoreCase = true)) words.getOrNull(i - 2) else previous)?.lowercase()
            val starts = previous == null || previous in STOPS || previous.endsWith(".")
            val alone = followUp && (previous == null || before == "about" || before == "and")
            // New Year's Eve, Independence Day.
            val then = words.getOrNull(i + 1)?.let(::plain).orEmpty()
            if (plain(word) == "new" && then.startsWith("year") || then == "day" && plain(word) in HOLIDAYS) { i += 2; continue }
            if (!word[0].isLetter()) { i++; continue }
            // An ordinary word written as a name, where a name would be.
            val asName = word[0].isUpperCase() && !starts && plain(word) in ORDINARY &&
                (before in LEADS_TO_A_PLACE || (before == "for" && words.getOrNull(i - 2)?.lowercase() in FORECAST_FOR || before == "at") && plain(word) !in TIMES_OF_YEAR)
            val place = at(words, i, near)
            // "In high point": two words that are together a town are one, whatever each is alone.
            val wholeName = before in LEADS_TO_A_PLACE && place != null && place.end > i + 1
            if (plain(word) in CAPITALS && !asName && !wholeName && !(before in LEADS_TO_A_PLACE && plain(word) in setOf("high", "low", "outlook"))) { i++; continue }
            val end = place?.end ?: (i + 1)
            val beforeWeather = words.getOrNull(end)?.lowercase() in OF_A_PLACE
            val unknownBefore = place == null && beforeWeather && (starts || before in setOf("what's", "what’s", "whats", "how's", "how’s", "the", "is")) &&
                couldBeAPlace(word) && plain(word) !in KINDS_OF_WEATHER && plain(word) !in ORDINARY
            val suspect = when {
                asName || unknownBefore || wholeName -> true
                // "Today's weather", "Hourly forecast".
                starts && beforeWeather && end == i + 1 && saysWhen(word) -> false
                place == null && plain(word) in NOT_A_PLACE -> false
                // The first word has a capital whatever it is, so there it has to be known.
                word[0].isUpperCase() -> !starts || place != null || beforeWeather || words.getOrNull(i + 1)?.lowercase() in WHEN_NEXT && plain(word) !in SKY && plain(word) !in ORDINARY
                place == null -> (before in LEADS_TO_A_PLACE || before == "for" && words.getOrNull(i - 2)?.lowercase() in FORECAST_FOR) && couldBeAPlace(word)
                plain(word) in ALSO_WORDS -> before in LEADS_TO_A_PLACE
                else -> before in LEADS || beforeWeather || alone
            }
            if (!suspect) { i++; continue }
            val town = (place?.where as? Whereabouts.In)?.town ?: return Whereabouts.Elsewhere
            val sure = town == near || beforeWeather || before in LEADS_TO_A_PLACE || before == "at" ||
                // "A jacket for Jackson" may be for a boy. Searching suits him and the city alike.
                before == "for" && words.getOrNull(i - 2)?.lowercase() in FORECAST_FOR ||
                alone && words.drop(end).firstOrNull { it[0].isLetterOrDigit() }.let { it == null || it.lowercase() in TIME }
            if (!sure || followUp && before == "about" && town != near && plain(word) in ALSO_PEOPLE && end == i + 1) return Whereabouts.Elsewhere
            found += town
            i = end
        }
        if (found.size == 1 && AND_HERE.containsMatchIn(said)) return Whereabouts.Elsewhere
        return when (found.size) {
            0 -> if (SOMEWHERE_ELSE.any { it.containsMatchIn(said) }) Whereabouts.Elsewhere else if (HERE.containsMatchIn(said)) Whereabouts.Here else Whereabouts.Unsaid
            1 -> Whereabouts.In(found.single())
            else -> Whereabouts.Elsewhere
        }
    }

    /**
     * The place an answer to "which town?" gives, written properly, or null when it is not one. All of
     * the answer has to be the place: "Mason, come here" is somebody else talking.
     */
    fun reply(said: String, home: Town? = null): String? {
        val words = WORD.findAll(FILLER_AFTER.replace(FILLER_BEFORE.replace(said.trim(), ""), "")).map { it.value }.filter { it != "." }.toList()
        if (words.isEmpty() || words.size > LONGEST_NAME + 4) return null
        if (words.size == 1 && plain(words[0]) in setOf("home", "here")) return home?.label
        for (length in minOf(LONGEST_NAME, words.size) downTo 1) {
            val spoken = words.take(length).joinToString(" ", transform = ::plain)
            val towns = listing.towns[ALSO_CALLED[spoken] ?: spoken].orEmpty()
            if (towns.isEmpty() && spoken !in listing.abroad) continue
            // "Nice." and "Okay." are said about anything.
            if (words.size == 1 && (spoken in NOT_A_PLACE || spoken in CAPITALS || spoken == "nice")) return null
            val rest = words.drop(length).filter { it != "," }
            if (rest.isEmpty()) return towns.firstOrNull { it == home }?.label ?: words.take(length).joinToString(" ") { it.trimEnd('.').replaceFirstChar(Char::uppercase) }
            val state = STATE_BY_NAME[rest.joinToString(" ", transform = ::plain)] ?: rest.singleOrNull()?.filter { it != '.' }?.uppercase()?.takeIf { it in STATES } ?: continue
            towns.firstOrNull { it.state == state }?.let { return it.label }
        }
        return null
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
            // Miami, Oklahoma, or is the weather in Miami okay? There is a town of that name in both, so it is looked up.
            val code = words.getOrNull(end)
            if (state == null && code != null && code in CODES_THAT_ARE_WORDS && towns.any { it.state == code } && words[0].lowercase() !in setOf("is", "will", "are", "isn't"))
                return Found(Whereabouts.Elsewhere, end + 1)
            // Said in full, it is that town, even one called Normal, Nevada or Home.
            if (state != null && (next > end || spoken !in PARTS_OF_A_STATE)) towns.firstOrNull { it.state == state }?.let { return Found(Whereabouts.In(it), after) }

            if (length == 1 && spoken in NOT_A_PLACE) return null
            if (spoken in ABROAD || key == spoken && spoken in STATE_BY_NAME) return Found(Whereabouts.Elsewhere, end)
            val large = listing.abroad[key]
            if (towns.isEmpty() && large == null) continue
            if (state != null) return Found(Whereabouts.Elsewhere, after)
            val following = words.getOrNull(end)?.takeIf { it[0].isLetter() && it.lowercase() !in TIME && plain(it) !in CAPITALS }
            if (following != null && (plain(following) in PART_OF_A_NAME || plain(following) in ABROAD || following[0].isUpperCase())) return Found(Whereabouts.Elsewhere, end)

            if (near != null && near in towns) return Found(Whereabouts.In(near), end)
            val largest = towns.firstOrNull()
            val sure = largest != null && phrase[0][0].isUpperCase() && largest.population >= LARGE && spoken !in MEANS_SOMETHING_ELSE &&
                (towns.drop(1) + listing.lesser[key].orEmpty()).all { it.population * TIMES_LARGER <= largest.population && (near == null || kilometres(it, near) > NEARBY_KM) } &&
                (large ?: 0) * TIMES_LARGER <= largest.population
            return Found(if (sure) Whereabouts.In(largest) else Whereabouts.Elsewhere, end)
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
