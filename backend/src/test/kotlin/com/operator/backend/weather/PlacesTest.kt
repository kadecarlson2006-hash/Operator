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
        Whereabouts.Unsaid -> null
    }

    private fun check(cases: Map<String, String?>, near: Town? = salina, followUp: Boolean = false) =
        assertEquals(cases, cases.mapValues { (said, _) -> find(said, near, followUp) })

    @Test
    fun `what is not a place is never taken for one`() = check(
        listOf(
            "do I need a jacket for Sarah's funeral", "what's the weather forecast for Dave's chemo appointment", "weather near me",
            "what's the weather at home", "will it rain at noon", "will it rain in two hours", "will it snow for Christmas",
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
                "weather in Abilene" to "Abilene, KS", "weather in Manhattan" to "Manhattan, KS", "weather in Minneapolis" to "Minneapolis, KS",
                "weather in Austin" to "Austin, TX", "weather in Charleston West Virginia" to "Charleston, WV",
            ),
        )
        check(mapOf("weather in Abilene" to "Abilene, TX", "weather in Manhattan" to "Manhattan, NY"), near = null)
    }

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
        assertNull(Places.town("somewhere nice"))
    }
}
