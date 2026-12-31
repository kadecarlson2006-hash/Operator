package com.operator.core.audio

/**
 * Which microphone and speaker to use when the user has not picked any.
 *
 * With the glasses on, "system default" is the phone in a pocket. So the glasses are used whenever
 * they are connected, recognised by name; any other headset is left to be chosen, because a car or
 * a speaker across the room is not where someone expects to be overheard.
 */
object HeadsetChoice {
    private val GLASSES_NAMES = Regex("""\b(rb meta|ray-?ban|oakley meta|meta glasses)\b""", RegexOption.IGNORE_CASE)

    fun isGlasses(route: AudioRoute): Boolean = GLASSES_NAMES.containsMatchIn(route.name)

    /** The user's own choice wins; then the glasses; then whatever the platform uses. */
    fun resolve(chosen: RouteSelection, inputs: List<AudioRoute>, outputs: List<AudioRoute>): RouteSelection {
        if (chosen != RouteSelection.Default) return chosen
        // Both ends over the one communication link: the microphone needs it, and while it is up the
        // ordinary music route is not available.
        val microphone = inputs.firstOrNull { it.usesCommunicationLink && isGlasses(it) } ?: return chosen
        val speaker = outputs.firstOrNull { it.kind == microphone.kind && it.sameDevice(microphone) } ?: return chosen
        return RouteSelection(microphone, speaker)
    }

    private fun AudioRoute.sameDevice(other: AudioRoute): Boolean =
        if (!address.isNullOrBlank() && !other.address.isNullOrBlank()) address == other.address else name == other.name

    /** Stays the same while the same device is in use, although the platform renumbers it. */
    fun identity(selection: RouteSelection): String =
        listOf(selection.input, selection.output).joinToString("|") { r -> r?.let { "${it.kind}:${it.address ?: it.name}" } ?: "default" }
}
