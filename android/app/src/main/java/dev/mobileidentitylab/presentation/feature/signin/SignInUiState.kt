package dev.mobileidentitylab.presentation.feature.signin

import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.presentation.components.UiText

internal enum class SignInAction { SignIn, Register, ProviderSignIn }

internal data class SignInUiState(
    val method: AuthenticationMethod = AuthenticationMethod.EMAIL_PASSWORD,
    val email: String = "",
    val showRequiredFields: Boolean = false,
    val configured: Boolean = method.configured,
    val loadingAction: SignInAction? = null,
    val error: UiText? = null,
    val pendingOidcNonce: String? = null,
)

internal val AuthenticationMethod.configured: Boolean
    get() = when (this) {
        AuthenticationMethod.EMAIL_PASSWORD -> true
        AuthenticationMethod.PASSKEY -> BuildConfig.PASSKEY_CONFIGURED
        AuthenticationMethod.GOOGLE -> BuildConfig.GOOGLE_SERVER_CLIENT_ID.isNotBlank()
        AuthenticationMethod.FACEBOOK -> BuildConfig.FACEBOOK_APP_ID.isNotBlank() &&
            BuildConfig.FACEBOOK_CLIENT_TOKEN.isNotBlank()
        AuthenticationMethod.OIDC_PKCE -> BuildConfig.OIDC_ISSUER.isNotBlank() && BuildConfig.OIDC_CLIENT_ID.isNotBlank()
    }
