package com.operator.core.glasses

/** A photograph in memory. It is sent once and dropped: never written anywhere (ADR-049). */
sealed interface PhotoResult {
    class Taken(val image: ByteArray, val mimeType: String = "image/jpeg") : PhotoResult

    /** [reason] is a [com.operator.core.camera.CameraRefusal]. */
    data class Refused(val reason: String) : PhotoResult
}
