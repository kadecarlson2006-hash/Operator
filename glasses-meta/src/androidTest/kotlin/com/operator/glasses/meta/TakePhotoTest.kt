package com.operator.glasses.meta

import android.Manifest
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.meta.wearable.dat.core.types.Permission
import com.meta.wearable.dat.core.types.PermissionStatus
import com.meta.wearable.dat.mockdevice.MockDeviceKit
import com.meta.wearable.dat.mockdevice.api.GlassesModel
import com.operator.core.camera.CameraRefusal
import com.operator.core.glasses.GlassesSessionState
import com.operator.core.glasses.GlassesState
import com.operator.core.glasses.PhotoResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Against Meta's simulated glasses: everything except the real radio and lens. */
@RunWith(AndroidJUnit4::class)
class TakePhotoTest {
    @get:Rule
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.BLUETOOTH_CONNECT)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    private val kit = MockDeviceKit.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @After
    fun tearDown() {
        kit.disable()
        scope.cancel()
    }

    private fun asset(name: String): Uri {
        val file = File(context.cacheDir, name)
        InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { from -> file.outputStream().use { from.copyTo(it) } }
        return Uri.fromFile(file)
    }

    private suspend fun MetaGlassesManager.waitFor(what: String, condition: (GlassesState) -> Boolean) {
        val met = withTimeoutOrNull(15_000) { state.first(condition) } != null
        assertTrue("No $what: ${state.value.copy(capabilities = emptyList())}", met)
    }

    @Test
    fun aPhotoComesBackAndTheCameraIsOffAgain() = runBlocking {
        kit.enable()
        kit.permissions.set(Permission.CAMERA, PermissionStatus.Granted)
        val glasses = kit.pairGlasses(GlassesModel.RAYBAN_META).getOrThrow()
        glasses.powerOn()
        glasses.unfold()
        glasses.don()
        glasses.services.camera.setCameraFeed(asset("view.mp4"))
        glasses.services.camera.setCapturedImage(asset("view.png"))
        val manager = MetaGlassesManager(context, scope, developerModeBuild = true)
        manager.initialize()
        manager.waitFor("glasses in use") { it.activeDeviceId != null }

        // Twice, because a camera left attached only shows up on the second one.
        repeat(2) {
            val result = manager.takePhoto()
            assertTrue("$result, ${manager.state.value.lastError}", result is PhotoResult.Taken)
            val image = (result as PhotoResult.Taken).image
            val picture = BitmapFactory.decodeByteArray(image, 0, image.size)
            assertTrue("${picture.width}x${picture.height}", maxOf(picture.width, picture.height) <= 1280)
            assertTrue(Color.red(picture.getPixel(picture.width / 2, picture.height / 2)) > 200)
            manager.waitFor("the session to end") { it.session == GlassesSessionState.STOPPED }
        }

        kit.permissions.set(Permission.CAMERA, PermissionStatus.Denied)
        assertEquals(PhotoResult.Refused(CameraRefusal.NO_PERMISSION), manager.takePhoto())
    }
}
