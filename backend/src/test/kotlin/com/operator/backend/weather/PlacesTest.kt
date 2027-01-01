package com.operator.backend.weather

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlacesTest {
    private val salina = assertNotNull(Places.town("Salina, Kansas"))

    private fun find(said: String, near: Town? = salina, followUp: Boolean = false): String? = when (val w = Places.find(said, near, followUp)) {
        is Whereabouts.In -> "${w.town.name}, ${w.town.state}"
        Whereabouts.Elsewhere -> "elsewhere"
        Whereabouts.Here -> "here"
        Whereabouts.Unsaid -> null
    }

    private fun check(cases: Map<String, String?>, near: Town? = salina, followUp: Boolean = false) =
        assertEquals(cases, cases.mapValues { (said, _) -> find(said, near, followUp) })

    private fun home(name: String) = assertNotNull(Places.town(name), name)

    /** The commonest questions there are, however they are begun (F-220). */
    private val plain = listOf("Well, ", "Um, ", "Oh, ", "Yeah, ", "No, ", "So ", "").flatMap { o -> listOf("what's the weather", "what's the weather tomorrow", "what's the high temperature today", "what's the low tonight").map { o + it } } +
        listOf(
            "what's the overnight forecast", "Temperature today?", "High today?", "weather on friday", "weather on the fourth", "will it rain on my way to work", "how's the weather on the drive home", "is it going to rain at all",
            "will it rain at lunch", "will it rain at the game", "what will it be like at the lake", "weather on the weekend", "do I need to wear a jacket at five", "is it going to be cold on christmas", "do I need to bring an umbrella to work",
            "will it rain on me", "will it rain on us tonight", "will it rain on the parade", "will it rain at practice", "will it rain at the ballpark", "is it raining at the house", "weather at the farm", "will it rain at the football game", "weather on the golf course",
            "will it rain on Mother's Day", "will it rain on mother's day", "will it rain on game day", "what's the weather where I'm standing", "Today's weather", "Tomorrow's weather", "Tonight's forecast", "Current weather", "Hourly forecast", "Also, what's the weather",
            "Sorry, what's the weather", "Wait, what's the weather tomorrow", "Raining today?", "what's the weather where I am", "what's the weather like where I live tomorrow", "is there any rain on the radar",
        )

    /** In small letters, or not by name. None of these is home. */
    private val notHome = listOf(
        "weather at lake tahoe", "weather at yellowstone", "weather at disney world", "weather at wrigley field", "weather on maui", "weather on the coast", "weather at the cabin", "weather at grandma's", "weather overseas", "weather abroad",
        "what's the weather in the US", "weather in martha's vineyard", "what's the weather like where we're going", "what's the weather where I'm from", "weather where we're staying", "is it raining at yosemite", "will it snow on the east coast",
        "weather in high point", "weather in high springs", "weather in low moor", "weather in Outlook", "weather at our cabin", "weather at my cabin", "weather at my sister's", "is it raining at my sisters tonight", "At lake tahoe what's the weather",
        "weather to the east", "weather in winter park", "weather in winter haven", "weather in national city", "weather at the grand canyon", "weather at the super bowl", "what's the weather in Denver and then at home", "weather in Denver and also here", "weather in Denver as well as here",
        "what's the weather in Denver versus here", "what's the weather at home and in Denver", "weather in Denver compared to home", "weather in Miami OK", "weather in Salina OK", "I'm driving to yellowstone, what's the weather",
    )

    @Test
    fun `somewhere else is never answered with home`() {
        listOf("Salina, Kansas", "Dallas, TX", "Chicago, IL", "Los Angeles, CA", "Columbus, Ohio", "Portland, OR", "Phoenix, AZ", "Houston, TX").forEach { from ->
            assertEquals(emptyList(), notHome.map { it to find(it, home(from)) }.filter { it.second != "elsewhere" }, "from $from")
            assertEquals(emptyList(), plain.map { it to find(it, home(from)) }.filter { it.second != null }, "from $from")
        }
    }

    @Test
    fun `nothing that could be a place leaves it at home`() = check(
        listOf(
            "weather near me", "will it rain at noon", "will it rain in two hours", "will it snow for Christmas", "will it rain on Monday", "Will it rain on New Year's Eve",
            "what's the weather today", "weather for the weekend", "will it rain in an hour", "is it going to rain on my daughter's game tonight", "I'm cold, will it rain", "is there a Tornado Warning",
            "will it rain on the Fourth of July", "will it snow for Christmas this year", "will it rain in spring", "what's the current weather", "severe weather tonight", "Rain this weekend?", "Anything this weekend, rain or snow?",
            "how's the weather at the moment", "weather for tomorrow", "is the weather good for golf", "Will it rain at Christmas", "what's the weather like for driving", "will it be hot for Independence Day", "weather for Labor Day",
        ).associateWith { null } + listOf("is it raining here", "is it cold outside", "what's the weather at home", "is it going to rain in my area", "what's the weather at my house", "weather here where I live", "is it raining in my town", "is it too hot for reading outside").associateWith { "here" } + plain.associateWith { null },
    )

    @Test
    fun `a town is given when its state was said, it is home, or no other could be meant`() = check(
        mapOf(
            "what's the weather in Salina today" to "Salina, KS", "how's the weather in salina" to "Salina, KS", "is Salina getting rain" to "Salina, KS",
            "what's the forecast for the weekend in Denver" to "Denver, CO", "Denver weather" to "Denver, CO", "what's the Denver forecast" to "Denver, CO", "is it raining here in Denver" to "Denver, CO",
            "weather in Denver day after tomorrow" to "Denver, CO", "for Friday in Wichita" to "Wichita, KS", "forecast for St. Louis" to "St. Louis, MO", "forecast for Saint Louis tomorrow" to "St. Louis, MO", "weather in New York" to "New York City, NY",
            "is it raining in Winston-Salem?" to "Winston-Salem, NC", "weather in Salina Utah" to "Salina, UT", "weather in Abilene Texas tonight" to "Abilene, TX", "weather in Charleston West Virginia" to "Charleston, WV",
            "weather in Independence, Missouri" to "Independence, MO", "weather in Normal, Illinois" to "Normal, IL", "weather in Ontario, California" to "Ontario, CA", "weather in West, Texas" to "West, TX",
            "is the weather in Miami, OK bad" to "Miami, OK", "weather in Washington, DC" to "Washington, DC", "weather in Seattle" to "Seattle, WA",
            "weather in high point north carolina" to "High Point, NC", "weather in High Point" to "High Point, NC",
        ),
    )

    /** What the user would mean, or null where there is nowhere in the US a forecast could be right for. */
    private val meant = mapOf(
        "weather in Vail" to null, "weather in Breckenridge" to null, "weather in Sun Valley" to null, "weather in Mammoth" to null, "weather in Columbia" to null, "weather in Springfield" to null,
        "weather in Beverly Hills" to null, "weather in Canton" to null, "weather in Decatur" to null, "weather in Plano" to "Plano, TX", "weather in Abilene" to "Abilene, TX", "weather in Manhattan" to null,
        "weather in Belgium" to null, "weather in Morocco" to null, "weather in Angola" to null, "weather in Malta" to null, "weather in Greenland" to null, "weather in New England" to null,
        "weather in Central Park" to null, "will it be cold in paradise" to null, "forecast for holiday weekend" to null, "weather in west Texas" to null, "weather in West Texas" to null,
        "weather at Fenway Park" to null, "weather at Lake Tahoe" to null, "weather on Maui" to null, "should I bring an umbrella to Seattle" to "Seattle, WA", "weather in Independence" to null,
        "is it going to rain at Victory Field" to null, "will it rain at Union Station" to null, "do I need a jacket for Jackson" to null, "is the weather in Miami OK" to "Miami, FL",
        "do I need a jacket for Sarah's funeral" to null, "is the weather nice in Paris" to null, "weather in London" to null, "weather in Cairo" to null, "weather in Berlin" to null, "weather in Toronto" to null,
        "weather in Lima" to null, "weather in Athens" to null, "weather in Dublin" to null, "weather in Rome" to null, "weather in Nice" to null, "weather in Belfast" to null, "weather in Geneva" to null,
        "weather in Florence" to null, "weather in Venice" to null, "weather in Vancouver" to null, "weather in Jordan" to null, "weather in Lebanon" to null, "weather in Panama" to null, "weather in the UK" to null,
        "weather in the Bay Area" to null, "weather in Jackson Hole" to null, "weather in Kansas" to null, "west virginia weather" to null, "weather in Tulum" to null, "weather in Denver, Kansas" to null,
        "weather in Portland" to "Portland, OR", "weather in Kansas City" to null, "weather in Juneau" to "Juneau, AK", "weather in Reno" to "Reno, NV", "weather in Savannah" to "Savannah, GA", "weather in Anchorage" to "Anchorage, AK",
        "weather in Washington" to null, "weather in Hollywood" to null, "weather in Birmingham" to "Birmingham, AL", "weather between Denver and Salina" to null, "weather in upstate New York" to null,
        "will it snow driving to denver" to "Denver, CO", "vail weather" to null, "is Chicago getting snow" to "Chicago, IL", "weather in Cordova" to null, "weather in Deer Valley" to null,
        "weather in Normal" to null, "weather in Surprise" to null, "weather in Hope" to null, "weather in Spring" to null, "weather in Sunrise" to null, "weather in Hurricane" to null, "weather in Christmas" to null,
        "weather in Home" to null, "what's the weather like in Surprise this weekend" to null, "forecast for Hope" to null, "is it raining in Bay" to null, "weather in OK" to null,
        "forecast for yellowstone" to null, "tahoe weather" to null, "what's the tahoe weather" to null, "weather up north" to null, "weather at my mom's house" to null, "what's the weather where my mom lives" to null,
        "is it raining at my parents house" to null, "what's the weather at their place" to null, "Yellowstone this weekend, what's the weather" to null,
        "weather in New York state" to null, "weather in New York State" to null, "is it raining in Denver or here" to null, "is it raining here or in Denver" to null,
        "weather in Minneapolis" to "Minneapolis, MN", "weather in Austin" to "Austin, TX", "weather in Phoenix" to "Phoenix, AZ", "weather in Miami" to "Miami, FL",
    )

    @Test
    fun `no forecast is ever for a town that was not meant, wherever home is`() {
        // The bar set in review (F-150): any of these may be searched, and none may be wrong or taken for home.
        listOf("Salina, Kansas", "Dallas, TX", "Chicago, IL", "Los Angeles, CA", "Columbus, Ohio", "Portland, OR", "Phoenix, AZ", "Houston, TX").forEach { from ->
            meant.forEach { (said, town) ->
                val given = find(said, home(from))
                assertTrue(given == "elsewhere" || given != null && given == town, "$said, from $from: $given")
            }
        }
        // Far larger ones are elsewhere, but both are also towns within an hour of Salina.
        listOf("Abilene", "Minneapolis").forEach { assertEquals("elsewhere", find("weather in $it")) }
        assertEquals("elsewhere", find("weather in Reno", home("Dallas, TX")), "there is one an hour away")
        listOf("Seattle", "Phoenix", "Miami", "Austin", "Savannah", "Reno", "Anchorage").forEach { assertTrue(find("weather in $it")!!.startsWith(it), "$it should not need a search") }
    }

    @Test
    fun `a follow-up may be only the place`() = check(
        mapOf(
            "what about Denver tomorrow" to "Denver, CO", "Denver?" to "Denver, CO", "and Denver?" to "Denver, CO", "and Kansas City?" to "elsewhere", "what about Chase" to "elsewhere",
            "why" to null, "really" to null, "are you sure" to null, "what about tomorrow" to null, "Tomorrow?" to null, "what about early tomorrow" to null,
            "what about Dave's surgery" to "elsewhere", "what about the Chiefs" to "elsewhere", "what about Austin" to "elsewhere", "what about Charlotte" to "elsewhere", "and in Austin?" to "Austin, TX", "Chicago won last night" to "elsewhere",
        ),
        followUp = true,
    )

    @Test
    fun `an answer to which town is a town, however it is said, and nothing else`() {
        mapOf(
            "Salina" to "Salina, Kansas", "salina." to "Salina, Kansas", "it's Salina" to "Salina, Kansas", "Salina I think" to "Salina, Kansas", "I'm in Salina, Kansas" to "Salina, Kansas", "home" to "Salina, Kansas",
            "lindsborg" to "Lindsborg", "Independence" to "Independence", "independence missouri" to "Independence, Missouri", "Abilene, KS please" to "Abilene, Kansas", "Paris" to "Paris",
            "Lovely day." to null, "Nice." to null, "Okay." to null, "Home" to "Salina, Kansas", "look at that" to null, "Mason, come here" to null, "what time is it" to null, "yes" to null, "" to null,
        ).forEach { (said, place) -> assertEquals(place, Places.reply(said, salina), said) }
    }

    @Test
    fun `the home setting is a town or nothing`() {
        assertEquals("Salina, Kansas", salina.label)
        assertEquals("Kansas City, Kansas", Places.town("Kansas City, KS")?.label)
        listOf("Abilene, Ks" to "Abilene, Kansas", "manhattan ks" to "Manhattan, Kansas", "Washington, DC" to "Washington, District of Columbia", "Independence, MO" to "Independence, Missouri")
            .forEach { (said, town) -> assertEquals(town, Places.town(said)?.label, said) }
        listOf("somewhere nice", "Abilene", "Kansas").forEach { assertNull(Places.town(it), it) }
    }
}
