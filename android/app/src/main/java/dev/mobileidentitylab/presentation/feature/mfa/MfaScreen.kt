package dev.mobileidentitylab.presentation.feature.mfa

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.CenterNote
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.InfoBanner
import dev.mobileidentitylab.presentation.components.JourneyDetail
import dev.mobileidentitylab.presentation.components.JourneyInput
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun ProtectAccountScreen(
    chrome: DestinationChrome,
    viewModel: MfaViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.signedIn, state.enabled) {
        if (state.signedIn && !state.enabled) viewModel.prepareEnrollment()
    }

    AppScaffold(chrome, busy = state.busy) { modifier ->
        ProtectAccountContent(
            state = state,
            onEnrollMfa = viewModel::enroll,
            onConfirmMfaEnrollment = viewModel::confirmEnrollment,
            modifier = modifier,
        )
    }
    IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
}

@Composable
private fun ProtectAccountContent(
    state: MfaUiState,
    onEnrollMfa: () -> Unit,
    onConfirmMfaEnrollment: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    JourneyDetail(
        R.drawable.ic_demo_shield_outline, R.string.protect_your_account, R.string.mfa_description, modifier,
    ) {
        if (state.enabled) {
            InfoBanner(stringResource(R.string.authenticator_is_enabled), R.drawable.ic_demo_shield, positive = true)
        } else if (!state.signedIn) {
            CenterNote(stringResource(R.string.sign_in_before_mfa_setup))
        } else if (state.setupSecret == null) {
            if (state.busy) CircularProgressIndicator()
            else DemoButton(stringResource(R.string.retry), true, onEnrollMfa)
        } else {
            var enteredCode by remember(state.setupSecret) { mutableStateOf("") }
            CenterNote(stringResource(R.string.add_this_key_to_authenticator))
            SetupKeyActions(state.setupSecret, state.provisioningUri, enabled = !state.busy)
            CenterNote(stringResource(R.string.setup_private))
            JourneyInput(R.string.authenticator_code, enteredCode, { enteredCode = it }, !state.busy)
            DemoButton(
                stringResource(R.string.confirm_authenticator),
                enabled = !state.busy && validAuthenticatorCode(enteredCode),
                onClick = {
                    onConfirmMfaEnrollment(enteredCode)
                    enteredCode = ""
                },
                loading = state.busy,
            )
            TextButton(onClick = onEnrollMfa, enabled = !state.busy) {
                Text(stringResource(R.string.restart_authenticator_setup))
            }
        }
        CenterNote(stringResource(R.string.mfa_server_enforced_description))
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ProtectAccountScreenPreview() = IdentityLabTheme {
    ProtectAccountContent(
        state = MfaUiState(),
        onEnrollMfa = {},
        onConfirmMfaEnrollment = { _ -> },
    )
}
