package com.operator.backend.weather

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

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

    @Test
    fun `what is not a place is never taken for one`() = check(
        listOf(
            "do I need a jacket for Sarah's funeral", "what's the weather forecast for Dave's chemo appointment", "weather near me",
            "will it rain at noon", "will it rain in two hours", "will it snow for Christmas",
            "what's the weather today", "weather for the weekend", "will it rain in an hour", "is it going to rain on my daughter's game tonight",
        ).associateWith { null },
    )

    @Test
    fun `a town is found wherever it is in the sentence`() = check(
        mapOf(
            "what's the weather in Salina today" to "Salina, KS", "what's the forecast for the weekend in Denver" to "Denver, CO",
            "the weather for tomorrow in Kansas City" to "Kansas City, MO", "for Friday in Wichita" to "Wichita, KS",
            "forecast for St. Louis" to "St. Louis, MO", "forecast for Saint Louis tomorrow" to "St. Louis, MO",
            "is it raining in Winston-Salem?" to "Winston-Salem, NC", "weather in Lee's Summit" to "Lee's Summit, MO",
            "weather in New York" to "New York City, NY", "how's the weather in salina" to "Salina, KS",
        ),
    )

    @Test
    fun `the state said decides, and then the town nearby, unless another is far larger`() {
        check(
            mapOf(
                "weather in Salina Utah" to "Salina, UT", "weather in Abilene, TX" to "Abilene, TX", "weather in Abilene Texas tonight" to "Abilene, TX",
                "weather in Abilene" to "Abilene, KS", "weather in Manhattan" to "Manhattan, KS", "weather in Minneapolis" to "Minneapolis, MN",
                "weather in Austin" to "Austin, TX", "weather in Charleston West Virginia" to "Charleston, WV",
            ),
        )
        check(mapOf("weather in Abilene" to "Abilene, TX", "weather in Manhattan" to "Manhattan, NY"), near = null)
    }

    private fun home(name: String) = assertNotNull(Places.town(name), name)

    @Test
    fun `a famous city is not a village near home, whichever home that is`() {
        fun all(vararg cases: Pair<String, String>) = cases.associate { (name, town) -> "weather in $name" to town }
        check(all("Miami" to "Miami, FL", "miami" to "Miami, FL", "Savannah" to "Savannah, GA", "Juneau" to "Juneau, AK"))
        check(all("Phoenix" to "Phoenix, AZ", "Miami" to "Miami, FL", "Springfield, Illinois" to "Springfield, IL"), home("Chicago, IL"))
        check(
            all("Baltimore" to "Baltimore, MD", "Portland" to "Portland, OR", "Anchorage" to "Anchorage, AK", "Reno" to "Reno, NV", "Dublin" to "Dublin, OH",
                "London" to "elsewhere", "Cairo" to "elsewhere", "Berlin" to "elsewhere", "Toronto" to "elsewhere", "Lima" to "elsewhere"),
            home("Columbus, Ohio"),
        )
        check(all("Paris" to "elsewhere", "Athens" to "elsewhere"), home("Dallas, TX"))
        check(all("London" to "elsewhere"), home("Los Angeles, CA"))
        check(all("Vancouver" to "Vancouver, WA"), home("Portland, OR"))
    }

    @Test
    fun `countries and cities abroad are not small towns`() = check(
        listOf("Nice", "Belfast", "Geneva", "Florence", "Venice", "Vancouver", "Jordan", "Lebanon", "Cuba", "Peru", "Panama", "the UK", "the Bay Area", "Jackson Hole")
            .associate { "weather in $it" to "elsewhere" },
    )

    @Test
    fun `part of a longer name, or a word, is not the town`() = check(
        mapOf(
            "is it going to rain at Victory Field" to null, "will it rain at Union Station" to null,
            "is it too hot for reading outside" to "here", "do I need a jacket for Jackson" to "elsewhere",
            "is the weather in Miami OK" to "elsewhere", "is the weather in Miami, OK bad" to "Miami, OK",
        ),
    )

    @Test
    fun `with its state any town can be meant`() = check(
        listOf("Independence, Missouri" to "MO", "Normal, Illinois" to "IL", "Surprise, Arizona" to "AZ", "Ontario, California" to "CA", "Nevada, Missouri" to "MO", "Lebanon, Kansas" to "elsewhere")
            .associate { (said, state) -> "weather in $said" to if (state == "elsewhere") state else said.substringBefore(',') + ", " + state } +
            mapOf("the weather in the Kansas City area" to "Kansas City, MO"),
    )

    @Test
    fun `here is here`() = check(
        listOf("is it raining here", "is it cold outside", "what's the weather at home", "is it going to rain in my area").associateWith { "here" },
    )

    @Test
    fun `somewhere this has no forecast for is not swapped for a town of the same name`() = check(
        listOf("Paris", "London", "Rome", "Dublin", "Paris, France", "west virginia", "Kansas", "Tulum", "Denver, Kansas").associate { "weather in $it" to "elsewhere" },
    )

    @Test
    fun `a follow-up may be only the place`() = check(
        mapOf(
            "and Kansas City?" to "Kansas City, MO", "what about Denver tomorrow" to "Denver, CO", "Denver?" to "Denver, CO",
            "what about the Chiefs" to null, "why" to null, "really" to null, "are you sure" to null, "what about tomorrow" to null,
            "what about Dave's surgery" to null, "Chicago won last night" to null, "what about early tomorrow" to null,
        ),
        followUp = true,
    )

    @Test
    fun `the home setting is a town or nothing`() {
        assertEquals("Salina, Kansas", salina.label)
        assertEquals("Kansas City, Kansas", Places.town("Kansas City, KS")?.label)
        listOf("Abilene, Ks" to "Abilene, Kansas", "manhattan ks" to "Manhattan, Kansas", "Washington, DC" to "Washington, District of Columbia", "Independence, MO" to "Independence, Missouri")
            .forEach { (said, town) -> assertEquals(town, Places.town(said)?.label, said) }
        listOf("somewhere nice", "Abilene", "Kansas").forEach { assertNull(Places.town(it), it) }
    }
}
