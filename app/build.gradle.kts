plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// CI passes -PciBuildNumber=<n> (GitHub Actions' run_number); local builds fall back to 1.
// A real, incrementing version lets Android know build N+1 supersedes build N. Android also
// refuses an update when the signing key changes, so every release must be signed by the SAME
// private key: it lives in GitHub's secrets (see the README) and must never be lost.
// Debug builds (local, or CI without the secrets) use the checked-in debug.keystore and are
// for testing only.
val ciBuildNumber = (project.findProperty("ciBuildNumber") as String?)?.toIntOrNull() ?: 1
// Major.minor comes from gradle.properties so the workflow can read the same value.
val appVersionBase = (project.findProperty("appVersionBase") as String?) ?: "1.0"
// The last number restarts at 0 for every new appVersionBase; versionCode still always rises.
val appBuildOffset = (project.findProperty("appBuildOffset") as String?)?.toIntOrNull() ?: 0

android {
    namespace = "personal.digiregnotify"
    compileSdk = 34

    defaultConfig {
        applicationId = "personal.digiregnotify"
        minSdk = 26
        targetSdk = 34
        versionCode = ciBuildNumber
        versionName = "$appVersionBase.${(ciBuildNumber - appBuildOffset).coerceAtLeast(0)}"
    }

    signingConfigs {
        getByName("debug") {
            // Checked into the repo on purpose: it's a debug-only key with the well-known
            // default alias/password, not a secret. The point is that it's the SAME file
            // every build, so every APK has the same signing certificate.
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // The release key: the workflow puts the keystore file and its passwords in the
        // environment (from GitHub's secrets). Nothing secret is in this repository.
        create("release") {
            val keystore = System.getenv("KEYSTORE_FILE")
            if (keystore != null) {
                storeFile = file(keystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            // The workflow builds the debug variant; this keeps the APK from being debuggable.
            isDebuggable = false
        }
        release {
            // Shrinks the code and the resources: a smaller, faster app. Names are NOT scrambled
            // (see proguard-rules.pro), so the crash reports in the Developer menu stay readable.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    // Networking
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Coroutines, for clean async code in the alarm receiver
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
