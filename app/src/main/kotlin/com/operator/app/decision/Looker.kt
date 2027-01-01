package com.operator.app.decision

import com.operator.app.backend.DecideResponse
import com.operator.app.backend.OperatorBackend
import com.operator.core.camera.CameraContextPolicy
import com.operator.core.camera.CameraRefusal
import com.operator.core.camera.LookQuestion
import com.operator.core.camera.LookRequest
import com.operator.core.camera.LookTrigger
import com.operator.core.camera.VisionConstraints
import com.operator.core.glasses.GlassesProvider
import com.operator.core.glasses.PhotoResult
import com.operator.core.model.OperatorMode
import com.operator.core.decision.ResponseCategory

/**
 * "Operator, what am I looking at?"
 *
 * Only ever reached by a question put to Operator by name. There is no other way to the camera
 * (ADR-048).
 */
class Looker(
    private val glasses: GlassesProvider,
    private val backend: OperatorBackend,
    private val policy: CameraContextPolicy = CameraContextPolicy(),
) {
    /** The answer, or null when the question is not about something in view. */
    suspend fun answer(question: String, mode: OperatorMode, muted: Boolean): DecideResponse? {
        if (!LookQuestion.judge(question)) return null
        if (VisionConstraints.asksWho(question)) return say(VisionConstraints.WILL_NOT_IDENTIFY, "WILL_NOT_IDENTIFY")
        // Permission and glasses are asked of the glasses themselves, when the picture is taken.
        val refused = policy.gate(LookRequest(LookTrigger.USER_REQUEST, mode, muted, cameraPermissionGranted = true, glassesReady = true))
        if (refused == CameraRefusal.MUTED || refused == CameraRefusal.MODE_OFF) return DecideResponse(reasonCode = refused)
        if (refused != null) return say(excuse(refused), refused)
        policy.recordLook()
        return when (val photo = glasses.takePhoto()) {
            is PhotoResult.Refused -> say(excuse(photo.reason), photo.reason)
            is PhotoResult.Taken -> {
                val seen = backend.look(question, photo.image, photo.mimeType)
                say(seen.text, "LOOKED").copy(modelCalled = true, model = seen.model, modelMillis = seen.latencyMillis, latencyMillis = seen.latencyMillis, searched = true, liveSource = "glasses camera")
            }
        }
    }

    private fun say(text: String, reason: String) =
        DecideResponse(shouldSpeak = true, category = ResponseCategory.DIRECT_REQUEST.name, reasonCode = reason, response = text, confidence = 1f, relevance = 1f)

    private fun excuse(reason: String): String = when (reason) {
        CameraRefusal.NO_PERMISSION -> "I'm not allowed to use the camera yet. Allow it in the app first."
        CameraRefusal.TOO_SOON -> "Give me a few seconds before I look again."
        CameraRefusal.BUDGET -> "I've looked a lot in the last few minutes. Try again shortly."
        CameraRefusal.CAPTURE_FAILED -> "The glasses didn't give me a picture. Try again."
        else -> "I can't reach the camera on your glasses."
    }
}
