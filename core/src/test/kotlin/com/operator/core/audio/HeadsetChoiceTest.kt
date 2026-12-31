package com.operator.core.audio

import kotlin.test.Test
import kotlin.test.assertEquals

class HeadsetChoiceTest {
    private fun route(id: Int, name: String, kind: AudioRouteKind, address: String? = null) =
        AudioRoute(id, name, kind, isSource = true, isSink = true, address = address)

    private val phoneMic = route(1, "SM-S948U1", AudioRouteKind.BUILTIN_MIC)
    private val glasses = route(7, "RB Meta 01T8", AudioRouteKind.BLUETOOTH_SCO, "AA:BB")
    private val glassesMusic = route(8, "RB Meta 01T8", AudioRouteKind.BLUETOOTH_A2DP, "AA:BB")
    private val car = route(9, "Uconnect", AudioRouteKind.BLUETOOTH_SCO, "CC:DD")

    @Test
    fun `the glasses are used whenever they are there`() {
        assertEquals(
            RouteSelection(glasses, glasses),
            HeadsetChoice.resolve(RouteSelection.Default, listOf(phoneMic, car, glasses), listOf(glassesMusic, car, glasses)),
        )
    }

    @Test
    fun `without them it is the phone, not whatever else is connected`() {
        assertEquals(RouteSelection.Default, HeadsetChoice.resolve(RouteSelection.Default, listOf(phoneMic, car), listOf(car)))
    }

    @Test
    fun `a choice made by hand wins`() {
        val chosen = RouteSelection(car, car)
        assertEquals(chosen, HeadsetChoice.resolve(chosen, listOf(phoneMic, car, glasses), listOf(car, glasses)))
    }

    @Test
    fun `the same glasses under a new number are the same`() {
        assertEquals(
            HeadsetChoice.identity(RouteSelection(glasses, glasses)),
            HeadsetChoice.identity(RouteSelection(glasses.copy(id = 40), glasses.copy(id = 41))),
        )
    }
}
