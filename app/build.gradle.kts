import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.armanmaurya.archiv"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.armanmaurya.archiv"
        minSdk = 28
        targetSdk = 36
        versionCode = 10
        versionName = "0.2.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }

        debug {
            applicationIdSuffix = ".debug"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    buildFeatures {
        compose = true
        mlModelBinding = true
    }

    splits {
        abi {
            isEnable = true
            reset()
            isUniversalApk = true
        }
    }

    dependenciesInfo {
        // Disables dependency metadata when building APKs.
        includeInApk = false
        // Disables dependency metadata when building Android App Bundles.
        includeInBundle = false
    }

}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.material)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.documentfile)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.animation.graphics)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.reorderable)
    implementation(libs.androidx.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.litert)
    implementation(libs.litert.support)
    implementation(libs.litert.metadata)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.pdfbox.android)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.koin.androidx.compose.navigation)
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)
    implementation(libs.multiplatform.markdown.renderer.m3)
    implementation(libs.commons.compress)
    implementation(libs.zip4j)
    implementation(libs.xz)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.koin.test)
    testImplementation(libs.koin.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// ─────────────────────────────────────────────────────────────────────────────
// LiteRT Model Automation (DocCornerNet)
// Automatically downloads the .tflite model if missing and verifies SHA-256.
// Keeps model binaries out of git commit history while ensuring reproducible
// builds for F-Droid, CI, and new development setups.
// ─────────────────────────────────────────────────────────────────────────────

val modelFile = file("src/main/ml/doccornernet_model_fp16.tflite")
val defaultModelUrl = (findProperty("doccornernet.model.url") as? String)
    ?: "https://github.com/armanmaurya/DocumentCorNet/releases/download/v1.0.0/doccornernet_model_fp16.tflite"
val defaultModelSha256 = (findProperty("doccornernet.model.sha256") as? String)
    ?: "80cafb848eb6d7fc2222fe28a1ad86a5ddc7e88d3e9bc07cfc8aec1115e2a576"

fun calculateSha256(targetFile: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    targetFile.inputStream().use { input ->
        val buffer = ByteArray(8192)
        var bytesRead: Int
        while (input.read(buffer).also { bytesRead = it } != -1) {
            digest.update(buffer, 0, bytesRead)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

fun downloadModelFile(urlString: String, destination: File) {
    var currentUrl = urlString
    var redirects = 0
    val maxRedirects = 10
    var connection: HttpURLConnection

    while (true) {
        val url = URL(currentUrl)
        connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "Archiv-Gradle-Build")
        }

        val responseCode = connection.responseCode
        if (responseCode in 300..399) {
            val location = connection.getHeaderField("Location")
                ?: throw GradleException("Redirected with code $responseCode but no Location header found.")
            currentUrl = if (location.startsWith("http")) location else URL(url, location).toString()
            connection.disconnect()
            redirects++
            if (redirects > maxRedirects) {
                throw GradleException("Too many redirects downloading model ($redirects).")
            }
            continue
        } else if (responseCode == 200) {
            break
        } else {
            throw GradleException("Failed to download model from $currentUrl: HTTP $responseCode ${connection.responseMessage}")
        }
    }

    val tempFile = File(destination.parentFile, destination.name + ".tmp")
    destination.parentFile.mkdirs()
    try {
        connection.inputStream.use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        if (!tempFile.renameTo(destination)) {
            tempFile.copyTo(destination, overwrite = true)
            tempFile.delete()
        }
    } finally {
        connection.disconnect()
        if (tempFile.exists()) {
            tempFile.delete()
        }
    }
}

val ensureMlModel by tasks.registering {
    description = "Ensures the LiteRT model exists and matches expected SHA-256 before building."
    outputs.file(modelFile)

    doLast {
        val expectedHash = defaultModelSha256.lowercase()
        var needDownload = !modelFile.exists()

        if (modelFile.exists()) {
            val currentHash = calculateSha256(modelFile).lowercase()
            if (currentHash != expectedHash) {
                logger.warn("Model checksum mismatch: found $currentHash, expected $expectedHash. Re-downloading...")
                modelFile.delete()
                needDownload = true
            }
        }

        if (needDownload) {
            logger.lifecycle("Downloading LiteRT model from: $defaultModelUrl")
            downloadModelFile(defaultModelUrl, modelFile)

            val downloadedHash = calculateSha256(modelFile).lowercase()
            if (downloadedHash != expectedHash) {
                modelFile.delete()
                throw GradleException(
                    "Model SHA-256 verification failed after download!\n" +
                    "Expected: $expectedHash\n" +
                    "Got:      $downloadedHash"
                )
            }
            logger.lifecycle("LiteRT model downloaded and verified successfully (${modelFile.length()} bytes).")
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(ensureMlModel)
}

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("MlModels") }.configureEach {
    dependsOn(ensureMlModel)
}

