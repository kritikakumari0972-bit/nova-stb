plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val generatedNovaHomeAssets = layout.buildDirectory.dir("generated/nova-home-assets")
val bundleNovaHomeApk = tasks.register<Copy>("bundleNovaHomeApk") {
    dependsOn(":tvhome:assembleDebug")
    from(project(":tvhome").layout.buildDirectory.file("outputs/apk/debug/tvhome-debug.apk"))
    into(generatedNovaHomeAssets)
    rename { "novahome.apk" }
}

android {
    namespace = "com.nova.stb"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.nova.stb"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-alpha01"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Pass a concrete directory to AGP; preBuild below wires the generating task explicitly.
    sourceSets.getByName("main").assets.srcDir(generatedNovaHomeAssets.get().asFile)
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging.resources.excludes += setOf(
        "META-INF/DEPENDENCIES",
        "META-INF/LICENSE*",
        "META-INF/NOTICE*"
    )
}

tasks.named("preBuild").configure {
    dependsOn(bundleNovaHomeApk)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.github.rhythmcache:adb-kt:1.0.13")
    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
