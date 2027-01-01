package com.operator.core.tts

import kotlin.test.Test
import kotlin.test.assertEquals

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
    ).forEach { (written, spoken) ->
        assertEquals(spoken, SpeakableText.clean(written))
        assertEquals(spoken, SpeakableText.clean(spoken))
    }
}
