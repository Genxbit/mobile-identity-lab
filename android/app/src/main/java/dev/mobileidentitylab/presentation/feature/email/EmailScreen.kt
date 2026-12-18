package dev.mobileidentitylab.presentation.feature.email

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import dev.mobileidentitylab.presentation.components.CenterNote
import dev.mobileidentitylab.presentation.components.DemoButton
import dev.mobileidentitylab.presentation.components.DemoCode
import dev.mobileidentitylab.presentation.components.IdentityErrorDialog
import dev.mobileidentitylab.presentation.components.JourneyDetail
import dev.mobileidentitylab.presentation.components.JourneyInput
import dev.mobileidentitylab.presentation.navigation.AppScaffold
import dev.mobileidentitylab.presentation.navigation.DestinationChrome
import dev.mobileidentitylab.presentation.theme.IdentityLabTheme

@Composable
internal fun EmailDetailsScreen(
    chrome: DestinationChrome,
    viewModel: EmailManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.completionMessage != null) {
        LaunchedEffect(Unit) { chrome.onBack() }
        return
    }

    AppScaffold(chrome, busy = state.busy) { modifier ->
        EmailDetailsContent(
            state = state,
            onEditEmail = viewModel::editEmail,
            onRequestCode = viewModel::requestEmailChange,
            onSubmitCode = viewModel::confirmEmailChange,
            modifier = modifier,
        )
    }
    IdentityErrorDialog(message = state.error, onClose = viewModel::clearError)
}

@Composable
private fun EmailDetailsContent(
    state: EmailManagementUiState,
    onEditEmail: (String) -> Unit,
    onRequestCode: () -> Unit,
    onSubmitCode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    JourneyDetail(R.drawable.ic_method_mail, R.string.manage_your_email, R.string.email_change_description, modifier) {
        if (state.prompt == null) {
            JourneyInput(
                R.string.new_test_email, state.newEmail, onEditEmail,
                enabled = state.signedIn && !state.busy, keyboardType = KeyboardType.Email,
            )
            DemoButton(
                label = stringResource(R.string.request_email_change),
                enabled = !state.busy && state.signedIn && state.newEmail.isNotBlank(),
                onClick = onRequestCode,
                loading = state.busy,
            )
            if (!state.signedIn) CenterNote(stringResource(R.string.email_change_sign_in))
        } else {
            var code by remember(state.prompt) { mutableStateOf("") }
            state.prompt.demoCode?.let { DemoCode(R.string.simulated_verification_code, it) }
            JourneyInput(R.string.verification_code, code, { code = it }, !state.busy)
            DemoButton(
                stringResource(R.string.confirm_email_change),
                enabled = !state.busy && code.length == 6,
                onClick = { onSubmitCode(code) },
                loading = state.verifying,
            )
        }
        CenterNote(stringResource(R.string.verification_delivery_notice))
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ManageEmailScreenPreview() = IdentityLabTheme {
    EmailDetailsContent(EmailManagementUiState(signedIn = true), {}, {}, {})
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun ChangeEmailScreenPreview() = IdentityLabTheme {
    EmailDetailsContent(
        state = EmailManagementUiState(signedIn = true, prompt = EmailCodePrompt(demoCode = "123456")),
        onEditEmail = {},
        onRequestCode = {},
        onSubmitCode = {},
    )
}
