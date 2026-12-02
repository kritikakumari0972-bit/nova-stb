plugins {
    id("com.android.application")
}

android {
    namespace = "com.nova.stb.wallpaperbridge"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nova.stb.wallpaperbridge"
        minSdk = 26
        targetSdk = 28
        versionCode = 1
        versionName = "0.1.0"
    }

    // This tiny helper is installed only by the user-authorized ADB companion.
    // Keeping legacy external-storage access supports Android 8/9-era operator boxes.
    // It is not a Play Store-distributed app.
    lint {
        disable += "ExpiredTargetSdkVersion"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

