plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.parthsharma.clipfetch"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.parthsharma.clipfetch"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "2.0.0"

        buildConfigField("String", "APP_AUTHOR", "\"Parth Sharma\"")
        buildConfigField("String", "APP_LICENSE", "\"MIT License © 2026 Parth Sharma\"")
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }

    packaging {
        jniLibs {
            // Required by youtubedl-android so embedded Python & FFmpeg binaries extract properly
            useLegacyPackaging = true
        }
    }

    buildFeatures {
        buildConfig = true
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
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

val youtubedlVersion = "0.18.1"

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Standalone offline engine: embedded Python + yt-dlp + FFmpeg (no PC required!)
    implementation("io.github.junkfood02.youtubedl-android:library:$youtubedlVersion")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:$youtubedlVersion")

    // Lightweight async image loading for thumbnails & album art
    implementation("io.coil-kt:coil:2.7.0")
}
