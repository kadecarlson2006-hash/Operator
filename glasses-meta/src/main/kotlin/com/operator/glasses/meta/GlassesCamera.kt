package com.operator.glasses.meta

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.meta.wearable.dat.camera.Camera
import com.meta.wearable.dat.camera.addCamera
import com.meta.wearable.dat.camera.types.PhotoData
import com.meta.wearable.dat.camera.types.StreamConfiguration
import com.meta.wearable.dat.camera.types.StreamState
import com.meta.wearable.dat.camera.types.VideoQuality
import com.meta.wearable.dat.core.session.DeviceSession
import com.operator.core.camera.CameraRefusal
import com.operator.core.glasses.PhotoResult
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One photograph. The glasses only take one while their video stream runs, so the smallest stream
 * there is gets started, nothing collects its frames, and it is stopped again.
 *
 * The toolkit also has a standalone photo API. It is marked experimental, and neither of Meta's
 * camera samples uses it.
 */
internal object GlassesCamera {
    private const val STREAM_MILLIS = 10_000L
    private const val CAPTURE_MILLIS = 10_000L
    private const val LONGEST_SIDE = 1280
    private const val JPEG_QUALITY = 85

    suspend fun photograph(session: DeviceSession, report: (String) -> Unit): PhotoResult {
        var camera: Camera? = null
        // compressVideo: the toolkit pauses an uncompressed stream while the app is in the background.
        session.addCamera(StreamConfiguration(videoQuality = VideoQuality.LOW, frameRate = 7, compressVideo = true))
            .onSuccess { camera = it }
            .onFailure { error, _ -> report("Camera: ${error.description}") }
        val opened = camera ?: return failed()
        try {
            var started = true
            opened.stream.start().onFailure { error, _ -> started = false; report("Camera stream: ${error.description}") }
            if (!started) return failed()
            withTimeoutOrNull(STREAM_MILLIS) { opened.stream.state.first { it == StreamState.STREAMING } }
                ?: return failed().also { report("The camera did not start") }

            var photo: PhotoData? = null
            withTimeoutOrNull(CAPTURE_MILLIS) {
                opened.stream.capturePhoto()
                    .onSuccess { photo = it }
                    .onFailure { error, _ -> report("Photo: ${error.description}") }
            }
            val taken = photo ?: return failed()
            val jpeg = withContext(Dispatchers.Default) { jpeg(taken) } ?: return failed().also { report("The photo could not be read") }
            return PhotoResult.Taken(jpeg)
        } finally {
            opened.stop()
        }
    }

    private fun failed() = PhotoResult.Refused(CameraRefusal.CAPTURE_FAILED)

    /** Upright, no larger than a model needs, and without whatever else the file carried. */
    private fun jpeg(photo: PhotoData): ByteArray? {
        val turn = Matrix()
        val picture = when (photo) {
            is PhotoData.Bitmap -> photo.bitmap
            is PhotoData.HEIC -> {
                val data = photo.data.duplicate().apply { rewind() }
                val bytes = ByteArray(data.remaining()).also { data.get(it) }
                turn.postRotate(rotation(bytes))
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } ?: return null
        val scale = minOf(1f, LONGEST_SIDE.toFloat() / maxOf(picture.width, picture.height))
        turn.postScale(scale, scale)
        val upright = Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, turn, true)
        return ByteArrayOutputStream().also { upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
    }

    private fun rotation(bytes: ByteArray): Float = runCatching {
        when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)
}
