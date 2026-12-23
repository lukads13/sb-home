plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Versionsnummer: in GitHub Actions die Laufnummer, lokal 1.
val versionCodeFromCi = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1

// Signaturschluessel nur aus Umgebungsvariablen (GitHub-Secrets), nie aus dem Repo.
val keystorePath: String? = System.getenv("KEYSTORE_PATH")

android {
    namespace = "at.lukas.sbhome"
    compileSdk = 36

    defaultConfig {
        applicationId = "at.lukas.sbhome"
        minSdk = 29
        targetSdk = 36
        versionCode = versionCodeFromCi
        versionName = "0.1.$versionCodeFromCi"
        buildConfigField("String", "UPDATE_REPO", "\"lukads13/sb-home\"")
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePath != null) {
                signingConfig = signingConfigs.getByName("release")
            }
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

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core:ui"))
    implementation(project(":core:daten"))
    implementation(project(":feature:kalender"))
    implementation(project(":feature:leseliste"))
    implementation(project(":feature:notizen"))
    implementation(project(":feature:todo"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
