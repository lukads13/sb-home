plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

// Zugang zum Heimserver für alle Module: PocketBase, Anmeldung je Profil, Konto im Keystore.
android {
    namespace = "at.lukas.sbhome.core.daten"
    compileSdk = 36

    defaultConfig {
        minSdk = 29
        // Heimserver nur über Tailscale erreichbar
        buildConfigField("String", "POCKETBASE_URL", "\"https://heimserver.tail424033.ts.net:8004\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.androidx.datastore.preferences)
    api(libs.okhttp)
    api(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.junit)
}
