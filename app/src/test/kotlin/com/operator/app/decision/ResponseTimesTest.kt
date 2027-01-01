package com.operator.app.decision

import com.operator.app.decision.ResponseTimes.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResponseTimesTest {
    private var now = 0L
    private val times = ResponseTimes { now }

    private fun answer(chime: Long, first: Long, kind: Kind = Kind.PLAIN, continues: Boolean = false): String? {
        val ended = now
        now = ended + chime; times.heard(ended, continues)
        now = ended + first
        return times.spoke(kind).also { now += 60_000 }
    }

    @Test
    fun `waits are counted from the last word, and each kind apart`() {
        assertEquals("chime 900 ms · first word 2000 ms · not searched: 80% within 2000 ms of 1", answer(900, 2_000))
        (1..8L).forEach { answer(500, it * 100) }
        assertEquals("chime 500 ms · first word 900 ms · not searched: 80% within 800 ms of 10", answer(500, 900))
        assertEquals("chime 500 ms · first word 4000 ms · searched: 80% within 4000 ms of 1", answer(500, 4_000, Kind.SEARCHED))
    }

    @Test
    fun `what cannot be told apart is not counted`() {
        assertNull("nothing was asked", times.spoke(Kind.PLAIN))
        times.heard(now, continues = false); now += 1_000
        times.heard(now, continues = false); now += 1_000
        assertNull("two questions at once", times.spoke(Kind.PLAIN))
        now += 60_000
        times.heard(now, continues = false); times.dropped()
        assertNull("never mind", times.spoke(Kind.PLAIN))
        times.heard(now, continues = false)
        now += 1_000
        times.heard(now, continues = true); now += 700
        assertEquals("chime 0 ms · first word 700 ms · not searched: 80% within 700 ms of 1", times.spoke(Kind.PLAIN))
    }
}
