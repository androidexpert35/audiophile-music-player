import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

// ── Load signing credentials from CI or local.properties ────────────────────────────
// local.properties is git-ignored; never hard-code credentials in this file.
val localProps = Properties().apply {
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) load(propsFile.inputStream())
}

private fun signingValue(name: String): String =
    providers.environmentVariable(name).orNull ?: localProps.getProperty(name, "")

val releaseStoreFile = signingValue("RELEASE_STORE_FILE")
val releaseStorePassword = signingValue("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = signingValue("RELEASE_KEY_ALIAS")
val releaseKeyPassword = signingValue("RELEASE_KEY_PASSWORD")

android {
    namespace = "com.androidexpert35.audiophilemusicplayer"
    // CI uses an NDK already installed on the hosted runner. Local builds keep the AGP default.
    providers.gradleProperty("ciNdkVersion").orNull?.let { ndkVersion = it }
    // Compose 1.13.1 (BOM 2026.12) and the Liquid Glass backdrop library used by the
    // audio-details sheet declare minCompileSdk 37.2 in their AAR metadata. Only the
    // compile SDK moves: targetSdk/minSdk — and runtime behaviour — are unchanged.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.androidexpert35.audiophilemusicplayer"
        minSdk = 33
        targetSdk = 36

        // ── Versioning (single source of truth) ──
        // Bump these three values for each release; versionCode is derived automatically.
        val major = 2
        val minor = 2
        val patch = 0
        // The +1 keeps a final release above its release candidate. For a candidate drop the +1
        // and add the -RC suffix (2.2.0-RC → 20200, 2.2.0 → 20201).
        versionCode = major * 10000 + minor * 100 + patch + 1   // e.g. 2.2.0 → 20201
        versionName = "$major.$minor.$patch"

        manifestPlaceholders["appLabel"] = "@string/app_name"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Bit-perfect native audio pipeline: FFmpeg JNI decoder + AudioTrack sink.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }

        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17", "-fvisibility=hidden", "-ffunction-sections", "-fdata-sections")
                arguments += listOf("-DANDROID_STL=c++_shared")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    signingConfigs {
        create("release") {
            if (releaseStoreFile.isNotBlank()
                && releaseStorePassword.isNotBlank()
                && releaseKeyAlias.isNotBlank()
                && releaseKeyPassword.isNotBlank()
            ) {
                storeFile     = file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias      = releaseKeyAlias
                keyPassword   = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Installs next to the release app, with its own data and launcher name.
            applicationIdSuffix = ".debug"
            manifestPlaceholders["appLabel"] = "Audiophile Debug"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // Shared presentation primitives: UI state, BaseViewModel, navigation, and screen scaffolds.
    implementation(libs.coreui)

    // Core Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Compose (minimal — kept for future UI layer)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // Frosted shell bottom panel (AppShell / ShellBottomPanel): backdrop sampling and blur.
    implementation(libs.backdrop)

    // Hilt DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Media3 — MediaSession surface + common types always present. The ExoPlayer
    // runtime backs the StandardEngine (battery-saving) strategy; the AudiophileEngine
    // still uses the in-process FFmpeg + AudioTrack pipeline. AudioEngineManager
    // hot-swaps between the two at runtime.
    implementation(libs.media3.session)
    implementation(libs.media3.common)
    implementation(libs.media3.exoplayer)

    // Coroutines
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.guava)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Navigation (for NavOptions in BaseViewModel; Compose nav graph deferred)
    implementation(libs.navigation.compose)
    implementation(libs.hilt.navigation.compose)

    // Image Loading (Album Art + Remote Enrichment)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Networking — Deezer Remote Metadata Enrichment
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)
    debugImplementation(libs.okhttp.logging.interceptor)

    // Material Icons Extended
    implementation(libs.androidx.compose.material.icons.extended)

    // Unit Testing
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)

    // Android Instrumented Testing
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    // Debug
    implementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Hilt 2.59 bundles kotlin-metadata-jvm 2.3.x, which cannot read the Kotlin 2.4 class
// metadata of kotlin-stdlib 2.4.21 (pulled in by the Liquid Glass backdrop library):
// "maximum supported version is 2.3.0". Align it for every processor classpath (KSP and
// Hilt's own aggregation/Java compile steps). Drop this once Kotlin and Hilt move past it.
val pinnedKotlinMetadataJvm = libs.versions.kotlinMetadataJvm.get()
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
            useVersion(pinnedKotlinMetadataJvm)
            because("Hilt's bundled kotlin-metadata-jvm cannot read Kotlin 2.4 metadata")
        }
    }
}
