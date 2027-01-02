import java.security.MessageDigest
import java.util.Properties
import javax.inject.Inject

// :app — the Android application. AGP 9 provides built-in Kotlin, so no kotlin-android plugin.
plugins {
    id("com.android.application")             // versions: root build.gradle.kts classpath
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Developer configuration comes from local.properties (git-ignored) or the environment.
// Only NON-SECRET values are read here. Provider API keys never enter the APK (ADR-005).
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun configValue(key: String, default: String = ""): String =
    localProperties.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
        ?: providers.environmentVariable(key).orNull?.trim()?.takeIf { it.isNotEmpty() }
        ?: default

fun stringField(key: String, default: String = "") = "\"${configValue(key, default).replace("\"", "\\\"")}\""

// Decided in settings.gradle.kts: true when a GitHub Packages token is available or forced with -Poperator.metaSdk.
val metaSdkEnabled = (gradle.extra["operatorMetaSdkEnabled"] as Boolean)

android {
    namespace = "com.operator.app"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.operator.app"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 2
        versionName = "1.0.0-rc1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Meta Wearables DAT attestation. "0"/"0" = Developer Mode (Meta AI app must have Developer Mode on).
        manifestPlaceholders["mwdat_application_id"] = configValue("MWDAT_APPLICATION_ID", "0")
        manifestPlaceholders["mwdat_client_token"] = configValue("MWDAT_CLIENT_TOKEN", "0")
        buildConfigField("boolean", "META_SDK_ENABLED", "$metaSdkEnabled")
        buildConfigField("boolean", "MWDAT_DEVELOPER_MODE", "${configValue("MWDAT_APPLICATION_ID", "0") == "0"}")

        buildConfigField("String", "OPERATOR_DEFAULT_MODE", stringField("OPERATOR_DEFAULT_MODE", "STANDBY"))
        buildConfigField("String", "OPERATOR_DEFAULT_WIT", stringField("OPERATOR_DEFAULT_WIT", "NORMAL"))
        // Pairs the phone with the backend on this computer (ADR-055). Made by the backend on its first
        // start; an access token for one home server, never a provider key.
        val pairingToken = configValue("OPERATOR_ACCESS_TOKEN").ifEmpty {
            providers.fileContents(rootProject.layout.projectDirectory.file(".operator-token")).asText.orNull?.trim().orEmpty()
        }
        buildConfigField("String", "OPERATOR_ACCESS_TOKEN", "\"$pairingToken\"")
        buildConfigField("String", "OPERATOR_BACKEND_URL", stringField("OPERATOR_BACKEND_URL"))
        buildConfigField("String", "OPERATOR_FAST_MODEL_ID", stringField("OPERATOR_FAST_MODEL_ID"))
        buildConfigField("String", "OPERATOR_DEEP_MODEL_ID", stringField("OPERATOR_DEEP_MODEL_ID"))
        buildConfigField("String", "OPERATOR_DECISION_MODEL_ID", stringField("OPERATOR_DECISION_MODEL_ID"))
        buildConfigField("String", "OPERATOR_VISION_MODEL_ID", stringField("OPERATOR_VISION_MODEL_ID"))
        buildConfigField("String", "OPERATOR_TTS_PROVIDER", stringField("OPERATOR_TTS_PROVIDER"))
        buildConfigField("String", "OPERATOR_ELEVENLABS_VOICE_ID", stringField("OPERATOR_ELEVENLABS_VOICE_ID"))
        buildConfigField("String", "OPERATOR_ELEVENLABS_MODEL_ID", stringField("OPERATOR_ELEVENLABS_MODEL_ID"))
        buildConfigField("String", "ROLLING_CONTEXT_SECONDS", stringField("ROLLING_CONTEXT_SECONDS"))
        buildConfigField("String", "MIN_COMMENT_INTERVAL_SECONDS", stringField("MIN_COMMENT_INTERVAL_SECONDS"))
        buildConfigField("String", "MAX_COMMENTS_PER_5_MINUTES", stringField("MAX_COMMENTS_PER_5_MINUTES"))
        buildConfigField("String", "OPERATOR_RECORD_TEST_DURATION_MILLIS", stringField("OPERATOR_RECORD_TEST_DURATION_MILLIS"))
    }

    defaultConfig {
        // Phones, and the emulator CI uses. The other two would add 45 MB for devices nobody has.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    packaging {
        // Interfaces for other languages that ship in the same library.
        jniLibs.excludes += listOf("**/libsherpa-onnx-c-api.so", "**/libsherpa-onnx-cxx-api.so")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric draws the real screens, for ScreensTest.
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            providers.gradleProperty("operator.screens").orNull?.let { test.systemProperty("roborazzi.test.$it", "true") }
        }
    }
}

// The model that spots "Operator" on the phone: fetched rather than committed, and checked, because a
// release file can be replaced under the same name.
val wakeModel = configurations.create("wakeModel")
val wakeLibraryVersion = "1.13.8"
val wakeLibrary = configurations.create("wakeLibrary")

abstract class UnpackWakeModel @Inject constructor(
    private val archives: ArchiveOperations,
    private val files: FileSystemOperations,
) : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE) abstract val archive: ConfigurableFileCollection
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE) abstract val library: ConfigurableFileCollection
    @get:Input abstract val archiveSha256: Property<String>
    @get:Input abstract val librarySha256: Property<String>
    @get:OutputDirectory abstract val output: DirectoryProperty

    @TaskAction
    fun unpack() {
        verify(library.singleFile, librarySha256.get())
        verify(archive.singleFile, archiveSha256.get())
        files.sync {
            from(archives.tarTree(archives.bzip2(archive.singleFile))) {
                include("**/tokens.txt", "**/*-chunk-16-left-64.int8.onnx")
                eachFile { path = "wake/" + name.replace(Regex("-epoch.*"), ".onnx") }
            }
            into(output)
            includeEmptyDirs = false
        }
    }

    private fun verify(file: File, expected: String) {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        check(actual == expected) { "${file.name} is not the file this project was tested with (sha256 $actual)" }
    }
}

val unpackWakeModel = tasks.register<UnpackWakeModel>("unpackWakeModel") {
    archive.from(wakeModel)
    library.from(wakeLibrary)
    archiveSha256.set("f170013b4716e41b62b9bfd809687c207cef798ef9bc6534d524e17af9b6561a")
    librarySha256.set("633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96")
}

// The model that tells one voice from another on the phone (R-60). 3D-Speaker's CAM++ trained on
// VoxCeleb, as published by sherpa-onnx: fetched and checked in the same way, and never sent anywhere.
val voiceModel = configurations.create("voiceModel")

abstract class CopyVoiceModel @Inject constructor(private val files: FileSystemOperations) : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE) abstract val model: ConfigurableFileCollection
    @get:Input abstract val sha256: Property<String>
    @get:OutputDirectory abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        val file = model.singleFile
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        check(actual == sha256.get()) { "${file.name} is not the file this project was tested with (sha256 $actual)" }
        files.sync {
            from(file) { rename { "speaker.onnx" } }
            into(output.dir("voice"))
        }
    }
}

val copyVoiceModel = tasks.register<CopyVoiceModel>("copyVoiceModel") {
    model.from(voiceModel)
    sha256.set("98daf9bcf1c8abf3db374fec4c27a5eda7c58705bb3f180d057b085a72a88bb5")
}

androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(unpackWakeModel, UnpackWakeModel::output)
    variant.sources.assets?.addGeneratedSourceDirectory(copyVoiceModel, CopyVoiceModel::output)
}

dependencies {
    implementation(project(":core"))
    implementation("k2-fsa:sherpa-onnx:$wakeLibraryVersion@aar")
    wakeLibrary("k2-fsa:sherpa-onnx:$wakeLibraryVersion@aar")
    wakeModel("k2-fsa:sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01:kws-models@tar.bz2")
    voiceModel("k2-fsa:3dspeaker_speech_campplus_sv_en_voxceleb_16k:speaker-recongition-models@onnx")
    if (metaSdkEnabled) {
        implementation(project(":glasses-meta"))
    }

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.junit)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
}

// A change to these alone must run the tests again, and not be met with the last result.
tasks.withType<Test>().configureEach {
    inputs.files(rootProject.file("docs/eval/exchanges.txt"), rootProject.file("docs/eval/exchange-replies.txt")).withPathSensitivity(PathSensitivity.NONE)
}
