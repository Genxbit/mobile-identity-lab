package dev.mobileidentitylab.data.auth

import android.app.Activity
import android.content.Intent
import com.facebook.CallbackManager
import com.facebook.FacebookSdk
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.domain.auth.FacebookCredentialProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine

@Singleton
class MetaFacebookCredentialProvider @Inject constructor() : FacebookCredentialProvider {
    private val callbackManager = CallbackManager.Factory.create()
    private var pending: CancellableContinuation<String>? = null
    private var initialized = false

    private fun initialize() {
        if (initialized) return
        FacebookSdk.fullyInitialize()
        LoginManager.getInstance().registerCallback(callbackManager, object : FacebookCallback<LoginResult> {
            override fun onSuccess(result: LoginResult) {
                pending?.also { pending = null }?.resume(result.accessToken.token)
            }

            override fun onCancel() {
                pending?.also { pending = null }?.cancel()
            }

            override fun onError(error: FacebookException) {
                // Do not surface or log SDK exception details, which may contain provider data.
                pending?.also { pending = null }?.resumeWithException(IllegalStateException("Facebook Login failed"))
            }
        })
        initialized = true
    }

    override suspend fun getAccessToken(activity: Activity): String {
        check(BuildConfig.FACEBOOK_APP_ID.isNotBlank() && BuildConfig.FACEBOOK_CLIENT_TOKEN.isNotBlank()) {
            "Facebook Login is not configured. Add facebookAppId and facebookClientToken to local Gradle properties."
        }
        initialize()
        check(pending == null) { "A Facebook Login request is already active" }
        return suspendCancellableCoroutine { continuation ->
            pending = continuation
            continuation.invokeOnCancellation { if (pending === continuation) pending = null }
            try {
                LoginManager.getInstance().logInWithReadPermissions(activity, listOf("public_profile"))
            } catch (_: Exception) {
                if (pending === continuation) pending = null
                continuation.resumeWithException(IllegalStateException("Facebook Login could not be started"))
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean =
        callbackManager.onActivityResult(requestCode, resultCode, data)
}
