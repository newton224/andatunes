import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Sign-in identifiers, see auth.properties in the project root.
val auth = Properties().apply {
    rootProject.file("auth.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun auth(name: String) = auth.getProperty(name, "").trim()

android {
    namespace = "com.andatunes.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.andatunes.app"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0.$versionCode"

        for (name in listOf("firebaseApiKey", "firebaseAppId", "firebaseProjectId", "googleWebClientId")) {
            buildConfigField("String", name, "\"${auth(name)}\"")
        }
        val facebookId = auth("facebookAppId")
        resValue("string", "facebook_app_id", facebookId.ifEmpty { "0" })
        resValue("string", "facebook_client_token", auth("facebookClientToken").ifEmpty { "none" })
        resValue("string", "fb_login_protocol_scheme", "fb" + facebookId.ifEmpty { "0" })
        buildConfigField("boolean", "facebookReady", "${facebookId.isNotEmpty() && auth("facebookClientToken").isNotEmpty()}")
    }

    // Fixed debug key so each new build installs over the previous one.
    // Not secret: use a private key before publishing the app to others.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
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
}

kotlin { jvmToolchain(17) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.10.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-session:1.8.0")
    implementation(platform("com.google.firebase:firebase-bom:33.16.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.facebook.android:facebook-login:18.0.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.10.2")
}
