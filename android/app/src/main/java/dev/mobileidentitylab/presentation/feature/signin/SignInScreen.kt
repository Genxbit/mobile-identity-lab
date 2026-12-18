package dev.mobileidentitylab.presentation.feature.signin

import android.app.Activity.RESULT_OK
import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.data.auth.OidcAuthorizationActivity
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.feature.email.EmailDetailsScreen
import dev.mobileidentitylab.presentation.feature.email.EmailMode
import dev.mobileidentitylab.presentation.feature.identity.IdentityViewModel
import dev.mobileidentitylab.presentation.feature.identity.canOpenProfile
import dev.mobileidentitylab.presentation.feature.identity.needsEmailVerification
import dev.mobileidentitylab.presentation.feature.identity.needsVerification
import dev.mobileidentitylab.presentation.feature.mfa.MfaVerificationScreen
import dev.mobileidentitylab.presentation.feature.signin.components.EmailSignInForm
import dev.mobileidentitylab.presentation.feature.signin.components.ProviderSignIn
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.activityViewModel
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun SignInScreen(
    chrome: DestinationChrome,
    onLeaveEmailVerification: () -> Unit,
    onLeaveAuthenticator: () -> Unit,
    onSignedIn: () -> Unit,
    viewModel: SignInViewModel = hiltViewModel(),
    identity: IdentityViewModel = activityViewModel(),
) {
    val shared by identity.uiState.collectAsStateWithLifecycle()
    val session = shared.session
    when {
        session.needsEmailVerification -> return EmailDetailsScreen(chrome, EmailMode.Verify, onBack = onLeaveEmailVerification)
        session.needsVerification -> return MfaVerificationScreen(chrome, onLeaveChallenge = onLeaveAuthenticator)
        session.canOpenProfile -> return LaunchedEffect(Unit) { onSignedIn() }
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = checkNotNull(LocalActivity.current)

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val idToken = result.data?.getStringExtra(OidcAuthorizationActivity.EXTRA_ID_TOKEN)
        if (result.resultCode == RESULT_OK && !idToken.isNullOrBlank()) {
            viewModel.completeOidcAuthorization(idToken)
        } else if (result.data?.getBooleanExtra(OidcAuthorizationActivity.EXTRA_ERROR, false) == true) {
            viewModel.oidcAuthorizationFailed()
        }
    }
    val nonce = state.pendingOidcNonce
    LaunchedEffect(nonce) {
        if (nonce == null) return@LaunchedEffect
        viewModel.onOidcLaunchStarted()
        launcher.launch(
            Intent(activity, OidcAuthorizationActivity::class.java)
                .putExtra(OidcAuthorizationActivity.EXTRA_NONCE, nonce),
        )
    }

    val busy = shared.isLoading || state.loadingAction != null
    AppScaffold(chrome, busy = busy) { modifier ->
        SignInContent(
            state = state,
            busy = busy,
            onEmail = viewModel::editEmail,
            onLogin = viewModel::signInWithEmail,
            onRegister = viewModel::register,
            onProviderSignIn = { viewModel.startProviderSignIn(activity) },
            modifier = modifier,
        )
    }
    if (state.error != null) {
        IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
    } else {
        IdentityErrorDialog(shared.operationError, onClose = identity::clearOperationError)
    }
}

@Composable
private fun SignInContent(
    state: SignInUiState,
    busy: Boolean,
    onEmail: (String) -> Unit,
    onLogin: (String) -> Unit,
    onRegister: (String) -> Unit,
    onProviderSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier, journeySpacing = true) {
        if (state.method == AuthenticationMethod.EMAIL_PASSWORD) {
            EmailSignInForm(state, busy, onEmail, onLogin, onRegister)
        } else {
            ProviderSignIn(state, busy, onProviderSignIn)
        }
    }
}

@Preview(showBackground = true, widthDp = 360, fontScale = 1.4f)
@Composable
private fun SignInContentPreview() = IdentityLabTheme {
    SignInContent(
        state = SignInUiState(email = "learner@example.test"),
        busy = false,
        onEmail = {},
        onLogin = {},
        onRegister = {},
        onProviderSignIn = {},
    )
}
