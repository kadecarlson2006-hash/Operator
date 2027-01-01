package com.operator.core.tts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeakableTextTest {

    @Test
    fun `the first live weather answer loses its citation`() {
        // Verbatim from the first live run, apart from the encoding the console mangled.
        val live = "In Salina, Kansas, today—Friday, September 25—expect showers, then a chance of " +
            "thunderstorms, with a high near 79°F. " +
            "([forecast.weather.gov](https://forecast.weather.gov/zipcity.php?inputstring=Salina%2CKS))"
        assertEquals(
            "In Salina, Kansas, today—Friday, September 25—expect showers, then a chance of " +
                "thunderstorms, with a high near 79 degrees.",
            SpeakableText.clean(live),
        )
    }

    @Test
    fun `several sources in one group all go`() {
        assertEquals(
            "Myles Garrett wears 95.",
            SpeakableText.clean("Myles Garrett wears 95 ([espn.com](https://espn.com/x), [nfl.com](https://nfl.com/y))."),
        )
    }

    @Test
    fun `an inline link keeps its words`() {
        assertEquals("According to ESPN he is out.", SpeakableText.clean("According to [ESPN](https://espn.com/a) he is out."))
    }

    @Test
    fun `bare urls are not read out`() {
        assertEquals("Details are online.", SpeakableText.clean("Details are online (https://example.com/a?b=c)."))
    }

    @Test
    fun `urls with parentheses inside are removed whole`() {
        assertEquals("It rained.", SpeakableText.clean("It rained ([wiki](https://en.wikipedia.org/wiki/Rain_(weather)))."))
    }

    @Test
    fun `ordinary text is untouched`() {
        val plain = "Sixty-eight and clear (for now), then rain."
        assertEquals(plain, SpeakableText.clean(plain))
    }

    @Test
    fun `bold marks are not read aloud`() {
        // Live, a searched answer bolded its date and place.
        assertEquals(
            "ESPN reported on September 8, 2026, that he would not travel to Melbourne, Australia.",
            SpeakableText.clean("ESPN reported on **September 8, 2026**, that he would not travel to __Melbourne, Australia__."),
        )
    }

    @Test
    fun `an answer that was only a link is kept rather than silenced`() {
        assertEquals("([a.com](https://a.com))", SpeakableText.clean("([a.com](https://a.com))"))
    }

    @Test
    fun `marks made for a screen are not read aloud`() = mapOf(
        "It was *really* close." to "It was really close.", "The _Times_ says so [1]." to "The Times says so.", "He is out [2, 3], they say【4†source】." to "He is out, they say.",
        "Run `git pull` first." to "Run git pull first.", "4 * 5 is 20" to "4 * 5 is 20", "snake_case_name" to "snake_case_name", "Nice one \uD83D\uDE00." to "Nice one.",
        "You need:\n- eggs\n- milk\n- flour" to "You need: eggs, milk, flour.", "1. Open it.\n2. Close it." to "Open it. Close it.", "## Weather\nDry all day." to "Weather. Dry all day.",
    ).forEach { (written, spoken) -> assertEquals(spoken, SpeakableText.clean(written)) }

    @Test
    fun `symbols become words, once`() = mapOf(
        "High of 79°F, low of -5°." to "High of 79 degrees, low of minus 5 degrees.", "About 20°C." to "About 20 degrees Celsius.", "From 3.75%-4.00%." to "From 3.75 percent to 4.00 percent.",
        "It costs \$12.50." to "It costs 12 dollars and 50 cents.", "Only \$1." to "Only 1 dollar.", "\$3.5 million" to "3.5 million dollars", "\$2B" to "2 billion dollars", "\$0.99" to "99 cents",
        "a \$5 bill" to "a 5 dollar bill", "\$1,200.00 a month" to "1,200 dollars a month", "They won 27-7." to "They won 27-7.",
        "\$3.50-\$4.00" to "3 dollars and 50 cents to 4 dollars", "It costs \$5-\$10." to "It costs 5 to 10 dollars.", "\$5–10 million" to "5 to 10 million dollars", "\$500-\$1 million" to "500 dollars to 1 million dollars",
        "Highs of 70°-75°." to "Highs of 70 degrees to 75 degrees.", "Highs of 70-75°F." to "Highs of 70 to 75 degrees.", "From 1° to -1°C" to "From 1 degree to minus 1 degree Celsius", "21°" to "21 degrees",
        "\$1.50" to "1 dollar and 50 cents", "\$1.00" to "1 dollar", "\$1.01" to "1 dollar and 1 cent", "\$5 bills" to "5 dollar bills", "\$.99" to "99 cents", "50¢" to "50 cents", "€5 or £10.50" to "5 euros or 10 pounds and 50 pence",
        "It is \$5, they say." to "It is 5 dollars, they say.", "a \$5-a-day plan" to "a 5 dollar-a-day plan",
        "Gas is \$3.19 - 10 cents less than last week." to "Gas is 3 dollars and 19 cents - 10 cents less than last week.", "Tickets are \$20 - 5 left." to "Tickets are 20 dollars - 5 left.", "\$1.5-\$2 million" to "1.5 to 2 million dollars",
        "\$1.00 million" to "1 million dollars", "€5,50" to "5 euros and 50 cents", "US\$5" to "5 dollars", "a 5-10% chance" to "a 5 to 10 percent chance", "5 - 10%" to "5 to 10 percent",
        "It is 5° - 3 degrees colder than Monday." to "It is 5 degrees - 3 degrees colder than Monday.", "5 percent - 3 percent less" to "5 percent - 3 percent less", "40 degrees - 8 degrees above average" to "40 degrees - 8 degrees above average", "30 degrees - 35 degrees below zero" to "30 degrees to 35 degrees below zero",
        "\$5/month" to "5 dollars per month", "\$5 to \$10 million" to "5 to 10 million dollars", "75°F—20% chance" to "75 degrees—20 percent chance", "\$20-5 left" to "20 dollars, 5 left",
        "It was \$3-2 at the half." to "It was 3 dollars, 2 at the half.", "a \$0.50 tip" to "a 50 cent tip", "\$500 to \$1 million" to "500 dollars to 1 million dollars", "20%-30%" to "20 percent to 30 percent",
        "a \$3.50 tip" to "a 3 dollar and 50 cent tip", "High of 75° — 20% chance of rain." to "High of 75 degrees — 20 percent chance of rain.", "75° - 20% chance" to "75 degrees - 20 percent chance", "\$5 - \$10" to "5 to 10 dollars", "\$5 million-\$6 million" to "5 million dollars to 6 million dollars",
    ).forEach { (written, spoken) ->
        assertEquals(spoken, SpeakableText.clean(written))
        assertEquals(spoken, SpeakableText.clean(spoken))
    }

    @Test
    fun `a dash between two things is not a range`() {
        assertEquals("High 45, low 15 - 60 percent chance of snow.", SpeakableText.clean("High 45, low 15 - 60% chance of snow."))
        assertEquals("5 to 10 percent", SpeakableText.clean("5-10%"))
        listOf("It is $5-7pm.", "About $20-30 minutes.").forEach { assertTrue(" to " !in SpeakableText.clean(it), it) }
    }
}
