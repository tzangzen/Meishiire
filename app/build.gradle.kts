import java.io.File
import java.util.Properties
import java.util.Locale

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.android.gms.oss-licenses-plugin")
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    if (versionPropsFile.exists()) {
        versionPropsFile.inputStream().use { load(it) }
    }
}

val rawVersionCodeStr = versionProps.getProperty("VERSION_CODE")
    ?: throw GradleException("VERSION_CODE not found in version.properties; aborting build.")

val currentVersionCode = rawVersionCodeStr.trim().toInt()
val currentMajor = currentVersionCode / 1000
val currentMinor = currentVersionCode % 1000
val currentVersionName = String.format(Locale.US, "%d.%03d", currentMajor, currentMinor)

android {
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    namespace = "com.tzangzen.meishiire"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.tzangzen.meishiire"
        minSdk = 26
        targetSdk = 36
        versionCode = currentVersionCode
        versionName = currentVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            val keystoreFile = System.getenv("KEYSTORE_FILE")
            if (!keystoreFile.isNullOrEmpty() && File(keystoreFile).exists()) {
                storeFile = File(keystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")?.trim()
                keyAlias = "meishiire_upload"
                keyPassword = System.getenv("KEY_PASSWORD")?.trim()
            }
        }
    }

    sourceSets {
        getByName("debug") {
            assets.srcDirs("src/test/resources")
        }
    }

    signingConfigs {
        getByName("debug") {
            val debugKeystoreFile = file("debug.keystore")
            if (!debugKeystoreFile.exists()) {
                throw GradleException("Required debug keystore not found at: ${debugKeystoreFile.absolutePath}")
            }
            storeFile = debugKeystoreFile
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val keystoreFile = System.getenv("KEYSTORE_FILE")
            if (!keystoreFile.isNullOrEmpty() && File(keystoreFile).exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        create("releaseCheck") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            applicationIdSuffix = ".releasecheck"
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-Xskip-metadata-version-check")
    }
    packaging {
        jniLibs {
            pickFirsts += "**/libc++_shared.so"
        }
    }
}

dependencies {
    implementation(files("libs/ppocr-mnn-1.0.0.aar"))
    implementation(files("libs/opencv-lite-4.12.0.aar"))
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.biometric:biometric:1.1.0")
    constraints {
        implementation("org.jetbrains.kotlin:kotlin-stdlib:2.0.21")
    }
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.12.0")
    debugImplementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    debugImplementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.window:window:1.4.0")
    implementation("net.lingala.zip4j:zip4j:2.11.6")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}


// Task to print current version info
tasks.register("printVersion") {
    doLast {
        println("VERSION_CODE=${android.defaultConfig.versionCode}")
        println("VERSION_NAME=${android.defaultConfig.versionName}")
    }
}

// Check that version values are not hardcoded in defaultConfig
tasks.register("checkVersionConsistency") {
    doLast {
        val dcCode = android.defaultConfig.versionCode
        val dcName = android.defaultConfig.versionName
        if (dcCode != currentVersionCode || dcName != currentVersionName) {
            throw GradleException(
                "Version consistency check failed: defaultConfig version was modified or hardcoded!" +
                " Expected: [code=$currentVersionCode, name=$currentVersionName], " +
                " Actual: [code=$dcCode, name=$dcName]"
            )
        }
    }
}

tasks.matching { it.name.startsWith("assemble") || it.name.startsWith("bundle") }.configureEach {
    dependsOn("checkVersionConsistency")
}
