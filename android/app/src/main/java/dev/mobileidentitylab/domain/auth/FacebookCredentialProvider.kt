package dev.mobileidentitylab.domain.auth

import android.app.Activity
import android.content.Intent

/** Starts Facebook's native login UI and returns its provider-issued access token. */
interface FacebookCredentialProvider {
    suspend fun getAccessToken(activity: Activity): String
    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean
}
