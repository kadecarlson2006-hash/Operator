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
import com.operator.app.backend.BackendException
import com.operator.core.transcription.Speaker
import com.operator.core.transcription.TranscriptEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * "Operator, what am I looking at?"
 *
 * Only ever reached by a question put to Operator by name. There is no other way to the camera
 * (ADR-048).
 */
class Looker(
    private val glasses: GlassesProvider,
    private val backend: OperatorBackend,
    private val scope: CoroutineScope,
    private val policy: CameraContextPolicy = CameraContextPolicy(),
    private val onPhoto: () -> Unit = {},
) {
    /** One photograph, kept for a few seconds in case the question turns out not to be finished. */
    private class Shot(val question: String, val photo: Deferred<PhotoResult>)
    private var shot: Shot? = null

    /** The question last answered and what was said, without the picture. */
    private var answered: Pair<String, DecideResponse>? = null

    /** The answer, or null when the question is not about something in view. [continues] adds to the one before. */
    suspend fun answer(question: String, mode: OperatorMode, muted: Boolean, continues: Boolean = false): DecideResponse? {
        // The rest of a question that has its answer: that answer, and no second picture.
        answered?.takeIf { continues && letters(question).startsWith(letters(it.first)) }?.let { return it.second }
        // "What is this" ... "on the table" is one question, and one photograph.
        val taken = shot?.takeIf { continues && letters(question).startsWith(letters(it.question)) }
        if (!LookQuestion.judge(question) && (taken == null || !SAYS_WHERE.containsMatchIn(question))) return null
        if (VisionConstraints.asksWho(question)) return say(VisionConstraints.WILL_NOT_IDENTIFY, "WILL_NOT_IDENTIFY")
        // Permission and glasses are asked of the glasses themselves, when the picture is taken.
        val refused = policy.gate(LookRequest(LookTrigger.USER_REQUEST, mode, muted, cameraPermissionGranted = true, glassesReady = true))
        if (refused == CameraRefusal.MUTED || refused == CameraRefusal.MODE_OFF) return DecideResponse(reasonCode = refused)
        if (refused != null && taken == null) return say(excuse(refused), refused)
        return try {
            withTimeoutOrNull(TOTAL_MILLIS) {
                if (taken == null && !backend.canLook()) say("Looking isn't set up on your computer yet.", "NO_VISION_MODEL") else look(question, taken ?: take(question))
            }
        } catch (e: BackendException) {
            if (!e.extrasSpent) throw e
            say("I can't look at anything else today, to stay inside your spending limit. I can still answer questions.", "NO_LOOKING_LEFT")
        } ?: say("That took too long to look at. Try again.", "TOOK_TOO_LONG").also { stop() }
    }

    /** Stops a photograph being taken, and lets go of one that was. */
    fun stop() {
        shot?.photo?.cancel()
        shot = null
        answered = null
    }

    /** In a scope of its own, so that finishing the question does not take a second one. */
    private fun take(question: String): Shot {
        stop()
        val next = Shot(question, scope.async {
            // Counted once there is a picture: failing to take one should not use up the next try.
            glasses.takePhoto().also { if (it is PhotoResult.Taken) { policy.recordLook(); onPhoto() } }
        })
        shot = next
        scope.launch {
            next.photo.join()
            delay(KEPT_MILLIS)
            if (shot === next) shot = null
        }
        return next
    }

    private fun remember(question: String, said: DecideResponse) {
        val now = question to said
        answered = now
        scope.launch {
            delay(KEPT_MILLIS)
            if (answered === now) answered = null
        }
    }

    private suspend fun look(question: String, shot: Shot): DecideResponse {
        return when (val photo = shot.photo.await()) {
            is PhotoResult.Refused -> say(excuse(photo.reason), photo.reason)
            is PhotoResult.Taken -> {
                val seen = try {
                    backend.look(question, photo.image, photo.mimeType)
                } catch (e: BackendException) {
                    // These have words of their own.
                    if (e.spent || e.unreachable || e.extrasSpent) throw e
                    policy.lastLookFailed()
                    if (this.shot === shot) this.shot = null
                    return say("I took a picture but couldn't make it out. If that keeps happening, update the app and the computer together.", "LOOK_FAILED")
                }
                // Answered, so there is nothing left to finish and the picture can go.
                if (this.shot === shot) this.shot = null
                say(VisionConstraints.review(seen.text), LOOKED).copy(modelCalled = true, model = seen.model, modelMillis = seen.latencyMillis, latencyMillis = seen.latencyMillis, searched = true, liveSource = "glasses camera").also { remember(question, it) }
            }
        }
    }

    private fun excuse(reason: String): String = when (reason) {
        CameraRefusal.NO_PERMISSION -> "I'm not allowed to use the camera yet. Allow it in the app first."
        CameraRefusal.TOO_SOON -> "Give me a few seconds before I look again."
        CameraRefusal.BUDGET -> "I've looked a lot in the last few minutes. Try again shortly."
        CameraRefusal.CAPTURE_FAILED -> "The glasses didn't give me a picture. Try again."
        else -> "I can't reach the camera on your glasses."
    }

    companion object {
        /**
         * "And what's that next to it?" after a look, without the name. It may not take a picture, and
         * the model that would answer it cannot see, so the way to ask is said instead.
         */
        fun askByName(question: String, said: List<TranscriptEntry>, byEar: Boolean = false): DecideResponse? =
            // The phone thought it heard the name, and the words do not show it. Not enough for a picture.
            if (byEar && LookQuestion.judge(question)) {
                say("If you want me to look, say my name again.", "NAME_NEEDED")
            } else if (said.lastOrNull { it.speaker == Speaker.OPERATOR }?.text == PLACEHOLDER && (LookQuestion.judge(question) || POINTS.containsMatchIn(question))) {
                say("I'd have to look again. Say my name when you ask.", "NAME_NEEDED")
            } else {
                null
            }

        private fun say(text: String, reason: String) =
            DecideResponse(shouldSpeak = true, category = ResponseCategory.DIRECT_REQUEST.name, reasonCode = reason, response = text, confidence = 1f, relevance = 1f)

        private fun letters(text: String) = text.lowercase().filter(Char::isLetterOrDigit)

        private val POINTS = Regex("""\b(this|that|these|those)\b""", RegexOption.IGNORE_CASE)
        private val SAYS_WHERE = Regex("""\b(on|in|by|next to|under|near|behind|beside|over|above|at) (the|my|your|this|that)\b""", RegexOption.IGNORE_CASE)
        private const val KEPT_MILLIS = 6_000L
        const val LOOKED = "LOOKED"
        const val PLACEHOLDER = "(Said what the glasses camera saw.)"
        /** Camera, photograph and answer together. How long the glasses really take is UNKNOWN TO VERIFY. */
        private const val TOTAL_MILLIS = 20_000L
    }
}
