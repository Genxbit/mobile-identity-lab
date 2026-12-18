package dev.mobileidentitylab.presentation.feature.signin

import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.presentation.components.UiText

internal enum class SignInAction { SignIn, Register, ProviderSignIn }

internal data class SignInUiState(
    val method: AuthenticationMethod = AuthenticationMethod.EMAIL_PASSWORD,
    val email: String = "",
    val showRequiredFields: Boolean = false,
    val passkeyConfigured: Boolean = BuildConfig.PASSKEY_CONFIGURED,
    val oidcConfigured: Boolean = BuildConfig.OIDC_ISSUER.isNotBlank() && BuildConfig.OIDC_CLIENT_ID.isNotBlank(),
    val googleConfigured: Boolean = BuildConfig.GOOGLE_SERVER_CLIENT_ID.isNotBlank(),
    val facebookConfigured: Boolean = BuildConfig.FACEBOOK_APP_ID.isNotBlank() &&
        BuildConfig.FACEBOOK_CLIENT_TOKEN.isNotBlank(),
    val loadingAction: SignInAction? = null,
    val error: UiText? = null,
    val pendingOidcNonce: String? = null,
)
