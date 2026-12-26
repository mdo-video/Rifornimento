plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21"
}
// The store release is optimized for the user's ARM64 phones/tablets.
// A separate compatibility build is available with -PuniversalApk=true.
val healthFirebase = providers.gradleProperty("healthFirebase").orNull == "true" || file("assets/firebase-health.json").isFile
val universalApk = providers.gradleProperty("universalApk").orNull == "true"
android {
    namespace = "com.mdovideo.rifornimento"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.mdovideo.rifornimento"
        minSdk = 26
        targetSdk = 34
        versionCode = 176
        versionName = "1.117"
        if (!universalApk) {
            ndk { abiFilters.add("arm64-v8a") }
        }
    }
    sourceSets {
        getByName("main") {
            manifest.srcFile("AndroidManifest.xml")
            java.setSrcDirs(listOf("src", "compose", if (healthFirebase) "health-firebase" else "health-local"))
            res.setSrcDirs(listOf("res"))
            assets.setSrcDirs(listOf("assets"))
            jniLibs.setSrcDirs(listOf("fluid-deps/ocr/native/lib"))
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildTypes { getByName("debug") { isMinifyEnabled = false } }
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
dependencies {
    if (healthFirebase) {
        implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
        implementation("com.google.firebase:firebase-ai")
        implementation("com.google.firebase:firebase-appcheck-playintegrity")
    }
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation(files("fluid-deps/brouter.jar", "fluid-deps/ocr/classes.jar"))
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.2")
}



