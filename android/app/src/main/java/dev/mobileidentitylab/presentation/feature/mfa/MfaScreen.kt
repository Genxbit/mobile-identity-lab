package dev.mobileidentitylab.presentation.feature.mfa

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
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
        } else if (state.setupSecret == null) {
            DemoButton(
                label = stringResource(R.string.set_up_authenticator),
                enabled = !state.busy && state.signedIn,
                onClick = onEnrollMfa,
                loading = state.busy,
            )
            if (!state.signedIn) CenterNote(stringResource(R.string.sign_in_before_mfa_setup))
        } else {
            var enteredCode by remember(state.setupSecret) { mutableStateOf("") }
            CenterNote(stringResource(R.string.add_this_key_to_authenticator))
            SelectionContainer {
                Text(state.setupSecret, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
            }
            state.provisioningUri?.let { uri ->
                SelectionContainer {
                    Text(uri, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
            JourneyInput(R.string.authenticator_code, enteredCode, { enteredCode = it }, !state.busy)
            DemoButton(
                stringResource(R.string.confirm_authenticator),
                enabled = !state.busy && enteredCode.length == 6,
                onClick = {
                    onConfirmMfaEnrollment(enteredCode)
                    enteredCode = ""
                },
                loading = state.busy,
            )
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
