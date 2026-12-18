package dev.mobileidentitylab.presentation.feature.mfa

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import dev.mobileidentitylab.presentation.components.CodeEntry
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.FeatureHero
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.InfoBanner
import dev.mobileidentitylab.presentation.components.JourneyBody
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun ProtectAccountScreen(
    chrome: DestinationChrome,
    viewModel: MfaViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppScaffold(chrome, busy = state.busy, showsSimulationLabel = true) { modifier ->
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
    var enteredCode by remember { mutableStateOf("") }

    DemoPageLayout(modifier) {
        JourneyHeading(stringResource(R.string.protect_your_account))
        FeatureHero(R.drawable.ic_demo_shield_outline, stringResource(R.string.mfa_server_enforced_description))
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
            JourneyBody(stringResource(R.string.add_this_key_to_authenticator))
            Text(state.setupSecret, style = MaterialTheme.typography.titleMedium)
            state.provisioningUri?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            CodeEntry(
                code = enteredCode,
                onCodeChange = { enteredCode = it },
                submitLabel = R.string.confirm_authenticator,
                busy = state.busy,
                onSubmit = onConfirmMfaEnrollment,
                fieldLabel = R.string.authenticator_code,
                canSubmit = enteredCode.length == 6,
            )
        }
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
