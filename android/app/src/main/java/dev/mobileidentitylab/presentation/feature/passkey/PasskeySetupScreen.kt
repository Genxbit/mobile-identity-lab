package dev.mobileidentitylab.presentation.feature.passkey

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.CenterNote
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.InfoBanner
import dev.mobileidentitylab.presentation.components.JourneyDetail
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
    JourneyDetail(
        R.drawable.ic_method_key, R.string.set_up_a_passkey,
        R.string.passkey_setup_description, modifier,
    ) {
        if (!state.passkeyConfigured) {
            CenterNote(stringResource(R.string.passkey_domain_required), R.drawable.ic_passkey_domain)
        } else if (state.registered) {
            InfoBanner(stringResource(R.string.passkey_created_you_can_now_try_signing_in), R.drawable.ic_demo_shield, positive = true)
            DemoButton(stringResource(R.string.try_passkey_sign_in), !state.registering && !state.signedIn, onPasskeySignIn)
            if (state.signedIn) CenterNote(stringResource(R.string.sign_out_of_your_current_demo_session_to_try_this_passkey))
        } else if (!state.signedIn) {
            CenterNote(stringResource(R.string.sign_in_and_verify_email_before_creating_a_passkey), R.drawable.ic_demo_lock)
        } else {
            DemoButton(
                label = stringResource(R.string.create_passkey),
                enabled = !state.registering,
                onClick = onRegisterPasskey,
                loading = state.registering,
            )
            CenterNote(stringResource(R.string.passkey_app_association))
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
