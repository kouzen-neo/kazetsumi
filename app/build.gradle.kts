import java.util.Properties

val versionMajorStep = 10_000
val versionMinorStep = 100

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing from keystore.properties (never committed); without it the local
// debug keystore signs release builds so they still install for testing.
val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply { if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) } }
val debugKeystore = File(System.getProperty("user.home"), ".android/debug.keystore")

// Engine files come from tools/prepare-engine.sh and are not committed.
val engineDir = file("src/main/engine-generated")
val engineManifest = file("src/main/engine-generated/assets/engine/manifest.json")

// -PabiFilter=x86_64 builds one ABI (emulator); without it, every ABI the engine has.
val abiFilter = (project.findProperty("abiFilter") as String?)?.takeIf { it.isNotBlank() }
// Local dev convenience: -PbundleSources=true compiles :sources into release builds too.
// Official CI releases never pass this flag so public APKs ship without Browse sources.
val bundleSources = (project.findProperty("bundleSources") as String?)?.toBoolean() == true
val engineAbis = listOf("arm64-v8a", "x86_64")

// The release workflow passes -PversionName=X.Y.Z; versionCode follows from it (X*10000 + Y*100 + Z)
// unless -PversionCode is given.
val appVersionName = (project.findProperty("versionName") as String?)?.takeIf { it.isNotBlank() } ?: "0.1.0"
val appVersionCode =
    (project.findProperty("versionCode") as String?)?.toIntOrNull()
        ?: appVersionName
            .substringBefore('-')
            .split('.')
            .map { it.toInt() }
            .let { (major, minor, patch) -> major * versionMajorStep + minor * versionMinorStep + patch }

android {
    namespace = "com.kazetsumi.app"
    compileSdk = 37

    signingConfigs {
        create("release") {
            if (keystoreFile.exists()) {
                storeFile = file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            } else if (debugKeystore.exists()) {
                storeFile = debugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    defaultConfig {
        applicationId = "com.kazetsumi.app"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        ndk {
            abiFilters += abiFilter?.let { listOf(it) } ?: engineAbis
        }
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDirs(engineDir.resolve("jniLibs"))
            assets.srcDirs(engineDir.resolve("assets"))
        }
    }

    packaging {
        jniLibs {
            // The Python launcher is executed as a program, so native libraries must be
            // extracted to the native library directory instead of staying in the APK.
            useLegacyPackaging = true
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

val checkEngine by tasks.registering {
    doLast {
        if (!engineManifest.exists()) {
            throw GradleException("Download engine missing: run tools/prepare-engine.sh first")
        }
    }
}
tasks.named("preBuild") { dependsOn(checkEngine) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3:1.6.0-alpha03")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.compose.material:material-icons-extended")
    // Frosted floating navigation bar (Apache-2.0).
    implementation("dev.chrisbanes.haze:haze:1.7.3")
    implementation("dev.chrisbanes.haze:haze-materials:1.7.3")

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.google.code.gson:gson:2.11.0")

    implementation(project(":source-api"))
    // Debug builds carry the sources so they can be worked on without building a pack;
    // release builds load the downloaded pack instead unless -PbundleSources=true is passed locally.
    if (bundleSources) {
        implementation(project(":sources"))
    } else {
        debugImplementation(project(":sources"))
    }
    testImplementation("junit:junit:4.13.2")
}
