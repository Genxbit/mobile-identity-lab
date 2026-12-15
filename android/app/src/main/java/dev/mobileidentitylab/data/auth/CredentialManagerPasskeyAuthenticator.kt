package dev.mobileidentitylab.data.auth

import android.app.Activity
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import dev.mobileidentitylab.domain.auth.PasskeyAuthenticator
import javax.inject.Inject

/** Calls Android's credential provider for passkey creation and discoverable sign-in. */
class CredentialManagerPasskeyAuthenticator @Inject constructor() : PasskeyAuthenticator {
    override suspend fun create(activity: Activity, optionsJson: String): String {
        try {
            val response = CredentialManager.create(activity).createCredential(
                context = activity,
                request = CreatePublicKeyCredentialRequest(requestJson = optionsJson),
            )
            return (response as? CreatePublicKeyCredentialResponse)?.registrationResponseJson
                ?: throw PasskeyProviderException()
        } catch (_: CreateCredentialCancellationException) {
            throw PasskeyUserCancelledException()
        } catch (_: CreateCredentialException) {
            throw PasskeyProviderException()
        }
    }

    override suspend fun get(activity: Activity, optionsJson: String): String {
        try {
            val result = CredentialManager.create(activity).getCredential(
                context = activity,
                request = GetCredentialRequest(listOf(GetPublicKeyCredentialOption(optionsJson))),
            )
            return (result.credential as? PublicKeyCredential)?.authenticationResponseJson
                ?: throw PasskeyProviderException()
        } catch (_: GetCredentialCancellationException) {
            throw PasskeyUserCancelledException()
        } catch (_: NoCredentialException) {
            throw PasskeyUnavailableException()
        } catch (_: GetCredentialException) {
            throw PasskeyProviderException()
        }
    }
}

class PasskeyUserCancelledException : Exception()
class PasskeyUnavailableException : Exception()
class PasskeyProviderException : Exception()
