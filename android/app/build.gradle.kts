plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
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
        val googleServerClientId = providers.gradleProperty("googleServerClientId").getOrElse("")
        require(googleServerClientId.isEmpty() || googleServerClientId.matches(Regex("[0-9]+-[a-z0-9]+\\.apps\\.googleusercontent\\.com"))) {
            "googleServerClientId must be a Google OAuth web client ID"
        }
        buildConfigField("String", "GOOGLE_SERVER_CLIENT_ID", "\"$googleServerClientId\"")
        val facebookAppId = providers.gradleProperty("facebookAppId").getOrElse("")
        require(facebookAppId.isEmpty() || facebookAppId.matches(Regex("[0-9]+"))) { "facebookAppId must be numeric" }
        val facebookClientToken = providers.gradleProperty("facebookClientToken").getOrElse("")
        require(facebookClientToken.isEmpty() || facebookClientToken.matches(Regex("[A-Za-z0-9]+"))) { "facebookClientToken has invalid characters" }
        resValue("string", "facebook_app_id", facebookAppId)
        resValue("string", "facebook_client_token", facebookClientToken)
        resValue("string", "fb_login_protocol_scheme", "fb$facebookAppId")
        buildConfigField("String", "FACEBOOK_APP_ID", "\"$facebookAppId\"")
        buildConfigField("String", "FACEBOOK_CLIENT_TOKEN", "\"$facebookClientToken\"")
        val oidcIssuer = providers.gradleProperty("oidcIssuer").getOrElse("")
        val oidcClientId = providers.gradleProperty("oidcClientId").getOrElse("")
        val oidcRedirectUri = providers.gradleProperty("oidcRedirectUri").getOrElse("dev.mobileidentitylab:/oauth2redirect")
        require(oidcIssuer.isEmpty() || oidcIssuer.matches(Regex("https://[A-Za-z0-9._~:/-]+"))) { "oidcIssuer must be an HTTPS issuer URL" }
        require(oidcClientId.matches(Regex("[A-Za-z0-9._~-]*"))) { "oidcClientId has invalid characters" }
        require(oidcRedirectUri.matches(Regex("[A-Za-z][A-Za-z0-9+.-]*:/[A-Za-z0-9._~:/-]*"))) { "oidcRedirectUri must be a custom-scheme redirect URI" }
        buildConfigField("String", "OIDC_ISSUER", "\"$oidcIssuer\"")
        buildConfigField("String", "OIDC_CLIENT_ID", "\"$oidcClientId\"")
        buildConfigField("String", "OIDC_REDIRECT_URI", "\"$oidcRedirectUri\"")
        manifestPlaceholders["appAuthRedirectScheme"] = oidcRedirectUri.substringBefore(":")
        val placeholderRpId = "passkeys.example.test"
        val passkeyRpId = providers.gradleProperty("passkeyRpId").orNull
            ?.trim()?.lowercase()?.ifBlank { null } ?: placeholderRpId
        require(passkeyRpId.matches(Regex("^(?=.{1,253}$)(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}$"))) {
            "Passkey RP ID must be a DNS domain; set -PpasskeyRpId=<domain>"
        }
        buildConfigField("boolean", "PASSKEY_CONFIGURED", (passkeyRpId != placeholderRpId).toString())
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
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")
    implementation("com.facebook.android:facebook-login:18.3.0")
    implementation("com.google.zxing:core:3.5.4")
    implementation("net.openid:appauth:0.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.hilt:hilt-lifecycle-viewmodel-compose:1.3.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.13.0")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test-jvm:1.11.0")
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
