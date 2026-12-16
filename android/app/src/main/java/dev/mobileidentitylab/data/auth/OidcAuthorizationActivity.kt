package dev.mobileidentitylab.data.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import dev.mobileidentitylab.BuildConfig
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues

/** Runs the external system-browser OIDC authorization code + PKCE flow with AppAuth. */
class OidcAuthorizationActivity : Activity() {
    private var authorizationService: AuthorizationService? = null
    private var authorizationStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authorizationService = AuthorizationService(this)
        authorizationStarted = savedInstanceState?.getBoolean(STATE_AUTHORIZATION_STARTED) ?: false
        // AppAuth retains the in-progress browser activity and result across recreation.
        // Only skip discovery if the browser flow was actually launched.
        if (authorizationStarted) return

        val nonce = intent.getStringExtra(EXTRA_NONCE)
        if (nonce.isNullOrBlank() || BuildConfig.OIDC_ISSUER.isBlank() || BuildConfig.OIDC_CLIENT_ID.isBlank()) {
            finishWithError()
            return
        }
        AuthorizationServiceConfiguration.fetchFromIssuer(Uri.parse(BuildConfig.OIDC_ISSUER)) { configuration, error ->
            if (isFinishing || isDestroyed) return@fetchFromIssuer
            if (configuration == null || error != null) {
                finishWithError()
                return@fetchFromIssuer
            }
            val request = AuthorizationRequest.Builder(
                configuration,
                BuildConfig.OIDC_CLIENT_ID,
                ResponseTypeValues.CODE,
                Uri.parse(BuildConfig.OIDC_REDIRECT_URI),
            ).setScopes("openid", "email", "profile")
                .setNonce(nonce)
                .build() // AppAuth creates state and an S256 PKCE verifier/challenge.
            val service = authorizationService ?: return@fetchFromIssuer
            try {
                val authorizationIntent = service.getAuthorizationRequestIntent(request)
                startActivityForResult(authorizationIntent, REQUEST_AUTHORIZATION)
                authorizationStarted = true
            } catch (_: android.content.ActivityNotFoundException) {
                finishWithError()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_AUTHORIZATION_STARTED, authorizationStarted)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("AppAuth returns the browser authorization result through this activity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_AUTHORIZATION) return
        val response = data?.let(AuthorizationResponse::fromIntent)
        val error = data?.let(AuthorizationException::fromIntent)
        if (resultCode != Activity.RESULT_OK || response == null || error != null || response.state != response.request.state) {
            setResult(Activity.RESULT_CANCELED, Intent().putExtra(EXTRA_ERROR, true))
            finish()
            return
        }
        val service = authorizationService ?: run {
            finishWithError()
            return
        }
        service.performTokenRequest(response.createTokenExchangeRequest()) { tokenResponse, tokenError ->
            if (isFinishing || isDestroyed) return@performTokenRequest
            val idToken = tokenResponse?.idToken
            if (tokenError != null || idToken.isNullOrBlank()) {
                finishWithError()
            } else {
                setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_ID_TOKEN, idToken))
                finish()
            }
        }
    }

    override fun onDestroy() {
        authorizationService?.dispose()
        authorizationService = null
        super.onDestroy()
    }

    private fun finishWithError() {
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(EXTRA_ERROR, true))
        finish()
    }

    companion object {
        const val EXTRA_NONCE = "oidc_nonce"
        const val EXTRA_ID_TOKEN = "oidc_id_token"
        const val EXTRA_ERROR = "oidc_error"
        const val REQUEST_AUTHORIZATION = 7301
        private const val STATE_AUTHORIZATION_STARTED = "authorization_started"
    }
}
