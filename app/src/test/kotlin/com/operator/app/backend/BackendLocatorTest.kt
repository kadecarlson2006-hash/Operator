package com.operator.app.backend

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class BackendLocatorTest {
    private var saved: String? = null
    private var typed: String? = null
    private val alive = mutableMapOf<String, Reach>()
    private var answering: String? = null
    private var asked = 0
    private var tunnel = true
    private val tried = mutableListOf<String>()

    private fun locator(builtIn: String? = OLD) = BackendLocator(
        builtIn, { saved }, { saved = it }, { tried += it; alive[it] ?: Reach.NOT_FOUND }, { asked++; answering }, { typed }, { typed = it }, { tunnel },
    )

    @Test
    fun `an address that works is used without asking the network`() = runTest {
        alive[OLD] = Reach.CONNECTED
        val locator = locator()
        locator.locate()
        assertEquals(Connection(OLD, Reach.CONNECTED), locator.state.value)
        assertEquals(0, asked)
    }

    @Test
    fun `a computer that moved is found and remembered`() = runTest {
        alive[NEW] = Reach.CONNECTED
        answering = NEW
        locator().locate()
        assertEquals(NEW, saved)
        assertEquals(NEW, locator().address)
    }

    @Test
    fun `an app built with a newer address gets past a stale saved one`() = runTest {
        saved = OLD
        alive[NEW] = Reach.CONNECTED
        val locator = locator(builtIn = NEW)
        locator.locate()
        assertEquals(NEW, locator.address)
        assertEquals(0, asked)
    }

    @Test
    fun `not paired and not there are told apart`() = runTest {
        val locator = locator()
        locator.locate()
        assertEquals(Reach.NOT_FOUND, locator.state.value.reach)
        alive[OLD] = Reach.NOT_PAIRED
        locator.locate()
        assertEquals(Reach.NOT_PAIRED, locator.state.value.reach)
    }

    @Test
    fun `a typed address outlives one missed answer, and is used again once it works`() = runTest {
        val locator = locator()
        locator.use("100.101.102.103")
        alive[NEW] = Reach.CONNECTED
        answering = NEW
        locator.locate()
        assertEquals("found at home in the meantime, and the typed one still shown as typed", NEW to AWAY, locator.address to locator.state.value.typed)
        alive.clear(); answering = null
        alive[AWAY] = Reach.CONNECTED
        locator.locate()
        assertEquals(Connection(AWAY, Reach.CONNECTED, AWAY), locator.state.value)
        alive[NEW] = Reach.CONNECTED
        locator.locate()
        assertEquals("the typed one is tried first", AWAY, locator.address)
        assertEquals("and after a restart", AWAY, locator().address)
        locator.use("")
        assertEquals(listOf(null, null, OLD), listOf(typed, saved, locator.address))
    }

    @Test
    fun `an address can be typed the way people write one`() {
        val locator = locator()
        assertTrue(locator.use(" 192.168.1.20 "))
        assertEquals("http://192.168.1.20:8080", typed)
        assertFalse(locator.use("my computer"))
        assertFalse(locator.use("ftp://x"))
        assertEquals("http://192.168.1.20:8080", locator.address)
        assertTrue(locator.use(""))
        assertEquals(OLD, locator.address)
        assertEquals("http://10.0.0.2:9000", BackendLocator.normalize("10.0.0.2:9000/"))
        assertEquals("https://operator.example", BackendLocator.normalize("https://operator.example"))
        listOf("desk.tail1234.ts.net", "Desk.tail1234.ts.net/", "http://desk.tail1234.ts.net:8080", TAILNET).forEach { assertEquals(it, TAILNET, BackendLocator.normalize(it)) }
        assertNull(BackendLocator.normalize("http://"))
    }

    @Test
    fun `what was typed is tried before anything else, and home still works without it`() = runTest {
        typed = TAILNET; saved = NEW
        alive[TAILNET] = Reach.CONNECTED; alive[NEW] = Reach.CONNECTED; alive[OLD] = Reach.CONNECTED
        val locator = locator()
        locator.locate()
        assertEquals(listOf(TAILNET), tried); assertEquals(TAILNET, locator.address)
        alive -= TAILNET; tried.clear()
        locator.locate()
        assertEquals("then the one found last", listOf(TAILNET, NEW), tried); assertEquals(NEW, locator.address)
        assertEquals("and it is kept for next time", TAILNET, typed)
    }

    @Test
    fun `it is said that Tailscale is off only when that may be why`() = runTest {
        suspend fun off(address: String?, up: Boolean): Boolean { typed = address; tunnel = up; return locator().run { locate(); assertEquals(Reach.NOT_FOUND, state.value.reach); state.value.tunnelOff } }
        assertTrue(off(TAILNET, up = false)); assertTrue(off(AWAY, up = false))
        assertFalse(off(TAILNET, up = true)); assertFalse(off(OLD, up = false)); assertFalse(off(null, up = false))
        assertFalse("an ordinary address", BackendLocator.isTunnel("http://100.20.1.1:8080"))
        typed = TAILNET; alive[OLD] = Reach.CONNECTED
        assertFalse("found at home", locator().run { locate(); state.value.tunnelOff })
    }

    private companion object {
        const val TAILNET = "https://desk.tail1234.ts.net"
        const val AWAY = "http://100.101.102.103:8080"
        const val OLD = "http://192.168.1.5:8080"
        const val NEW = "http://192.168.1.9:8080"
    }
}
