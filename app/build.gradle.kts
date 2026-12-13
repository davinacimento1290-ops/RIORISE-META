import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val signingStoreFile = layout.buildDirectory.file("riorise-upload.jks").get().asFile
val signingStoreBase64 = System.getenv("RIORISE_KEYSTORE_BASE64")
val signingStorePassword = System.getenv("RIORISE_STORE_PASSWORD")
val signingKeyAlias = System.getenv("RIORISE_KEY_ALIAS")
val signingKeyPassword = System.getenv("RIORISE_KEY_PASSWORD")
val hasReleaseSigning = listOf(signingStoreBase64, signingStorePassword, signingKeyAlias, signingKeyPassword).all { !it.isNullOrBlank() }

if (hasReleaseSigning) {
    signingStoreFile.parentFile.mkdirs()
    signingStoreFile.writeBytes(Base64.getDecoder().decode(signingStoreBase64))
}

android {
    namespace = "com.riorise.meta"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.riorise.meta.recovery"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = signingStoreFile
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.12.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.12.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
