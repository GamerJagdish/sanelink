plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.sanelink.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.gamerjagdish.sanelink"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "1.6.0"
    }

    // Two builds from one codebase, same app id and version so either installs over the other.
    // full: the accessibility service catches copies, with Shizuku or device logs as extras.
    // lite: no accessibility service at all (Play Protect and some banking apps object to one
    // being installed); Shizuku cleans copies, or device logs with a foreground service do.
    flavorDimensions += "edition"
    productFlavors {
        create("full") {
            dimension = "edition"
            isDefault = true
            buildConfigField("boolean", "ACCESSIBILITY", "true")
        }
        create("lite") {
            dimension = "edition"
            versionNameSuffix = "-lite"
            buildConfigField("boolean", "ACCESSIBILITY", "false")
        }
    }

    signingConfigs {
        create("release") {
            val envPath = System.getenv("KEYSTORE_PATH")
            val storePass = System.getenv("KEYSTORE_PASSWORD")
            val keyPass = System.getenv("KEY_PASSWORD")
            val keyAl = System.getenv("KEY_ALIAS")

            if (!envPath.isNullOrBlank() && !storePass.isNullOrBlank()) {
                val keystoreFile = file(envPath)
                if (keystoreFile.exists()) {
                    storeFile = keystoreFile
                    storePassword = storePass
                    keyAlias = if (!keyAl.isNullOrBlank()) keyAl else "sanelink"
                    keyPassword = if (!keyPass.isNullOrBlank()) keyPass else storePass
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // F-Droid strips the signingConfigs block before building (it signs the APK itself),
            // so look the config up softly instead of failing when it isn't there
            val releaseSigning = signingConfigs.findByName("release")
            if (releaseSigning?.storeFile?.exists() == true) {
                signingConfig = releaseSigning
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        aidl = true
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets", "../rules")
        }
    }

    // SaneLink is in English only: leave out the libraries' own translations
    androidResources {
        localeFilters += "en"
    }

    // No Google-encrypted dependency metadata in the APK or bundle: F-Droid rejects it, and
    // nobody outside Google can read what it contains
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Build leftovers that nothing in the app reads: library version stamps, the metadata only
// kotlin-reflect uses, and the coroutine debugger's probe. Debug builds keep them, since Android
// Studio's Layout Inspector looks for the version stamps.
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.packaging.resources.excludes.addAll(
            "/META-INF/*.version",
            "/kotlin/**",
            "/DebugProbesKt.bin"
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose & Material 3 Expressive (versions from the BOM)
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)

    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)

    // Offline DataStore Preferences & JSON Serialization
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // Frosted Blur & Visual Effects
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.haze.blur.material3)

    // Shizuku: optional shell-level helper for background clipboard detection (local IPC only)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    // Testing
    testImplementation(libs.junit)
    debugImplementation(libs.compose.ui.tooling)
}
