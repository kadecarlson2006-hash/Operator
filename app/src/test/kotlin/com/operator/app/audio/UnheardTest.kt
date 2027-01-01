package com.operator.app.audio

import com.operator.app.backend.BackendException
import com.operator.core.wake.Admission
import org.junit.Assert.assertEquals
import org.junit.Test

class UnheardTest {
    private var now = 0L
    private val heard = mutableListOf<String>()
    private val cues = object : Cues {
        override fun attention() = Unit
        override fun working() = Unit
        override fun failed() { heard += "failed" }
        override fun spent() { heard += "spent" }
        override fun savingMoney() { heard += "saving" }
    }
    private val spent = BackendException("x", spent = true)
    private val broken = BackendException("x")

    private fun said(block: () -> Unit): List<String> { heard.clear(); block(); return heard.toList() }

    @Test
    fun `talk in the room never costs the next question its answer`() {
        val u = Unheard(cues, { now }, spotsName = { true })
        assertEquals(listOf("saving"), said { repeat(3) { u.report(spent, Admission.OVERHEARD); now += 60_000 } })
        assertEquals(listOf("spent"), said { repeat(2) { u.report(spent, Admission.SEND_NAMED) } })
        assertEquals(listOf("failed"), said { u.report(broken, Admission.SEND_NAMED) })
        now += 15_000
        assertEquals(listOf("spent"), said { u.report(spent, Admission.SEND_NAMED) })
        assertEquals(emptyList<String>(), said { u.report(broken, Admission.OVERHEARD) })
    }

    @Test
    fun `a clip only checked for the name says nothing, and a missing computer is mentioned on any phone`() {
        val gone = BackendException("x", unreachable = true)
        assertEquals(emptyList<String>(), said { Unheard(cues, { now }, spotsName = { true }).apply { report(spent, Admission.NAME_CHECK); report(gone, Admission.NAME_CHECK) } })
        val u = Unheard(cues, { now }, spotsName = { false })
        assertEquals(listOf("failed"), said { repeat(5) { u.report(gone, Admission.SEND); now += 60_000 } })
    }

    @Test
    fun `a phone that cannot tell its name does not repeat itself at everything said`() {
        val u = Unheard(cues, { now }, spotsName = { false })
        assertEquals(listOf("spent"), said { repeat(5) { u.report(spent, Admission.SEND); u.report(broken, Admission.SEND); now += 60_000 } })
    }
}
