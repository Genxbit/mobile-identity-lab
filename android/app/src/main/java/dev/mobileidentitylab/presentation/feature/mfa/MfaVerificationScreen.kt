package dev.mobileidentitylab.presentation.feature.mfa

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mobileidentitylab.R
import dev.mobileidentitylab.presentation.components.CodeEntry
import dev.mobileidentitylab.presentation.components.DemoPageLayout
import dev.mobileidentitylab.presentation.components.IdentityArtwork
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.JourneyBody
import dev.mobileidentitylab.presentation.components.JourneyHeading
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun MfaVerificationScreen(
    chrome: DestinationChrome,
    onLeaveChallenge: () -> Unit,
    viewModel: MfaViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppScaffold(
        chrome = chrome,
        busy = state.busy,
        onBack = onLeaveChallenge,
    ) { modifier ->
        MfaVerificationContent(state, viewModel::verifyChallenge, viewModel::cancelChallenge, modifier)
    }
    IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
}

@Composable
private fun MfaVerificationContent(
    state: MfaUiState,
    onVerifyMfa: (String) -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var code by remember { mutableStateOf("") }

    DemoPageLayout(modifier) {
        IdentityArtwork(signedIn = false, compact = true)
        JourneyHeading(stringResource(R.string.verify_it_s_you))
        JourneyBody(stringResource(R.string.enter_authenticator_code_to_continue_sign_in))
        CodeEntry(code, { code = it }, R.string.verify, state.busy, onVerifyMfa, keyboardType = KeyboardType.NumberPassword)
        TextButton(onClick = onRestart, enabled = !state.busy) {
            Text(stringResource(R.string.sign_in_again))
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun MfaVerificationScreenPreview() = IdentityLabTheme {
    MfaVerificationContent(
        state = MfaUiState(),
        onVerifyMfa = {},
        onRestart = {},
    )
}
