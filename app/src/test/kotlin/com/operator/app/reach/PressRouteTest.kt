package com.operator.app.reach

import com.operator.app.reach.PressRoute.To
import org.junit.Assert.assertEquals
import org.junit.Test

class PressRouteTest {
    private val route = PressRoute()
    private fun down(music: Boolean, key: Int = 79, repeat: Boolean = false) = route.of(key, up = false, repeat = repeat, cancelled = false, music = music)
    private fun up(music: Boolean, key: Int = 79, cancelled: Boolean = false) = route.of(key, up = true, repeat = false, cancelled = cancelled, music = music)

    @Test
    fun `the end of a press that paused the music is the music's too`() {
        assertEquals(To.MUSIC, down(music = true))
        assertEquals("held", To.MUSIC, down(music = false, repeat = true))
        assertEquals("it is quiet by now", To.MUSIC, up(music = false))
        assertEquals(To.OPERATOR to To.OPERATOR, down(music = false) to up(music = false))
    }

    @Test
    fun `an end that was lost does not take the next press with it`() {
        down(music = true)
        assertEquals(To.OPERATOR to To.OPERATOR, down(music = false) to up(music = false))
    }

    @Test
    fun `a press the system took back is nobody's`() {
        down(music = false)
        assertEquals(To.NOBODY, up(music = false, cancelled = true))
    }
}
