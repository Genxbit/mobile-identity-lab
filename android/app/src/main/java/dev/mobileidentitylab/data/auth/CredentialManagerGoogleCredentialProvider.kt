package dev.mobileidentitylab.data.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.domain.auth.GoogleCredentialProvider
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CredentialManagerGoogleCredentialProvider @Inject constructor() : GoogleCredentialProvider {
    override suspend fun getIdToken(activity: Activity, nonce: String): String {
        check(BuildConfig.GOOGLE_SERVER_CLIENT_ID.isNotBlank()) {
            "Google Sign-In is not configured. Add googleServerClientId to local Gradle properties."
        }
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(BuildConfig.GOOGLE_SERVER_CLIENT_ID)
            .setNonce(nonce)
            .setFilterByAuthorizedAccounts(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Google Sign-In did not return a Google ID token"
        }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }
}
