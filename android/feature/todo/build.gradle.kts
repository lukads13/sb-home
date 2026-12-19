plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Modul To-do: Microsoft To Do über Microsoft Graph, Anmeldung mit OAuth 2.0 und PKCE (ohne MSAL).
android {
    namespace = "at.lukas.sbhome.feature.todo"
    compileSdk = 36

    defaultConfig {
        minSdk = 29
        // Anwendungs-ID der App-Registrierung im Microsoft-Entra-Portal. Nicht geheim (öffentlicher
        // Client ohne Kennwort). Leer = Modul zeigt „noch nicht eingerichtet“.
        buildConfigField("String", "TODO_CLIENT_ID", "\"\"")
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

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core:ui"))
    // OkHttp und kotlinx-serialization-json kommen über core:daten
    implementation(project(":core:daten"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.browser)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.junit)
}
