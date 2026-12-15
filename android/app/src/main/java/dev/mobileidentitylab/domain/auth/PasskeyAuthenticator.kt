package dev.mobileidentitylab.domain.auth

import android.app.Activity

/** Boundary for native passkey creation and sign-in; Activity is used only while showing provider UI. */
interface PasskeyAuthenticator {
    suspend fun create(activity: Activity, optionsJson: String): String
    suspend fun get(activity: Activity, optionsJson: String): String
}
