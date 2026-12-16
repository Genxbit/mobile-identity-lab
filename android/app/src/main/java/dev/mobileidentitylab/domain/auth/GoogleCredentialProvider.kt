package dev.mobileidentitylab.domain.auth

import android.app.Activity

/** Obtains a provider-issued Google ID token; it never creates a local or simulated credential. */
interface GoogleCredentialProvider {
    suspend fun getIdToken(activity: Activity, nonce: String): String
}
