plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.udyneos.pixelsaga"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.udyneos.pixelsaga"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "0.3.1"

        // Diisi lewat environment variable saat build (lihat SETUP_CLOUD.md). Kosong berarti mode tamu.
        buildConfigField("String", "WEB_CLIENT_ID", "\"${System.getenv("PS_WEB_CLIENT_ID") ?: ""}\"")
        buildConfigField("String", "SCRIPT_URL", "\"${System.getenv("PS_SCRIPT_URL") ?: ""}\"")
    }

    // Keystore rilis hanya dipakai kalau PS_KEYSTORE_PATH diisi. Selain itu release memakai kunci debug.
    val keystorePath: String? = System.getenv("PS_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("PS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PS_KEY_ALIAS")
                keyPassword = System.getenv("PS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystorePath != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
}
