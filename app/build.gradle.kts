import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21"
}
// The store release is optimized for the user's ARM64 phones/tablets.
// A separate compatibility build is available with -PuniversalApk=true.
val universalApk = providers.gradleProperty("universalApk").orNull == "true"

// Keep the release version in one source of truth: the checked-in manifest.
val versionManifest = DocumentBuilderFactory.newInstance().apply {
    isNamespaceAware = true
    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
}.newDocumentBuilder().parse(file("AndroidManifest.xml")).documentElement
val androidManifestNamespace = "http://schemas.android.com/apk/res/android"
val manifestVersionCode = versionManifest.getAttributeNS(androidManifestNamespace, "versionCode").toInt()
val manifestVersionName = versionManifest.getAttributeNS(androidManifestNamespace, "versionName")
require(manifestVersionCode > 0 && manifestVersionName.matches(Regex("[0-9]+(\\.[0-9]+)+"))) {
    "Invalid release version in AndroidManifest.xml"
}
android {
    namespace = "com.mdovideo.rifornimento"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.mdovideo.rifornimento"
        minSdk = 26
        targetSdk = 34
        versionCode = manifestVersionCode
        versionName = manifestVersionName
        if (!universalApk) {
            ndk { abiFilters.add("arm64-v8a") }
        }
    }
    sourceSets {
        getByName("main") {
            manifest.srcFile("AndroidManifest.xml")
            java.setSrcDirs(listOf("src", "compose"))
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



