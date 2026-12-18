package dev.mobileidentitylab.presentation.feature.passkey

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.FeatureHero
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.InfoBanner
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.navigation.activityViewModel
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun PasskeySetupScreen(
    chrome: DestinationChrome,
    onPasskeySignIn: () -> Unit,
    viewModel: PasskeySetupViewModel = activityViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = checkNotNull(LocalActivity.current)

    AppScaffold(chrome, busy = state.registering) { modifier ->
        PasskeySetupContent(
            state = state,
            onRegisterPasskey = { viewModel.register(activity) },
            onPasskeySignIn = onPasskeySignIn,
            modifier = modifier,
        )
    }
    IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
}

@Composable
private fun PasskeySetupContent(
    state: PasskeySetupUiState,
    onRegisterPasskey: () -> Unit,
    onPasskeySignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DemoPageLayout(modifier) {
        JourneyHeading(stringResource(R.string.set_up_a_passkey))
        FeatureHero(R.drawable.ic_demo_key, stringResource(R.string.create_a_passkey_for_your_verified_account))
        InfoBanner(stringResource(R.string.passkeys_use_credential_manager_and_server_verification), R.drawable.ic_demo_info)
        state.userId?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (state.registered) {
            InfoBanner(stringResource(R.string.passkey_created_you_can_now_try_signing_in), R.drawable.ic_demo_shield, positive = true)
            DemoButton(stringResource(R.string.try_passkey_sign_in), !state.registering && !state.signedIn, onPasskeySignIn)
            if (state.signedIn) Text(stringResource(R.string.sign_out_of_your_current_demo_session_to_try_this_passkey))
        } else {
            DemoButton(
                label = stringResource(R.string.create_passkey),
                enabled = !state.registering && state.signedIn,
                onClick = onRegisterPasskey,
                loading = state.registering,
            )
            if (!state.signedIn) Text(stringResource(R.string.sign_in_and_verify_email_before_creating_a_passkey))
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun PasskeySetupScreenPreview() = IdentityLabTheme {
    PasskeySetupContent(
        state = PasskeySetupUiState(),
        onRegisterPasskey = {},
        onPasskeySignIn = {},
    )
}
