plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "dev.mobileidentitylab"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "dev.mobileidentitylab"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Physical devices should use the development machine's LAN address.
        val apiBaseUrl = providers.gradleProperty("apiBaseUrl").getOrElse("https://10.0.2.2:8443")
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        val passkeyRpId = providers.gradleProperty("passkeyRpId").getOrElse("passkeys.example.test")
        require(passkeyRpId.matches(Regex("^(?=.{1,253}$)(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}$"))) {
            "Passkey RP ID must be a DNS domain; set -PpasskeyRpId=<domain>"
        }
        resValue("string", "asset_statements", "[{\"include\":\"https://$passkeyRpId/.well-known/assetlinks.json\"}]")
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:5.3.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")

    implementation("com.google.dagger:hilt-android:2.61")
    ksp("com.google.dagger:hilt-compiler:2.61")

    implementation("com.squareup.okhttp3:okhttp:5.3.0")
    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    implementation("com.squareup.retrofit2:converter-gson:3.0.0")
    implementation("com.jakewharton.timber:timber:5.0.1")
}
