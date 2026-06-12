import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinx.serialization)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(projects.shared)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.core)

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)



    // Coil
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)

    // Compose for TV
    implementation(libs.androidx.tv.foundation)
    implementation(libs.androidx.tv.material)

    // JetBrains Compose Resources
    implementation(libs.compose.components.resources)

    // Material3 components
    implementation(libs.compose.material3)

    // Media3 / ExoPlayer
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.exoplayer.hls)

}

android {
    namespace = "potok.media.andoid"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "potok.media.andoid"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

tasks.matching { it.name == "assembleDebug" }.all {
    val projectDirFile = projectDir
    doLast {
        val debugApk = File(projectDirFile, "build/outputs/apk/debug/androidApp-debug.apk")
        if (debugApk.exists()) {
            val targetDir = File(projectDirFile, "build/outputs/apk")
            targetDir.mkdirs()
            debugApk.copyTo(File(File(targetDir, "debug"), "potok-debug.apk"), overwrite = true)
            debugApk.copyTo(File(targetDir, "potok-debug.apk"), overwrite = true)
            println("Renamed and copied debug APK to build/outputs/apk/potok-debug.apk")
        }
    }
}

tasks.matching { it.name == "assembleRelease" }.all {
    val projectDirFile = projectDir
    doLast {
        val releaseApk = File(projectDirFile, "build/outputs/apk/release/androidApp-release.apk")
        if (releaseApk.exists()) {
            val targetDir = File(projectDirFile, "build/outputs/apk")
            targetDir.mkdirs()
            releaseApk.copyTo(File(File(targetDir, "release"), "potok.apk"), overwrite = true)
            releaseApk.copyTo(File(targetDir, "potok.apk"), overwrite = true)
            println("Renamed and copied release APK to build/outputs/apk/potok.apk")
        }
    }
}