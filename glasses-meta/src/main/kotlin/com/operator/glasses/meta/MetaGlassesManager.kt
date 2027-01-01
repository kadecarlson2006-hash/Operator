package com.operator.glasses.meta

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import com.meta.wearable.dat.core.Wearables
import com.meta.wearable.dat.core.selectors.AutoDeviceSelector
import com.meta.wearable.dat.core.session.DeviceSession
import com.meta.wearable.dat.core.types.Device
import com.meta.wearable.dat.core.types.DeviceIdentifier
import com.meta.wearable.dat.core.types.Permission
import com.meta.wearable.dat.core.types.PermissionStatus
import com.meta.wearable.dat.mockdevice.MockDeviceKit
import com.meta.wearable.dat.mockdevice.api.GlassesModel
import com.meta.wearable.dat.mockdevice.api.MockGlasses
import com.operator.core.camera.CameraRefusal
import com.operator.core.glasses.GlassesAction
import com.operator.core.glasses.GlassesDevice
import com.operator.core.glasses.GlassesProvider
import com.operator.core.glasses.GlassesRegistration
import com.operator.core.glasses.GlassesSessionState
import com.operator.core.glasses.GlassesState
import com.operator.core.glasses.PhotoResult
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The single place Operator talks to the Meta Wearables Device Access Toolkit (ADR-004).
 *
 * Follows the patterns of Meta's own samples (CameraAccess `WearablesViewModel`, DisplayAccess
 * `WearablesRepository`): initialise once, observe registration / devices / metadata, create a
 * `DeviceSession` with an `AutoDeviceSelector`, surface typed `DatResult` failures instead of
 * throwing. Milestone 3 wires connection, device state, permissions, and MockDeviceKit;
 * [GlassesCamera] takes the photographs.
 */
class MetaGlassesManager(
    private val context: Context,
    private val scope: CoroutineScope,
    developerModeBuild: Boolean,
) : GlassesProvider {

    private val _state = MutableStateFlow(
        GlassesState(
            providerName = "Meta Wearables Device Access Toolkit",
            sdkPresent = true,
            sdkVersion = BuildConfig.MWDAT_VERSION,
            developerModeBuild = developerModeBuild,
            capabilities = MetaCapabilities.report(),
        ),
    )
    override val state: StateFlow<GlassesState> = _state.asStateFlow()

    private val exceptionHandler = CoroutineExceptionHandler { _, t ->
        Log.e(TAG, "Wearables monitoring failed", t)
        setError("SDK monitoring failed: ${t.message ?: t::class.simpleName}")
    }

    private val selector by lazy { AutoDeviceSelector() }
    private val metadataJobs = mutableMapOf<DeviceIdentifier, Job>()
    private val devicesById = linkedMapOf<String, GlassesDevice>()

    private var session: DeviceSession? = null
    private var sessionJobs = mutableListOf<Job>()

    private val mockKit by lazy { MockDeviceKit.getInstance(context.applicationContext) }
    private val mockGlasses = mutableListOf<MockGlasses>()

    @Volatile private var initialized = false

    // ---------------------------------------------------------------- lifecycle

    override fun initialize() {
        if (initialized) return
        var ok = true
        Wearables.initialize(context.applicationContext).onFailure { error, _ ->
            // The mock kit starts the toolkit itself. Already running is what was wanted.
            if (!error.toString().contains("ALREADY_INITIALIZED")) {
                ok = false
                setError("Wearables.initialize failed: $error, ${error.description}")
            }
        }
        if (!ok) return
        initialized = true
        _state.update { it.copy(initialized = true, lastError = null) }
        startMonitoring()
    }

    private fun startMonitoring() {
        scope.launch(exceptionHandler) {
            Wearables.registrationState.collect { value ->
                _state.update { it.copy(registration = mapRegistration(value.name)) }
            }
        }
        scope.launch(exceptionHandler) {
            Wearables.registrationErrorStream.collect { error ->
                setError("Registration: ${error.description}")
            }
        }
        scope.launch(exceptionHandler) {
            Wearables.devices.collect { identifiers -> onDevices(identifiers) }
        }
        scope.launch(exceptionHandler) {
            selector.activeDeviceFlow().collect { id ->
                _state.update { it.copy(activeDeviceId = id?.toString()) }
            }
        }
    }

    private fun onDevices(identifiers: Set<DeviceIdentifier>) {
        val removed = metadataJobs.keys - identifiers
        removed.forEach { id ->
            metadataJobs.remove(id)?.cancel()
            devicesById.remove(id.toString())
        }
        val added = identifiers - metadataJobs.keys
        added.forEach { id ->
            devicesById.putIfAbsent(id.toString(), GlassesDevice(id.toString(), id.toString(), "?", "?", "?", null))
            metadataJobs[id] = scope.launch(exceptionHandler) {
                Wearables.devicesMetadata[id]?.collect { device -> onMetadata(id, device) }
            }
        }
        publishDevices()
    }

    private fun onMetadata(id: DeviceIdentifier, device: Device) {
        devicesById[id.toString()] = GlassesDevice(
            id = id.toString(),
            name = device.name.ifEmpty { id.toString() },
            type = device.deviceType.toString(),
            linkState = device.linkState.toString(),
            compatibility = device.compatibility.toString(),
            isDisplayCapable = runCatching { device.isDisplayCapable() }.getOrNull(),
        )
        publishDevices()
    }

    private fun publishDevices() = _state.update { it.copy(devices = devicesById.values.toList()) }

    override fun startSession() {
        if (!initialized) { setError("Initialise the SDK first"); return }
        if (session != null) return
        Wearables.createSession(selector)
            .onSuccess { created ->
                session = created
                observeSession(created)
                _state.update { it.copy(session = GlassesSessionState.STARTING, lastError = null) }
                created.start()
            }
            .onFailure { error, _ -> setError("createSession failed: ${error.description}") }
    }

    private fun observeSession(s: DeviceSession) {
        sessionJobs += scope.launch(exceptionHandler) {
            s.state.collect { value ->
                val mapped = mapSession(value.name)
                // Cleared before it is announced, so whoever was waiting for STOPPED can start another.
                if (mapped == GlassesSessionState.STOPPED) cleanupSession() else _state.update { it.copy(session = mapped) }
            }
        }
        sessionJobs += scope.launch(exceptionHandler) {
            s.errors.collect { error -> setError("Session: ${error.description}") }
        }
    }

    override fun stopSession() {
        val current = session ?: return
        _state.update { it.copy(session = GlassesSessionState.STOPPING) }
        current.stop()
    }

    private fun cleanupSession() {
        session = null
        _state.update { it.copy(session = GlassesSessionState.STOPPED) }
        val finished = sessionJobs
        sessionJobs = mutableListOf()
        finished.forEach { it.cancel() }
    }

    // ---------------------------------------------------------------- camera

    private val oneAtATime = Mutex()

    /** The camera, and the session if this opened it, are off again before this returns. */
    override suspend fun takePhoto(): PhotoResult = oneAtATime.withLock {
        withContext(Dispatchers.Main) {
            initialize()
            val registered = withTimeoutOrNull(REGISTRATION_MILLIS) { state.first { it.registration == GlassesRegistration.REGISTERED } }
            if (registered == null) return@withContext PhotoResult.Refused(CameraRefusal.GLASSES_UNAVAILABLE)

            var status: PermissionStatus? = null
            Wearables.checkPermissionStatus(Permission.CAMERA)
                .onSuccess { found -> status = found; _state.update { it.copy(cameraPermission = found.toString()) } }
                .onFailure { error, _ -> setError("checkPermissionStatus: ${error.description}") }
            when (status) {
                null -> return@withContext PhotoResult.Refused(CameraRefusal.GLASSES_UNAVAILABLE)
                PermissionStatus.Granted -> Unit
                else -> return@withContext PhotoResult.Refused(CameraRefusal.NO_PERMISSION)
            }

            val alreadyOpen = state.value.session == GlassesSessionState.STARTED
            try {
                val open = withTimeoutOrNull(SESSION_MILLIS) { openSession() }
                    ?: return@withContext PhotoResult.Refused(CameraRefusal.GLASSES_UNAVAILABLE)
                GlassesCamera.photograph(open, ::setError)
            } finally {
                if (!alreadyOpen) stopSession()
            }
        }
    }

    private suspend fun openSession(): DeviceSession? {
        state.first { it.session != GlassesSessionState.STOPPING }
        startSession()
        if (session == null) return null
        state.first { it.session == GlassesSessionState.STARTED || it.session == GlassesSessionState.STOPPED }
        return session
    }

    /** The glasses' own camera permission, granted in the Meta AI app. Not Android's. */
    private fun requestCameraPermission(activity: Activity) {
        val host = activity as? ComponentActivity ?: return setError("This action needs the Activity")
        var launcher: ActivityResultLauncher<Permission>? = null
        launcher = host.activityResultRegistry.register("glasses-camera", Wearables.RequestPermissionContract()) { result ->
            result.onSuccess { status -> _state.update { it.copy(cameraPermission = status.toString(), lastError = null) } }
                .onFailure { error, _ -> setError("Camera permission: ${error.description}") }
            launcher?.unregister()
        }
        launcher.launch(Permission.CAMERA)
    }

    private fun checkCameraPermission() {
        scope.launch(exceptionHandler) {
            Wearables.checkPermissionStatus(Permission.CAMERA)
                .onSuccess { status -> _state.update { it.copy(cameraPermission = status.toString()) } }
                .onFailure { error, _ -> setError("checkPermissionStatus: ${error.description}") }
        }
    }

    // ---------------------------------------------------------------- developer actions

    override val actions: List<GlassesAction>
        get() = listOf(
            GlassesAction("INITIALISE SDK") { initialize() },
            GlassesAction("REGISTER WITH META AI", needsActivity = true, purpose = GlassesAction.Purpose.CONNECT) { host ->
                activityOrError(host)?.let { Wearables.startRegistration(it) }
            },
            GlassesAction("UNREGISTER", needsActivity = true, purpose = GlassesAction.Purpose.DISCONNECT) { host ->
                activityOrError(host)?.let { Wearables.startUnregistration(it) }
            },
            GlassesAction("OPEN FIRMWARE UPDATE", needsActivity = true) { host ->
                activityOrError(host)?.let { activity ->
                    Wearables.openFirmwareUpdate(activity).onFailure { error, _ -> setError("openFirmwareUpdate: ${error.description}") }
                }
            },
            GlassesAction("START SESSION") { startSession() },
            GlassesAction("STOP SESSION") { stopSession() },
            GlassesAction("ALLOW CAMERA", needsActivity = true, purpose = GlassesAction.Purpose.CAMERA) { host -> activityOrError(host)?.let { requestCameraPermission(it) } },
            GlassesAction("CHECK CAMERA PERMISSION") { checkCameraPermission() },
            GlassesAction("MOCK: ENABLE KIT", purpose = GlassesAction.Purpose.MOCK) { enableMock() },
            GlassesAction("MOCK: PAIR RAY-BAN META", purpose = GlassesAction.Purpose.MOCK) { pairMockGlasses() },
            GlassesAction("MOCK: POWER ON + UNFOLD + DON", purpose = GlassesAction.Purpose.MOCK) { wearMockGlasses() },
            GlassesAction("MOCK: CAPTOUCH TAP", purpose = GlassesAction.Purpose.MOCK) { mockTap() },
            GlassesAction("MOCK: DISABLE KIT", purpose = GlassesAction.Purpose.MOCK) { disableMock() },
        )

    private fun activityOrError(host: Any?): Activity? =
        (host as? Activity).also { if (it == null) setError("This action needs the Activity") }

    private fun enableMock() {
        mockKit.enable()
        _state.update { it.copy(mockEnabled = true, lastError = null) }
        if (!initialized) initialize()
    }

    private fun disableMock() {
        mockKit.disable()
        mockGlasses.clear()
        _state.update { it.copy(mockEnabled = false, mockDeviceCount = 0) }
    }

    private fun pairMockGlasses() {
        if (!_state.value.mockEnabled) enableMock()
        scope.launch(exceptionHandler) {
            mockKit.pairGlasses(GlassesModel.RAYBAN_META).fold(
                onSuccess = { glasses ->
                    mockGlasses += glasses
                    _state.update { it.copy(mockDeviceCount = mockGlasses.size, lastError = null) }
                },
                onFailure = { error, _ -> setError("MockDeviceKit.pairGlasses: $error") },
            )
        }
    }

    private fun wearMockGlasses() {
        val glasses = mockGlasses.lastOrNull() ?: run { setError("Pair mock glasses first"); return }
        scope.launch(exceptionHandler) {
            glasses.powerOn()
            glasses.unfold()
            glasses.don()
        }
    }

    private fun mockTap() {
        val glasses = mockGlasses.lastOrNull() ?: run { setError("Pair mock glasses first"); return }
        scope.launch(exceptionHandler) { glasses.services.captouch.tap() }
    }

    // ---------------------------------------------------------------- helpers

    private fun setError(message: String) {
        Log.w(TAG, message)
        _state.update { it.copy(lastError = message) }
    }

    private fun mapRegistration(name: String): GlassesRegistration =
        GlassesRegistration.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GlassesRegistration.UNKNOWN

    private fun mapSession(name: String): GlassesSessionState =
        GlassesSessionState.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GlassesSessionState.NONE

    private companion object {
        const val TAG = "MetaGlassesManager"
        const val REGISTRATION_MILLIS = 3_000L
        const val SESSION_MILLIS = 10_000L
    }
}
