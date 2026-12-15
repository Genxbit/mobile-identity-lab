package dev.mobileidentitylab.presentation.identity

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode

/** Connects the ViewModel to the stateless Compose screen. */
@Composable
fun IdentityRoute(viewModel: IdentityViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as Activity
    IdentityScreen(
        state = state,
        prepareVerification = viewModel::prepareDemoVerification,
        clearError = viewModel::clearOperationError,
        actions = IdentityScreenCallbacks(
            configureBackendUrl = viewModel::configureBackendUrl,
            checkBackend = viewModel::checkBackend,
            selectMethod = viewModel::selectMethod,
            register = viewModel::register,
            login = { email, password -> viewModel.login(email, password, activity) },
            registerPasskey = { email -> viewModel.registerPasskey(email, activity) },
            selectStorage = viewModel::selectStorage,
            selectRefreshStrategy = viewModel::selectRefreshStrategy,
            setRotateRefreshToken = viewModel::setRotateRefreshToken,
            setValidateNonce = viewModel::setValidateNonce,
            setRequireMfa = viewModel::setRequireMfa,
            refreshSession = viewModel::refreshSession,
            loadProtectedProfile = viewModel::loadProtectedProfile,
            expireSession = viewModel::expireSession,
            revokeSession = viewModel::revokeSession,
            clearCredentials = viewModel::clearCredentials,
            logout = viewModel::logout,
            verifyMfa = viewModel::verifyMfa,
            startAccountRecovery = viewModel::startAccountRecovery,
            completeAccountRecovery = viewModel::completeAccountRecovery,
            startEmailVerification = viewModel::startEmailVerification,
            verifyEmail = viewModel::verifyEmail,
            requestEmailChange = viewModel::requestEmailChange,
            testAgeAssurance = viewModel::testAgeAssurance,
            loadCapabilities = viewModel::loadCapabilities,
            resetLab = viewModel::resetLab,
        ),
        modifier = modifier,
    )
}

data class IdentityScreenCallbacks(
    val configureBackendUrl: (String) -> Unit = {},
    val checkBackend: () -> Unit = {},
    val selectMethod: (AuthenticationMethod) -> Unit = {},
    val register: (String, String) -> Unit = { _, _ -> },
    val login: (String, String) -> Unit = { _, _ -> },
    val registerPasskey: (String) -> Unit = {},
    val selectStorage: (TokenStorageMode) -> Unit = {},
    val selectRefreshStrategy: (RefreshStrategy) -> Unit = {},
    val setRotateRefreshToken: (Boolean) -> Unit = {},
    val setValidateNonce: (Boolean) -> Unit = {},
    val setRequireMfa: (Boolean) -> Unit = {},
    val refreshSession: () -> Unit = {},
    val loadProtectedProfile: () -> Unit = {},
    val expireSession: () -> Unit = {},
    val revokeSession: () -> Unit = {},
    val clearCredentials: () -> Unit = {},
    val logout: () -> Unit = {},
    val verifyMfa: (String) -> Unit = {},
    val startAccountRecovery: (String) -> Unit = {},
    val completeAccountRecovery: (String, String) -> Unit = { _, _ -> },
    val startEmailVerification: () -> Unit = {},
    val verifyEmail: (String) -> Unit = {},
    val requestEmailChange: (String) -> Unit = {},
    val testAgeAssurance: (String) -> Unit = {},
    val loadCapabilities: () -> Unit = {},
    val resetLab: () -> Unit = {},
)

enum class DeveloperToolPanel(val titleRes: Int) {
    Backend(R.string.backend_connection),
    Capabilities(R.string.feature_status),
    Activity(R.string.event_log),
    Reset(R.string.reset_demo),
}

@Composable
internal fun AuthenticationMethod.label() = when (this) {
    AuthenticationMethod.EMAIL_PASSWORD -> stringResource(R.string.email_password)
    AuthenticationMethod.PASSKEY -> stringResource(R.string.passkey)
    AuthenticationMethod.GOOGLE -> stringResource(R.string.google_sign_in)
    AuthenticationMethod.FACEBOOK -> stringResource(R.string.facebook_login)
    AuthenticationMethod.OIDC_PKCE -> stringResource(R.string.oidc_pkce)
}
